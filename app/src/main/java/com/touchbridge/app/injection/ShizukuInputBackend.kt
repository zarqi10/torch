package com.touchbridge.app.injection

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.SystemClock
import android.view.MotionEvent
import com.touchbridge.app.BuildConfig
import com.touchbridge.app.IPrivilegedInput
import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.model.BackendType
import com.touchbridge.app.service.PrivilegedInputService
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku

/**
 * Primary no-root backend powered by Shizuku (activated via Wireless Debugging / ADB).
 *
 * Binds [PrivilegedInputService] running under shell UID to:
 * 1) Inject MotionEvents directly through Android's InputManager (multi-touch).
 * 2) Monitor raw analog stick axes via `getevent -l` while a game is foregrounded.
 */
class ShizukuInputBackend(private val context: Context) : InputBackend {

    override val type: BackendType = BackendType.SHIZUKU_PRIVILEGED
    override val displayName: String = "Shizuku Multi-Touch Backend"
    override val supportsContinuousMultiTouch: Boolean = true

    @Volatile
    private var privilegedBinder: IPrivilegedInput? = null

    @Volatile
    private var isBinding = false

    @Volatile
    private var bindStartedAtMs: Long = 0L

    @Volatile
    var lastBindError: String? = null
        private set

    @Volatile
    private var axisMonitorActive = false

