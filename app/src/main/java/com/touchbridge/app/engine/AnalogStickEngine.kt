package com.touchbridge.app.engine

import com.touchbridge.app.model.AnalogStickConfig
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.ResponseCurve
import com.touchbridge.app.model.StickBoundaryMode
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign

data class ProcessedStickOutput(
    val x: Float,
    val y: Float,
    val magnitude: Float,
    val isActive: Boolean,
    val touchPoint: NormalizedPoint
)

/**
 * Low-latency exponential smoother for raw Bluetooth analog axes.
 * Reduces 1-2% potentiometer jitter while snapping instantly to zero on release.
 */
class StickSmoother(private val alpha: Float = 0.65f) {
    private var sx = 0f
    private var sy = 0f

    fun filter(x: Float, y: Float, snapZeroThreshold: Float = 0.04f): Pair<Float, Float> {
        if (hypot(x, y) <= snapZeroThreshold) {
            sx = 0f
            sy = 0f
            return 0f to 0f
        }
        val a = alpha.coerceIn(0.15f, 1.0f)
        sx = (sx * (1f - a)) + (x * a)
        sy = (sy * (1f - a)) + (y * a)
        return sx to sy
    }

    fun reset() {
        sx = 0f
        sy = 0f
    }
}

class AnalogStickEngine {

    /**
     * Converts raw analog axis values [-1..1] into calibrated normalized touchscreen coordinates.
     * Supports dead-zone, sensitivity, axis inversion, circular/square boundary modes,
     * diagonal normalization, and non-linear response curves.
     */
    fun process(rawX: Float, rawY: Float, config: AnalogStickConfig): ProcessedStickOutput {
        val clampedX = rawX.coerceIn(-1f, 1f)
        val clampedY = rawY.coerceIn(-1f, 1f)

        val invertedX = if (config.invertX) -clampedX else clampedX
        val invertedY = if (config.invertY) -clampedY else clampedY

        val deadZone = config.deadZone.coerceIn(0f, 0.85f)
        val rawMagnitude = hypot(invertedX, invertedY)

        if (rawMagnitude <= deadZone) {
            return ProcessedStickOutput(
                x = 0f,
                y = 0f,
                magnitude = 0f,
                isActive = false,
                touchPoint = config.center.clamped()
            )
        }

        // Rescale magnitude smoothly from [deadZone..1] to [0..1]
        val rescaledMag = ((rawMagnitude - deadZone) / (1f - deadZone)).coerceIn(0f, 1f)
        val curvedMag = applyCurve(rescaledMag, config.responseCurve)
        val scaledMag = (curvedMag * config.sensitivity).coerceIn(0f, 1f)

        var dirX = invertedX / rawMagnitude
        var dirY = invertedY / rawMagnitude

        if (config.boundaryMode == StickBoundaryMode.SQUARE) {
            val maxAxis = maxOf(abs(dirX), abs(dirY)).coerceAtLeast(1e-5f)
            dirX /= maxAxis
            dirY /= maxAxis
        } else if (config.normalizeDiagonals) {
            val norm = hypot(dirX, dirY).coerceAtLeast(1e-5f)
            dirX /= norm
            dirY /= norm
        }

        val outX = (dirX * scaledMag).coerceIn(-1f, 1f)
        val outY = (dirY * scaledMag).coerceIn(-1f, 1f)

        val touchX = config.center.x + (outX * config.maxRadius)
        val touchY = config.center.y + (outY * config.maxRadius)

        return ProcessedStickOutput(
            x = outX,
            y = outY,
            magnitude = scaledMag,
            isActive = true,
            touchPoint = NormalizedPoint(touchX, touchY).clamped()
        )
    }

    private fun applyCurve(value: Float, curve: ResponseCurve): Float {
        val v = value.coerceIn(0f, 1f)
        return when (curve) {
            ResponseCurve.LINEAR -> v
            ResponseCurve.EASE_IN -> v.pow(1.8f)
            ResponseCurve.EASE_OUT -> 1f - (1f - v).pow(1.8f)
            ResponseCurve.PRECISION -> (0.55f * v) + (0.45f * v.pow(2.4f))
        }
    }

    /**
     * Helper to convert a single axis value with dead-zone (for trigger/hat normalization).
     */
    fun applyDeadZone1D(raw: Float, deadZone: Float): Float {
        val absVal = abs(raw)
        if (absVal <= deadZone) return 0f
        val rescaled = ((absVal - deadZone) / (1f - deadZone)).coerceIn(0f, 1f)
        return rescaled * sign(raw)
    }
}
