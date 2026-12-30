package com.touchbridge.app.engine

import com.touchbridge.app.model.GestureConfig
import com.touchbridge.app.model.GesturePresetType
import com.touchbridge.app.model.NormalizedPoint
import kotlin.math.cos
import kotlin.math.sin

data class GestureStroke(
    val points: List<NormalizedPoint>,
    val durationMs: Long,
    val holdAfterMs: Long = 0L
)

class GestureEngine {

    /**
     * Expands a [GestureConfig] into an ordered list of normalized touch points
     * ready for either Accessibility GestureDescription or Shizuku MotionEvent injection.
     */
    fun buildStroke(gesture: GestureConfig, steps: Int = 8): GestureStroke {
        val safeSteps = steps.coerceIn(2, 32)
        val points = (0..safeSteps).map { idx ->
            val t = idx.toFloat() / safeSteps.toFloat()
            NormalizedPoint(
                x = gesture.start.x + (gesture.end.x - gesture.start.x) * t,
                y = gesture.start.y + (gesture.end.y - gesture.start.y) * t
            ).clamped()
        }

        val holdAfter = when (gesture.presetType) {
            GesturePresetType.CHARGED_SHOT -> 180L
            GesturePresetType.DEFENSIVE_PRESSURE -> 120L
            GesturePresetType.SPRINT -> 100L
            else -> 0L
        }

        return GestureStroke(
            points = points,
            durationMs = gesture.durationMs.coerceIn(40L, 1500L),
            holdAfterMs = holdAfter
        )
    }

    /**
     * Computes an end coordinate from a start point, distance, and angle in degrees.
     * Useful in Mapping Studio when editing directional swipes like Finesse/Chip/Skill moves.
     */
    fun computeEndPoint(
        start: NormalizedPoint,
        distance: Float,
        directionDegrees: Float
    ): NormalizedPoint {
        val rad = Math.toRadians(directionDegrees.toDouble())
        return NormalizedPoint(
            x = start.x + (cos(rad) * distance).toFloat(),
            y = start.y + (sin(rad) * distance).toFloat()
        ).clamped()
    }

    fun presetLabel(type: GesturePresetType): String = when (type) {
        GesturePresetType.NORMAL_SHOT -> "Normal Shot"
        GesturePresetType.CHARGED_SHOT -> "Charged Shot"
        GesturePresetType.FINESSE_SHOT -> "Finesse Shot"
        GesturePresetType.CHIP_SHOT -> "Chip Shot"
        GesturePresetType.FAKE_SHOT -> "Fake Shot"
        GesturePresetType.GROUND_PASS -> "Ground Pass"
        GesturePresetType.DRIVEN_PASS -> "Driven Pass"
        GesturePresetType.THROUGH_BALL -> "Through Ball"
        GesturePresetType.LOB_THROUGH_BALL -> "Lob Through Ball"
        GesturePresetType.SPRINT -> "Sprint"
        GesturePresetType.SKILL_MOVE -> "Skill Move"
        GesturePresetType.PLAYER_SWITCH -> "Player Switch"
        GesturePresetType.DEFENSIVE_PRESSURE -> "Defensive Pressure"
        GesturePresetType.SLIDE_TACKLE -> "Slide Tackle"
        GesturePresetType.CUSTOM -> "Custom Gesture"
    }
}
