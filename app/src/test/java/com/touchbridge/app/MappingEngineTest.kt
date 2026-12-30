package com.touchbridge.app

import android.view.KeyEvent
import com.touchbridge.app.data.repository.DefaultProfiles
import com.touchbridge.app.engine.MappingEngine
import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.model.PlayMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingEngineTest {

    @Test
    fun selectButtonSwitchesModeBetweenAttackAndDefence() {
        val engine = MappingEngine()
        val profile = DefaultProfiles.createFcMobileClassicProfile("com.ea.gp.fifamobile")

        val toDef = engine.onKeyDown(KeyEvent.KEYCODE_BUTTON_SELECT, emptySet(), profile, PlayMode.ATTACK)
        assertEquals(1, toDef.size)
        assertTrue(toDef.first() is TouchCommand.SwitchMode)
        assertEquals(PlayMode.DEFENCE, (toDef.first() as TouchCommand.SwitchMode).nextMode)

        val toAtk = engine.onKeyDown(KeyEvent.KEYCODE_BUTTON_SELECT, emptySet(), profile, PlayMode.DEFENCE)
        assertEquals(PlayMode.ATTACK, (toAtk.first() as TouchCommand.SwitchMode).nextMode)
    }

    @Test
    fun modifierPlusShootProducesFinesseSwipe() {
        val engine = MappingEngine()
        val profile = DefaultProfiles.createFcMobileClassicProfile("com.ea.gp.fifamobile")

        val commands = engine.onKeyDown(
            keyCode = KeyEvent.KEYCODE_BUTTON_B,
            pressedModifiers = setOf(KeyEvent.KEYCODE_BUTTON_R1),
            profile = profile,
            mode = PlayMode.ATTACK
        )
        assertEquals(1, commands.size)
        assertTrue(commands.first() is TouchCommand.Swipe)
    }

    @Test
    fun stickMotionProducesDownMoveUpSequence() {
        val engine = MappingEngine()
        val profile = DefaultProfiles.createFcMobileClassicProfile("com.ea.gp.fifamobile")

        val down = engine.onLeftStickMotion(0.8f, 0f, profile)
        assertTrue(down.first() is TouchCommand.PointerDown)

        val move = engine.onLeftStickMotion(0.6f, 0.5f, profile)
        assertTrue(move.first() is TouchCommand.PointerMove)

        val up = engine.onLeftStickMotion(0f, 0f, profile)
        assertTrue(up.first() is TouchCommand.PointerUp)
    }

    @Test
    fun releaseAllReleasesActivePointers() {
        val engine = MappingEngine()
        val profile = DefaultProfiles.createFcMobileClassicProfile("com.ea.gp.fifamobile")

        engine.onLeftStickMotion(0.9f, 0.2f, profile)
        engine.onKeyDown(KeyEvent.KEYCODE_BUTTON_B, emptySet(), profile, PlayMode.ATTACK)

        val releases = engine.releaseAll()
        assertTrue(releases.all { it is TouchCommand.PointerUp })
        assertTrue(releases.size >= 2)
    }
}
