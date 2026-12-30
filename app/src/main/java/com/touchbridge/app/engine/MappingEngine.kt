package com.touchbridge.app.engine

import com.touchbridge.app.model.ActionType
import com.touchbridge.app.model.GameProfile
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.PlayMode
import kotlin.math.hypot

sealed interface TouchCommand {
    data class Tap(val pointerId: Int, val point: NormalizedPoint, val durationMs: Long) : TouchCommand
    data class DoubleTap(val pointerId: Int, val point: NormalizedPoint) : TouchCommand
    data class PointerDown(val pointerId: Int, val point: NormalizedPoint) : TouchCommand
    data class PointerMove(val pointerId: Int, val point: NormalizedPoint) : TouchCommand
    data class PointerUp(val pointerId: Int, val point: NormalizedPoint) : TouchCommand
    data class Swipe(val pointerId: Int, val stroke: GestureStroke) : TouchCommand
    data class SwitchMode(val nextMode: PlayMode) : TouchCommand
}

class MappingEngine(
    private val analogEngine: AnalogStickEngine = AnalogStickEngine(),
    private val gestureEngine: GestureEngine = GestureEngine()
) {
    private val activePointerByKey = mutableMapOf<Int, Int>()
    private val activePointByKey = mutableMapOf<Int, NormalizedPoint>()
    private var leftStickDown = false
    private var lastLeftPoint = NormalizedPoint(0.165f, 0.700f)

    companion object {
        const val LEFT_STICK_POINTER_ID = 0
        private const val BUTTON_POINTER_BASE = 1
        private const val MAX_BUTTON_POINTERS = 8
        private const val DEADZONE_RELEASE_RATIO = 0.85f
    }

    fun onKeyDown(
        keyCode: Int,
        pressedModifiers: Set<Int>,
        profile: GameProfile,
        mode: PlayMode
    ): List<TouchCommand> {
        // 1. Check gesture combos (activation + optional modifier) first
        val matchedGesture = profile.gestures.firstOrNull { g ->
            g.activationKeyCode == keyCode &&
                g.modifierKeyCode != null &&
                pressedModifiers.contains(g.modifierKeyCode)
        }
        if (matchedGesture != null) {
            val pointerId = allocatePointer(keyCode)
            val stroke = gestureEngine.buildStroke(matchedGesture)
            return listOf(TouchCommand.Swipe(pointerId, stroke))
        }

        // 2. Check standalone gestures without modifier
        val standaloneGesture = profile.gestures.firstOrNull { g ->
            g.activationKeyCode == keyCode && g.modifierKeyCode == null
        }

        // 3. Check button mappings for active play mode
        val mapping = profile.mappings.firstOrNull { it.mode == mode && it.keyCode == keyCode }
            ?: if (standaloneGesture != null) {
                val pointerId = allocatePointer(keyCode)
                return listOf(TouchCommand.Swipe(pointerId, gestureEngine.buildStroke(standaloneGesture)))
            } else {
                return emptyList()
            }

        return when (mapping.actionType) {
            ActionType.MODE_SWITCH -> {
                val next = if (mode == PlayMode.ATTACK) PlayMode.DEFENCE else PlayMode.ATTACK
                listOf(TouchCommand.SwitchMode(next))
            }
            ActionType.TAP -> {
                val pid = allocatePointer(keyCode)
                listOf(TouchCommand.Tap(pid, mapping.position.clamped(), mapping.durationMs))
            }
            ActionType.DOUBLE_TAP -> {
                val pid = allocatePointer(keyCode)
                listOf(TouchCommand.DoubleTap(pid, mapping.position.clamped()))
            }
            ActionType.HOLD, ActionType.MACRO -> {
                val pid = allocatePointer(keyCode)
                val pt = mapping.position.clamped()
                activePointByKey[keyCode] = pt
                listOf(TouchCommand.PointerDown(pid, pt))
            }
            ActionType.SWIPE -> {
                val pid = allocatePointer(keyCode)
                val end = (mapping.endPosition ?: NormalizedPoint(mapping.position.x, mapping.position.y - 0.10f)).clamped()
                val stroke = GestureStroke(
                    points = listOf(mapping.position.clamped(), end),
                    durationMs = mapping.durationMs.coerceIn(40L, 1500L)
                )
                listOf(TouchCommand.Swipe(pid, stroke))
            }
            ActionType.JOYSTICK -> emptyList()
        }
    }

    fun onKeyUp(keyCode: Int): List<TouchCommand> {
        val pid = activePointerByKey.remove(keyCode) ?: return emptyList()
        val pt = activePointByKey.remove(keyCode) ?: return emptyList()
        return listOf(TouchCommand.PointerUp(pid, pt))
    }

    /**
     * Pro-grade virtual joystick handler:
     * - Anchors the initial PointerDown dead-center on the configured ring, then immediately
     *   drags via PointerMove to the stick target (fixes floating-stick misalignment in FC Mobile).
     * - Uses dead-zone hysteresis (85% release threshold) to prevent edge chatter.
     */
    fun onLeftStickMotion(rawX: Float, rawY: Float, profile: GameProfile): List<TouchCommand> {
        val cfg = profile.leftStick
        val effectiveConfig = if (leftStickDown) {
            cfg.copy(deadZone = (cfg.deadZone * DEADZONE_RELEASE_RATIO).coerceIn(0f, 0.85f))
        } else {
            cfg
        }
        val processed = analogEngine.process(rawX, rawY, effectiveConfig)
        return if (processed.isActive) {
            lastLeftPoint = processed.touchPoint
            if (!leftStickDown) {
                leftStickDown = true
                val center = cfg.center.clamped()
                val dist = hypot(processed.touchPoint.x - center.x, processed.touchPoint.y - center.y)
                if (dist > 0.004f) {
                    listOf(
                        TouchCommand.PointerDown(LEFT_STICK_POINTER_ID, center),
                        TouchCommand.PointerMove(LEFT_STICK_POINTER_ID, processed.touchPoint)
                    )
                } else {
                    listOf(TouchCommand.PointerDown(LEFT_STICK_POINTER_ID, center))
                }
            } else {
                listOf(TouchCommand.PointerMove(LEFT_STICK_POINTER_ID, processed.touchPoint))
            }
        } else {
            if (leftStickDown) {
                leftStickDown = false
                listOf(TouchCommand.PointerUp(LEFT_STICK_POINTER_ID, lastLeftPoint))
            } else {
                emptyList()
            }
        }
    }

    fun releaseAll(): List<TouchCommand> {
        val commands = mutableListOf<TouchCommand>()
        if (leftStickDown) {
            leftStickDown = false
            commands.add(TouchCommand.PointerUp(LEFT_STICK_POINTER_ID, lastLeftPoint))
        }
        activePointerByKey.forEach { (keyCode, pid) ->
            val pt = activePointByKey[keyCode] ?: NormalizedPoint(0.5f, 0.5f)
            commands.add(TouchCommand.PointerUp(pid, pt))
        }
        activePointerByKey.clear()
        activePointByKey.clear()
        return commands
    }

    private fun allocatePointer(keyCode: Int): Int {
        activePointerByKey[keyCode]?.let { return it }
        val used = activePointerByKey.values.toSet()
        for (i in BUTTON_POINTER_BASE until BUTTON_POINTER_BASE + MAX_BUTTON_POINTERS) {
            if (i !in used) {
                activePointerByKey[keyCode] = i
                return i
            }
        }
        return BUTTON_POINTER_BASE
    }
}