    private val activePointers = mutableMapOf<Int, Pair<Float, Float>>()
    private var gestureDownTimeMs: Long = 0L

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, PrivilegedInputService::class.java.name))
            .daemon(false)
            .processNameSuffix("input_helper")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = IPrivilegedInput.Stub.asInterface(service)
            privilegedBinder = binder
            isBinding = false
            bindStartedAtMs = 0L
            lastBindError = null
            axisMonitorActive = runCatching { binder.startAxisMonitor() }.getOrDefault(false)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedBinder = null
            axisMonitorActive = false
            isBinding = false
            bindStartedAtMs = 0L
            lastBindError = "Shizuku helper disconnected"
        }
    }

    val isShizukuAvailable: Boolean
        get() = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    val hasShizukuPermission: Boolean
        get() = isShizukuAvailable &&
            runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }
                .getOrDefault(false)

    override val isReady: Boolean
        get() = hasShizukuPermission && (privilegedBinder?.let { runCatching { it.ping() }.getOrDefault(false) } == true)

    override val statusDescription: String
        get() = when {
            !isShizukuAvailable -> "Shizuku service not running (activate via Wireless Debugging)"
            !hasShizukuPermission -> "Shizuku running — permission required"
            privilegedBinder == null -> "Shizuku authorized — helper not bound yet"
            axisMonitorActive -> "Ready (multi-touch + background stick active)"
            else -> "Ready (continuous multi-touch active)"
        }

    fun bindHelper(): Boolean {
        if (!hasShizukuPermission) {
            lastBindError = "Shizuku permission not granted"
            return false
        }
        if (privilegedBinder != null) {
            return isReady
        }
        val now = System.currentTimeMillis()
        if (isBinding && (now - bindStartedAtMs) < 4000L) {
            lastBindError = "Already binding — wait a moment..."
            return true
        }
        return runCatching {
            isBinding = true
            bindStartedAtMs = now
            lastBindError = null
            Shizuku.bindUserService(serviceArgs, serviceConnection)
            true
        }.getOrElse { err ->
            isBinding = false
            bindStartedAtMs = 0L
            lastBindError = err.message ?: err.javaClass.simpleName
            false
        }
    }

    fun startAxisMonitor(): Boolean {
        val binder = privilegedBinder ?: return false
        val started = runCatching { binder.startAxisMonitor() }.getOrDefault(false)
        axisMonitorActive = started
        return started
    }

    fun stopAxisMonitor() {
        axisMonitorActive = false
        runCatching { privilegedBinder?.stopAxisMonitor() }
    }

    fun latestAxes(): FloatArray? {
        val binder = privilegedBinder ?: return null
        if (!axisMonitorActive) {
            axisMonitorActive = runCatching { binder.startAxisMonitor() }.getOrDefault(false)
            if (!axisMonitorActive) return null
        }
        return runCatching { binder.latestAxes() }.getOrNull()
    }

    fun runShellCommand(command: String): Boolean {
        return runCatching { privilegedBinder?.executeShellCommand(command) ?: false }.getOrDefault(false)
    }

    override suspend fun dispatch(
        command: TouchCommand,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        val binder = privilegedBinder
            ?: return InjectionResult(
                success = false,
                backend = type,
                message = statusDescription
            )

        return try {
            when (command) {
                is TouchCommand.SwitchMode -> InjectionResult(true, type, "Mode switched", true)
                is TouchCommand.Tap -> {
                    val x = command.point.x * screenWidth
                    val y = command.point.y * screenHeight
                    val okDown = dispatchPointerDown(binder, command.pointerId, x, y)
                    delay(command.durationMs.coerceIn(30L, 180L))
                    val okUp = dispatchPointerUp(binder, command.pointerId, x, y)
                    InjectionResult(okDown && okUp, type, if (okDown && okUp) "Tap injected" else "Tap failed", true)
                }
                is TouchCommand.DoubleTap -> {
                    val x = command.point.x * screenWidth
                    val y = command.point.y * screenHeight
                    dispatchPointerDown(binder, command.pointerId, x, y)
                    delay(40L)
                    dispatchPointerUp(binder, command.pointerId, x, y)
                    delay(65L)
                    dispatchPointerDown(binder, command.pointerId, x, y)
                    delay(40L)
                    val ok = dispatchPointerUp(binder, command.pointerId, x, y)
                    InjectionResult(ok, type, if (ok) "Double tap injected" else "Double tap failed", true)
                }
                is TouchCommand.PointerDown -> {
                    val ok = dispatchPointerDown(
                        binder,
                        command.pointerId,
                        command.point.x * screenWidth,
                        command.point.y * screenHeight
                    )
                    InjectionResult(ok, type, if (ok) "Pointer down" else "Pointer down failed", true)
                }
                is TouchCommand.PointerMove -> {
                    val ok = dispatchPointerMove(
                        binder,
                        command.pointerId,
                        command.point.x * screenWidth,
                        command.point.y * screenHeight
                    )
                    InjectionResult(ok, type, if (ok) "Pointer move" else "Pointer move failed", true)
                }
                is TouchCommand.PointerUp -> {
                    val ok = dispatchPointerUp(
                        binder,
                        command.pointerId,
                        command.point.x * screenWidth,
                        command.point.y * screenHeight
                    )
                    InjectionResult(ok, type, if (ok) "Pointer up" else "Pointer up failed", true)
                }
                is TouchCommand.Swipe -> {
                    val pts = command.stroke.points
                    if (pts.size < 2) {
                        return InjectionResult(false, type, "Empty swipe stroke", true)
                    }
                    val stepDelay = (command.stroke.durationMs / (pts.size - 1).coerceAtLeast(1)).coerceAtLeast(8L)
                    var ok = dispatchPointerDown(
                        binder,
                        command.pointerId,
                        pts.first().x * screenWidth,
                        pts.first().y * screenHeight
                    )
                    pts.drop(1).forEach { pt ->
                        delay(stepDelay)
                        ok = ok && dispatchPointerMove(
                            binder,
                            command.pointerId,
                            pt.x * screenWidth,
                            pt.y * screenHeight
                        )
                    }
                    if (command.stroke.holdAfterMs > 0L) delay(command.stroke.holdAfterMs)
                    ok = ok && dispatchPointerUp(
                        binder,
                        command.pointerId,
                        pts.last().x * screenWidth,
                        pts.last().y * screenHeight
                    )
                    InjectionResult(ok, type, if (ok) "Swipe injected" else "Swipe failed", true)
                }
            }
        } catch (t: Throwable) {
            InjectionResult(false, type, t.message ?: "Shizuku IPC error", true)
        }
    }

    @Synchronized
    private fun dispatchPointerDown(binder: IPrivilegedInput, pointerId: Int, x: Float, y: Float): Boolean {
        val now = SystemClock.uptimeMillis()
        if (activePointers.isEmpty()) {
            gestureDownTimeMs = now
        }
        activePointers[pointerId] = x to y
        val action = if (activePointers.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN
        return sendSnapshot(binder, action, pointerId, now)
    }

    @Synchronized
    private fun dispatchPointerMove(binder: IPrivilegedInput, pointerId: Int, x: Float, y: Float): Boolean {
        if (!activePointers.containsKey(pointerId)) {
            return dispatchPointerDown(binder, pointerId, x, y)
        }
        activePointers[pointerId] = x to y
        return sendSnapshot(binder, MotionEvent.ACTION_MOVE, pointerId, SystemClock.uptimeMillis())
    }

    @Synchronized
    private fun dispatchPointerUp(binder: IPrivilegedInput, pointerId: Int, x: Float, y: Float): Boolean {
        if (!activePointers.containsKey(pointerId)) return true
        activePointers[pointerId] = x to y
        val action = if (activePointers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP
        val ok = sendSnapshot(binder, action, pointerId, SystemClock.uptimeMillis())
        activePointers.remove(pointerId)
        return ok
    }

    private fun sendSnapshot(
        binder: IPrivilegedInput,
        action: Int,
        targetPointerId: Int,
        eventTime: Long
    ): Boolean {
        val entries = activePointers.entries.toList()
        val ids = IntArray(entries.size) { entries[it].key }
        val xs = FloatArray(entries.size) { entries[it].value.first }
        val ys = FloatArray(entries.size) { entries[it].value.second }
        val actionIndex = ids.indexOf(targetPointerId).coerceAtLeast(0)
        return binder.injectMultiTouch(action, actionIndex, ids, xs, ys, gestureDownTimeMs, eventTime)
    }

    override suspend fun releaseAll(screenWidth: Int, screenHeight: Int) {
        val binder = privilegedBinder ?: return
        val ids = activePointers.keys.toList()
        ids.forEach { pid ->
            val pos = activePointers[pid] ?: (screenWidth * 0.5f to screenHeight * 0.5f)
            runCatching { dispatchPointerUp(binder, pid, pos.first, pos.second) }
        }
        activePointers.clear()
    }

    override fun shutdown() {
        runCatching {
            if (privilegedBinder != null) {
                privilegedBinder?.stopAxisMonitor()
                Shizuku.unbindUserService(serviceArgs, serviceConnection, true)
            }
        }
        axisMonitorActive = false
        privilegedBinder = null
        activePointers.clear()
    }
}
