package com.touchbridge.app.injection

import android.accessibilityservice.GestureDescription
import android.graphics.Path
import com.touchbridge.app.engine.MappingEngine
import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.model.BackendType
import com.touchbridge.app.service.TouchBridgeAccessibilityService
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Legitimate no-root backend using AccessibilityService.dispatchGesture().
 *
 * Platform limitation: Android's Accessibility gesture API can only run one gesture
 * at a time (dispatching a new one cancels any in-flight gesture) and cannot hold
 * multiple independent simultaneous pointers.
 *
 * Joystick support is built on *continued strokes*
 * ([GestureDescription.StrokeDescription] with `willContinue = true` chained via
 * `continueStroke()`): the stick press is dispatched as a continuing stroke and each
 * follow-up gesture drags the same finger without lifting it. This is required for
 * floating virtual joysticks in games (FC Mobile etc.), which ignore a stream of
 * disconnected quick taps. While the stick is held, short keep-alive continuation
 * segments (~120 ms) keep the press alive; button taps/swipes run exclusively and
 * briefly re-anchor the held stick afterwards.
 */
class AccessibilityInputBackend : InputBackend {

    override val type: BackendType = BackendType.ACCESSIBILITY_GESTURE
    override val displayName: String = "Accessibility Gesture Service"
    override val supportsContinuousMultiTouch: Boolean = false

    private val lock = Any()

    /**
     * A finger that is logically held down via a continued-stroke chain.
     * [stroke] is the last dispatched willContinue stroke to chain from;
     * [pendingX]/[pendingY] is the latest desired position;
     * [segmentSeq] guards against stale completion callbacks of cancelled segments.
     */
    private class HeldPointer(
        @Volatile var stroke: GestureDescription.StrokeDescription? = null,
        @Volatile var lastX: Float = 0f,
        @Volatile var lastY: Float = 0f,
        @Volatile var pendingX: Float = 0f,
        @Volatile var pendingY: Float = 0f,
        @Volatile var chainValid: Boolean = true,
        @Volatile var segmentInFlight: Boolean = false,
        @Volatile var segmentSeq: Long = 0L
    )

    private val heldPointers = ConcurrentHashMap<Int, HeldPointer>()

    /** Serializes tap/swipe/button gestures; also blocks stick keep-alives while one runs. */
    private val exclusiveMutex = Mutex()

    @Volatile
    private var exclusiveGestureInFlight = false

    override val isReady: Boolean
        get() = TouchBridgeAccessibilityService.instance != null

    override val statusDescription: String
        get() = if (isReady) {
            "Active (joystick drag, taps & swipes; limited simultaneous multi-touch)"
        } else {
            "Enable TouchBridge Input Service in Android Accessibility settings"
        }

