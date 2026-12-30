package com.touchbridge.app.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.touchbridge.app.MainActivity
import com.touchbridge.app.TouchBridgeApp
import com.touchbridge.app.engine.ControllerEngine
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.PlayMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Mantis-style draggable WindowManager floating overlay service:
 * - Compact ATK/DEF bubble over the active game
 * - Quick panel: Attack/Defence mode toggle, Edit Overlay, Pause/Resume, Open App, Hide
 * - Live in-game Edit Overlay mode: spawns draggable translucent button markers directly
 *   over the running game so users can align LS, A, B, X, Y, L1, R1, etc. visually and
 *   save normalized [0..1] coordinates directly into the Room database.
 */
class FloatingOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null
    private lateinit var windowManager: WindowManager

    private var rootView: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var panelExpanded = false
    private var editOverlayActive = false

    private val editorMarkerViews = mutableListOf<View>()

    private var bubbleText: TextView? = null
    private var panelContainer: LinearLayout? = null
    private var statusText: TextView? = null
    private var modeButton: Button? = null
    private var pauseButton: Button? = null
    private var editButton: Button? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            removeEditorMarkers()
            removeOverlay()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (rootView == null) {
            createOverlayView()
            observeAppState()
        }
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayView() {
        val density = resources.displayMetrics.density
        val pad = (8 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            alpha = 0.92f
        }

        val bubbleBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E60B0F14"))
            setStroke((2 * density).toInt(), Color.parseColor("#FF00E5A0"))
        }

        val bubble = TextView(this).apply {
            text = "ATK"
            setTextColor(Color.parseColor("#FF00E5A0"))
            textSize = 12f
            gravity = Gravity.CENTER
            background = bubbleBg
            val size = (46 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size)
        }

        val panelBg = GradientDrawable().apply {
            cornerRadius = 14 * density
            setColor(Color.parseColor("#EB121821"))
            setStroke((1 * density).toInt(), Color.parseColor("#8838BDF8"))
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg
            setPadding(pad, pad, pad, pad)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = (6 * density).toInt() }
        }

        val status = TextView(this).apply {
            text = "TouchBridge Ready"
            setTextColor(Color.WHITE)
            textSize = 11f
        }

        val btnEdit = Button(this).apply {
            text = "Edit Overlay"
            textSize = 11f
            setOnClickListener { toggleEditOverlay() }
        }

        val btnMode = Button(this).apply {
            text = "Mode: ATTACK"
            textSize = 11f
            setOnClickListener {
                val app = application as? TouchBridgeApp ?: return@setOnClickListener
                app.togglePlayMode()
                if (editOverlayActive) {
                    removeEditorMarkers()
                    showEditorMarkers()
                }
            }
        }

        val btnPause = Button(this).apply {
            text = "Pause Mapping"
            textSize = 11f
            setOnClickListener {
                val app = application as? TouchBridgeApp ?: return@setOnClickListener
                app.toggleMappingPaused()
            }
        }

        val btnStudio = Button(this).apply {
            text = "Open App"
            textSize = 11f
            setOnClickListener {
                val open = Intent(this@FloatingOverlayService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(open)
            }
        }

        val btnHide = Button(this).apply {
            text = "Hide"
            textSize = 11f
            setOnClickListener {
                removeEditorMarkers()
                removeOverlay()
                stopSelf()
            }
        }

        panel.addView(status)
        panel.addView(btnEdit)
        panel.addView(btnMode)
        panel.addView(btnPause)
        panel.addView(btnStudio)
        panel.addView(btnHide)

        container.addView(bubble)
        container.addView(panel)

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (120 * density).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) moved = true
                    layoutParams.x = initialX + dx
                    layoutParams.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(container, layoutParams) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        panelExpanded = !panelExpanded
                        panel.visibility = if (panelExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        rootView = container
        params = layoutParams
        bubbleText = bubble
        panelContainer = panel
        statusText = status
        modeButton = btnMode
        pauseButton = btnPause
        editButton = btnEdit

        windowManager.addView(container, layoutParams)
    }

    private fun toggleEditOverlay() {
        editOverlayActive = !editOverlayActive
        if (editOverlayActive) {
            editButton?.text = "Done & Lock"
            showEditorMarkers()
        } else {
            editButton?.text = "Edit Overlay"
            removeEditorMarkers()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showEditorMarkers() {
        removeEditorMarkers()
        val app = application as? TouchBridgeApp ?: return
        val profile = app.activeProfile.value ?: return
        val mode = app.activePlayMode.value
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(1)
        val screenH = dm.heightPixels.coerceAtLeast(1)
        val density = dm.density

        // 1. Left Joystick draggable marker directly over the game screen
        addDraggableMarker(
            label = "LS",
            sizeDp = 72,
            strokeHex = "#FF38BDF8",
            fillHex = "#4438BDF8",
            initialNorm = profile.leftStick.center,
            screenW = screenW,
            screenH = screenH,
            density = density
        ) { newNorm ->
            val current = app.activeProfile.value ?: return@addDraggableMarker
            scope.launch {
                app.profileRepository.saveProfile(
                    current.copy(leftStick = current.leftStick.copy(center = newNorm))
                )
            }
        }

        // 2. Active mode button draggable markers directly over the game screen
        profile.mappings.filter { it.mode == mode }.forEach { mapping ->
            val shortLabel = ControllerEngine.keyCodeLabel(mapping.keyCode).take(4)
            addDraggableMarker(
                label = shortLabel,
                sizeDp = 50,
                strokeHex = "#FF00E5A0",
                fillHex = "#4400E5A0",
                initialNorm = mapping.position,
                screenW = screenW,
                screenH = screenH,
                density = density
            ) { newNorm ->
                val current = app.activeProfile.value ?: return@addDraggableMarker
                val updated = current.mappings.map {
                    if (it.id == mapping.id) it.copy(position = newNorm) else it
                }
                scope.launch {
                    app.profileRepository.saveProfile(current.copy(mappings = updated))
                }
            }
        }

        // Bring floating bubble back on top so "Done & Lock" stays clickable
        rootView?.let { rv ->
            params?.let { lp ->
                runCatching {
                    windowManager.removeView(rv)
                    windowManager.addView(rv, lp)
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addDraggableMarker(
        label: String,
        sizeDp: Int,
        strokeHex: String,
        fillHex: String,
        initialNorm: NormalizedPoint,
        screenW: Int,
        screenH: Int,
        density: Float,
        onPositionChanged: (NormalizedPoint) -> Unit
    ) {
        val sizePx = (sizeDp * density).toInt()
        val half = sizePx / 2

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(fillHex))
            setStroke((2.5f * density).toInt(), Color.parseColor(strokeHex))
        }

        val marker = TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11f
            gravity = Gravity.CENTER
            background = bg
        }

        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (initialNorm.x * screenW - half).toInt()
            y = (initialNorm.y * screenH - half).toInt()
        }

        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f

        marker.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = (startX + (event.rawX - touchStartX)).toInt().coerceIn(-half, screenW - half)
                    lp.y = (startY + (event.rawY - touchStartY)).toInt().coerceIn(-half, screenH - half)
                    runCatching { windowManager.updateViewLayout(marker, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val normX = ((lp.x + half).toFloat() / screenW.toFloat()).coerceIn(0f, 1f)
                    val normY = ((lp.y + half).toFloat() / screenH.toFloat()).coerceIn(0f, 1f)
                    onPositionChanged(NormalizedPoint(normX, normY))
                    true
                }
                else -> false
            }
        }

        windowManager.addView(marker, lp)
        editorMarkerViews.add(marker)
    }

    private fun removeEditorMarkers() {
        editorMarkerViews.forEach { v ->
            runCatching { windowManager.removeView(v) }
        }
        editorMarkerViews.clear()
    }

    private fun observeAppState() {
        val app = application as? TouchBridgeApp ?: return
        stateJob = scope.launch {
            launch {
                app.activePlayMode.collect { mode ->
                    modeButton?.text = if (mode == PlayMode.ATTACK) "Mode: ATTACK" else "Mode: DEFENCE"
                    bubbleText?.text = if (mode == PlayMode.ATTACK) "ATK" else "DEF"
                }
            }
            launch {
                app.isMappingPaused.collect { paused ->
                    pauseButton?.text = if (paused) "Resume Mapping" else "Pause Mapping"
                    val connected = app.controllerEngine.state.value.activeDevice != null
                    statusText?.text = when {
                        !connected -> "Controller disconnected!"
                        paused -> "Mapping Paused"
                        else -> "Mapping Active"
                    }
                }
            }
            launch {
                app.controllerEngine.state.collect { ctrl ->
                    statusText?.text = if (ctrl.activeDevice != null) {
                        ctrl.activeDevice.name.take(18)
                    } else {
                        "No controller"
                    }
                }
            }
            launch {
                app.preferencesManager.preferencesFlow.collect { prefs ->
                    rootView?.alpha = prefs.overlayAlpha.coerceIn(0.25f, 1.0f)
                }
            }
        }
    }

    private fun removeOverlay() {
        stateJob?.cancel()
        rootView?.let { runCatching { windowManager.removeView(it) } }
        rootView = null
        params = null
    }

    override fun onDestroy() {
        super.onDestroy()
        removeEditorMarkers()
        removeOverlay()
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.touchbridge.app.action.SHOW_OVERLAY"
        const val ACTION_HIDE = "com.touchbridge.app.action.HIDE_OVERLAY"
    }
}
