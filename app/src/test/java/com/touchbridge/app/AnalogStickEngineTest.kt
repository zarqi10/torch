package com.touchbridge.app

import com.touchbridge.app.engine.AnalogStickEngine
import com.touchbridge.app.model.AnalogStickConfig
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.ResponseCurve
import com.touchbridge.app.model.StickBoundaryMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalogStickEngineTest {

    private val engine = AnalogStickEngine()

    @Test
    fun deadZoneSuppressesSmallDrift() {
        val cfg = AnalogStickConfig(deadZone = 0.15f, center = NormalizedPoint(0.2f, 0.7f))
        val out = engine.process(0.05f, -0.08f, cfg)
        assertFalse(out.isActive)
        assertEquals(0f, out.magnitude, 0.0001f)
        assertEquals(0.2f, out.touchPoint.x, 0.0001f)
        assertEquals(0.7f, out.touchPoint.y, 0.0001f)
    }

    @Test
    fun fullRightDeflectionMovesToMaxRadius() {
        val cfg = AnalogStickConfig(
            deadZone = 0.1f,
            sensitivity = 1.0f,
            maxRadius = 0.12f,
            center = NormalizedPoint(0.20f, 0.70f)
        )
        val out = engine.process(1.0f, 0f, cfg)
        assertTrue(out.isActive)
        assertEquals(0.32f, out.touchPoint.x, 0.001f)
        assertEquals(0.70f, out.touchPoint.y, 0.001f)
    }

    @Test
    fun diagonalIsNormalizedInCircularMode() {
        val cfg = AnalogStickConfig(
            deadZone = 0.0f,
            boundaryMode = StickBoundaryMode.CIRCULAR,
            normalizeDiagonals = true,
            maxRadius = 0.10f,
            center = NormalizedPoint(0.5f, 0.5f)
        )
        val out = engine.process(1.0f, 1.0f, cfg)
        assertTrue(out.isActive)
        val radius = kotlin.math.hypot(out.x, out.y)
        assertEquals(1.0f, radius, 0.01f)
    }

    @Test
    fun axisInversionFlipsDirection() {
        val cfg = AnalogStickConfig(
            deadZone = 0.0f,
            invertX = true,
            invertY = true,
            maxRadius = 0.10f,
            center = NormalizedPoint(0.5f, 0.5f)
        )
        val out = engine.process(1.0f, 0.0f, cfg)
        assertEquals(-1.0f, out.x, 0.001f)
        assertEquals(0.40f, out.touchPoint.x, 0.001f)
    }

    @Test
    fun easeInCurveReducesMidRangeOutput() {
        val linear = engine.process(0.5f, 0f, AnalogStickConfig(deadZone = 0f, responseCurve = ResponseCurve.LINEAR))
        val easeIn = engine.process(0.5f, 0f, AnalogStickConfig(deadZone = 0f, responseCurve = ResponseCurve.EASE_IN))
        assertTrue(easeIn.magnitude < linear.magnitude)
    }
}