    override suspend fun dispatch(
        command: TouchCommand,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        val service = TouchBridgeAccessibilityService.instance
            ?: return InjectionResult(
                success = false,
                backend = type,
                message = "AccessibilityService is not running."
            )

        return when (command) {
            is TouchCommand.SwitchMode -> InjectionResult(true, type, "Acknowledged")

            is TouchCommand.PointerDown -> handlePointerDown(service, command, screenWidth, screenHeight)
            is TouchCommand.PointerMove -> handlePointerMove(command, screenWidth, screenHeight)
            is TouchCommand.PointerUp -> handlePointerUp(service, command, screenWidth, screenHeight)

            is TouchCommand.Tap -> {
                val x = xOf(command.point.x, screenWidth)
                val y = yOf(command.point.y, screenHeight)
                val gesture = buildSinglePointGesture(x, y, command.durationMs.coerceIn(25L, 200L))
                val ok = runExclusive(service, gesture)
                reanchorHeldPointers(service)
                InjectionResult(ok, type, if (ok) "Gesture dispatched" else "Gesture cancelled or rejected by OS")
            }

            is TouchCommand.DoubleTap -> {
                val x = xOf(command.point.x, screenWidth)
                val y = yOf(command.point.y, screenHeight)
                val path = Path().apply { moveTo(x, y); lineTo(x + 0.5f, y + 0.5f) }
                val gesture = GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
                    .addStroke(GestureDescription.StrokeDescription(path, 110L, 45L))
                    .build()
                val ok = runExclusive(service, gesture)
                reanchorHeldPointers(service)
                InjectionResult(ok, type, if (ok) "Double tap dispatched" else "Double tap cancelled or rejected by OS")
            }

            is TouchCommand.Swipe -> {
                val pts = command.stroke.points
                if (pts.size < 2) {
                    InjectionResult(false, type, "Invalid swipe stroke")
                } else {
                    val path = Path().apply {
                        moveTo(xOf(pts.first().x, screenWidth), yOf(pts.first().y, screenHeight))
                        pts.drop(1).forEach { p ->
                            lineTo(xOf(p.x, screenWidth), yOf(p.y, screenHeight))
                        }
                    }
                    val gesture = GestureDescription.Builder()
                        .addStroke(
                            GestureDescription.StrokeDescription(
                                path,
                                0L,
                                command.stroke.durationMs.coerceIn(40L, 1200L)
                            )
                        )
                        .build()
                    val ok = runExclusive(service, gesture)
                    reanchorHeldPointers(service)
                    InjectionResult(ok, type, if (ok) "Swipe dispatched" else "Swipe cancelled or rejected by OS")
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Continuous pointer (joystick drag) via continued strokes
    // ---------------------------------------------------------------------

    private fun handlePointerDown(
        service: android.accessibilityservice.AccessibilityService,
        command: TouchCommand.PointerDown,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        val x = xOf(command.point.x, screenWidth)
        val y = yOf(command.point.y, screenHeight)

        if (command.pointerId == MappingEngine.LEFT_STICK_POINTER_ID) {
            synchronized(lock) {
                val existing = heldPointers[command.pointerId]
                if (existing != null) {
                    // Already pressed: treat as a drag target update.
                    existing.pendingX = x
                    existing.pendingY = y
                } else {
                    heldPointers[command.pointerId] = HeldPointer(
                        lastX = x,
                        lastY = y,
                        pendingX = x,
                        pendingY = y
                    )
                }
                pumpLocked(service)
            }
            return InjectionResult(true, type, "Stick anchored (continuous drag active)")
        }

        // Non-stick HOLD buttons keep the legacy tap-anchor behavior.
        val gesture = buildSinglePointGesture(x, y, 60L)
        val ok = runExclusive(service, gesture)
        reanchorHeldPointers(service)
        return InjectionResult(ok, type, if (ok) "PointerDown" else "PointerDown failed")
    }

    private fun handlePointerMove(
        command: TouchCommand.PointerMove,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        val x = xOf(command.point.x, screenWidth)
        val y = yOf(command.point.y, screenHeight)
        val service = TouchBridgeAccessibilityService.instance

        synchronized(lock) {
            val hp = heldPointers[command.pointerId]
            if (hp == null) {
                if (command.pointerId == MappingEngine.LEFT_STICK_POINTER_ID && service != null) {
                    // The press was lost (service restart, cancelled chain): re-anchor
                    // a fresh press at the move target so dragging continues.
                    heldPointers[command.pointerId] = HeldPointer(
                        lastX = x,
                        lastY = y,
                        pendingX = x,
                        pendingY = y
                    )
                    pumpLocked(service)
                    return InjectionResult(true, type, "Stick re-anchored at move target")
                }
                return InjectionResult(true, type, "Move ignored (pointer not held)")
            }
            hp.pendingX = x
            hp.pendingY = y
            if (service != null) {
                pumpLocked(service)
                return InjectionResult(
                    true,
                    type,
                    if (hp.segmentInFlight || exclusiveGestureInFlight)
                        "Stick drag update queued"
                    else
                        "Stick drag update"
                )
            }
        }
        return InjectionResult(true, type, "Stick drag queued (service unavailable)")
    }

    private fun handlePointerUp(
        service: android.accessibilityservice.AccessibilityService,
        command: TouchCommand.PointerUp,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        val hp = synchronized(lock) { heldPointers.remove(command.pointerId) }
            ?: return InjectionResult(true, type, "Acknowledged")

        val x = xOf(command.point.x, screenWidth)
        val y = yOf(command.point.y, screenHeight)

        // Final continuation segment with willContinue = false: the finger drags to the
        // release point and lifts, exactly like a real joystick release.
        val path = Path().apply {
            moveTo(hp.lastX, hp.lastY)
            if (abs(x - hp.lastX) < 0.25f && abs(y - hp.lastY) < 0.25f) {
                lineTo(x + 0.5f, y + 0.5f)
            } else {
                lineTo(x, y)
            }
        }
        val chainUsable = hp.chainValid && hp.stroke != null && !hp.segmentInFlight
        val stroke = if (chainUsable) {
            hp.stroke!!.continueStroke(path, 0L, STICK_FINAL_SEGMENT_MS, false)
        } else {
            GestureDescription.StrokeDescription(path, 0L, STICK_FINAL_SEGMENT_MS, false)
        }

        runCatching {
            service.dispatchGesture(
                GestureDescription.Builder().addStroke(stroke).build(),
                emptyCallback(),
                null
            )
        }
        return InjectionResult(true, type, "Stick released")
    }

    /**
     * Dispatches the next continuation segment for every held pointer (in practice
     * only the left-stick pointer is ever held). Moving targets get short fast
     * segments; an idle held stick gets periodic keep-alive segments so the press
     * stays down while the controller is deflected and held.
     * Must be called while holding [lock].
     */
    private fun pumpLocked(service: android.accessibilityservice.AccessibilityService) {
        if (exclusiveGestureInFlight) return
        heldPointers.values.forEach { hp -> pumpOneLocked(service, hp) }
    }

    private fun pumpOneLocked(
        service: android.accessibilityservice.AccessibilityService,
        hp: HeldPointer
    ) {
        if (hp.segmentInFlight || exclusiveGestureInFlight) return

        val startX = hp.lastX
        val startY = hp.lastY
        var targetX = hp.pendingX
        var targetY = hp.pendingY
        val moving = hypot(targetX - startX, targetY - startY) > 0.75f
        if (!moving) {
            targetX = startX
            targetY = startY
        }
        val segmentMs = if (moving) STICK_MOVE_SEGMENT_MS else STICK_IDLE_SEGMENT_MS

        val path = Path().apply {
            moveTo(startX, startY)
            if (moving) {
                lineTo(targetX, targetY)
            } else {
                lineTo(startX + 0.5f, startY + 0.5f)
            }
        }

        val stroke: GestureDescription.StrokeDescription =
            if (hp.chainValid && hp.stroke != null) {
                hp.stroke!!.continueStroke(path, 0L, segmentMs, true)
            } else {
                // Chain was broken (service restart or cancelled segment): re-press
                // the finger at its current position and start a fresh chain.
                GestureDescription.StrokeDescription(path, 0L, segmentMs, true)
            }

        hp.segmentSeq += 1L
        val seq = hp.segmentSeq
        hp.stroke = stroke
        hp.lastX = targetX
        hp.lastY = targetY
        hp.segmentInFlight = true
        hp.chainValid = true

        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = try {
            service.dispatchGesture(
                gesture,
                object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        val stale = synchronized(lock) {
                            if (hp.segmentSeq != seq) {
                                true
                            } else {
                                hp.segmentInFlight = false
                                false
                            }
                        }
                        if (!stale) pumpAfterCallback()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        val stale = synchronized(lock) {
                            if (hp.segmentSeq != seq) {
                                true
                            } else {
                                hp.segmentInFlight = false
                                hp.chainValid = false
                                false
                            }
                        }
                        if (!stale) pumpAfterCallback()
                    }
                },
                null
            )
        } catch (_: Throwable) {
            false
        }

        if (!dispatched) {
            synchronized(lock) {
                if (hp.segmentSeq == seq) {
                    hp.segmentInFlight = false
                    hp.chainValid = false
                }
            }
        }
    }

    private fun pumpAfterCallback() {
        val service = TouchBridgeAccessibilityService.instance ?: return
        synchronized(lock) { pumpLocked(service) }
    }

    /**
     * After an exclusive tap/swipe gesture (which cancelled the stick's stroke chain),
     * re-press the held finger at its last position with a fresh continuing stroke.
     */
    private fun reanchorHeldPointers(service: android.accessibilityservice.AccessibilityService) {
        synchronized(lock) {
            if (heldPointers.isEmpty()) return
            heldPointers.values.forEach { hp ->
                hp.chainValid = false
                hp.segmentInFlight = false
                hp.pendingX = hp.lastX
                hp.pendingY = hp.lastY
            }
            pumpLocked(service)
        }
    }

    /** Runs a self-contained gesture to completion, suppressing stick keep-alives meanwhile. */
    private suspend fun runExclusive(
        service: android.accessibilityservice.AccessibilityService,
        gesture: GestureDescription
    ): Boolean = exclusiveMutex.withLock {
        exclusiveGestureInFlight = true
        try {
            suspendCancellableCoroutine { cont ->
                val dispatched = service.dispatchGesture(
                    gesture,
                    object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null
                )
                if (!dispatched && cont.isActive) {
                    cont.resume(false)
                }
            }
        } finally {
            exclusiveGestureInFlight = false
        }
    }

    override suspend fun releaseAll(screenWidth: Int, screenHeight: Int) {
        val service = TouchBridgeAccessibilityService.instance
        val entries = synchronized(lock) {
            val copy = heldPointers.toList()
            heldPointers.clear()
            copy
        }
        if (service == null || entries.isEmpty()) return
        entries.forEach { (_, hp) ->
            val path = Path().apply {
                moveTo(hp.lastX, hp.lastY)
                lineTo(hp.lastX + 0.5f, hp.lastY + 0.5f)
            }
            val chainUsable = hp.chainValid && hp.stroke != null && !hp.segmentInFlight
            val stroke = if (chainUsable) {
                hp.stroke!!.continueStroke(path, 0L, STICK_FINAL_SEGMENT_MS, false)
            } else {
                GestureDescription.StrokeDescription(path, 0L, STICK_FINAL_SEGMENT_MS, false)
            }
            runCatching {
                service.dispatchGesture(
                    GestureDescription.Builder().addStroke(stroke).build(),
                    emptyCallback(),
                    null
                )
            }
        }
    }

    override fun shutdown() {
        synchronized(lock) { heldPointers.clear() }
        exclusiveGestureInFlight = false
    }

    private fun emptyCallback(): android.accessibilityservice.AccessibilityService.GestureResultCallback =
        object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {}

    private fun buildSinglePointGesture(x: Float, y: Float, durationMs: Long): GestureDescription {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 0.5f, y + 0.5f)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
    }

    private fun xOf(nx: Float, screenWidth: Int): Float =
        (nx * screenWidth).coerceIn(1f, (screenWidth - 1).coerceAtLeast(1).toFloat())

    private fun yOf(ny: Float, screenHeight: Int): Float =
        (ny * screenHeight).coerceIn(1f, (screenHeight - 1).coerceAtLeast(1).toFloat())

    private companion object {
        /** Duration of a moving continuation segment (drag responsiveness ~25 Hz). */
        const val STICK_MOVE_SEGMENT_MS = 40L

        /** Duration of an idle keep-alive segment while the stick is held steady. */
        const val STICK_IDLE_SEGMENT_MS = 120L

        /** Duration of the final segment that lifts the finger on release. */
        const val STICK_FINAL_SEGMENT_MS = 24L
    }
}
