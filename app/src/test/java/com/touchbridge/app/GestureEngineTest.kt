package com.touchbridge.app

import com.touchbridge.app.engine.GestureEngine
import com.touchbridge.app.model.GestureConfig
import com.touchbridge.app.model.GesturePresetType
import com.touchbridge.app.model.NormalizedPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureEngineTest {

    private val engine = GestureEngine()

    @Test
    fun buildStrokeGeneratesExpectedEndpoints() {
        val gesture = GestureConfig(
            id = "g1",
            name = "Finesse Shot",
            presetType = GesturePresetType.FINESSE_SHOT,
            start = NormalizedPoint(0.85f, 0.70f),
            end = NormalizedPoint(0.85f, 0.85f),
            durationMs = 180L,
            activationKeyCode = 97
        )
        val stroke = engine.buildStroke(gesture, steps = 5)
        assertEquals(6, stroke.points.size)
        assertEquals(0.85f, stroke.points.first().x, 0.0001f)
        assertEquals(0.70f, stroke.points.first().y, 0.0001f)
        assertEquals(0.85f, stroke.points.last().x, 0.0001f)
        assertEquals(0.85f, stroke.points.last().y, 0.0001f)
    }

    @Test
    fun computeEndPointClampsToUnitSquare() {
        val end = engine.computeEndPoint(NormalizedPoint(0.95f, 0.95f), distance = 0.25f, directionDegrees = 0f)
        assertTrue(end.x <= 1.0f && end.x >= 0.0f)
        assertTrue(end.y <= 1.0f && end.y >= 0.0f)
    }
}
