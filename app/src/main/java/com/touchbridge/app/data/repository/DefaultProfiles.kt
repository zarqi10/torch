package com.touchbridge.app.data.repository

import android.view.KeyEvent
import com.touchbridge.app.model.ActionType
import com.touchbridge.app.model.AnalogStickConfig
import com.touchbridge.app.model.ButtonMapping
import com.touchbridge.app.model.GameProfile
import com.touchbridge.app.model.GestureConfig
import com.touchbridge.app.model.GesturePresetType
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.OrientationMode
import com.touchbridge.app.model.PlayMode

/**
 * Provides editable starting templates for EA SPORTS FC Mobile (Classic Controls).
 * Default normalized [0.0..1.0] coordinates are measured directly from the user's
 * Xiaomi Redmi Note 14 4G (20:9 landscape) Attack & Defence screenshots:
 * - Left Stick (AUTO):   (0.165, 0.700)
 * - Pass / Switch:       (0.775, 0.875)
 * - Through / 2nd Def:   (0.810, 0.660)
 * - Shoot / Slide:       (0.900, 0.600)
 * - Sprint & Skill/Tkl:  (0.890, 0.840)
 * - Pause Menu:          (0.916, 0.062)
 * - Tactics Dropdown:    (0.780, 0.062)
 */
object DefaultProfiles {

    const val FC_MOBILE_DEFAULT_ID = "fc_mobile_classic_default"

    fun createFcMobileClassicProfile(detectedPackageName: String = ""): GameProfile {
        val leftStickCenter = NormalizedPoint(0.165f, 0.700f)
        val passOrSwitch = NormalizedPoint(0.775f, 0.875f)
        val throughOr2ndDef = NormalizedPoint(0.810f, 0.660f)
        val shootOrSlide = NormalizedPoint(0.900f, 0.600f)
        val sprintOrTackle = NormalizedPoint(0.890f, 0.840f)
        val pauseMenu = NormalizedPoint(0.916f, 0.062f)
        val tacticsDropdown = NormalizedPoint(0.780f, 0.062f)

        val mappings = listOf(
            // --- Attacking Mode (measured from screenshot) ---
            ButtonMapping(
                id = "atk_pass",
                label = "Pass (A)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_A,
                actionType = ActionType.TAP,
                position = passOrSwitch,
                gesturePreset = GesturePresetType.GROUND_PASS
            ),
            ButtonMapping(
                id = "atk_shoot",
                label = "Shoot (B)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_B,
                actionType = ActionType.HOLD,
                position = shootOrSlide,
                durationMs = 220L,
                gesturePreset = GesturePresetType.NORMAL_SHOT
            ),
            ButtonMapping(
                id = "atk_through",
                label = "Through (X)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_X,
                actionType = ActionType.TAP,
                position = throughOr2ndDef,
                gesturePreset = GesturePresetType.THROUGH_BALL
            ),
            ButtonMapping(
                id = "atk_sprint_skill",
                label = "Sprint / Skill (Y)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_Y,
                actionType = ActionType.HOLD,
                position = sprintOrTackle,
                durationMs = 150L,
                gesturePreset = GesturePresetType.SPRINT
            ),
            ButtonMapping(
                id = "atk_sprint_mod",
                label = "Sprint (R1)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_R1,
                actionType = ActionType.HOLD,
                position = sprintOrTackle,
                durationMs = 150L,
                gesturePreset = GesturePresetType.SPRINT
            ),
            ButtonMapping(
                id = "atk_tactics",
                label = "Tactics (L1)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_L1,
                actionType = ActionType.TAP,
                position = tacticsDropdown
            ),
            ButtonMapping(
                id = "atk_pause",
                label = "Pause (Start)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_START,
                actionType = ActionType.TAP,
                position = pauseMenu
            ),
            ButtonMapping(
                id = "atk_mode_toggle",
                label = "Mode Switch (Select)",
                mode = PlayMode.ATTACK,
                keyCode = KeyEvent.KEYCODE_BUTTON_SELECT,
                actionType = ActionType.MODE_SWITCH,
                position = NormalizedPoint(0.50f, 0.06f)
            ),

            // --- Defending Mode (same exact HUD slot positions) ---
            ButtonMapping(
                id = "def_switch_a",
                label = "Switch (A)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_A,
                actionType = ActionType.TAP,
                position = passOrSwitch,
                gesturePreset = GesturePresetType.PLAYER_SWITCH
            ),
            ButtonMapping(
                id = "def_slide",
                label = "Slide / Clear (B)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_B,
                actionType = ActionType.TAP,
                position = shootOrSlide,
                gesturePreset = GesturePresetType.SLIDE_TACKLE
            ),
            ButtonMapping(
                id = "def_second_def",
                label = "2nd Def (X)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_X,
                actionType = ActionType.HOLD,
                position = throughOr2ndDef,
                durationMs = 200L,
                gesturePreset = GesturePresetType.DEFENSIVE_PRESSURE
            ),
            ButtonMapping(
                id = "def_sprint_tackle_y",
                label = "Sprint & Tackle (Y)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_Y,
                actionType = ActionType.HOLD,
                position = sprintOrTackle,
                durationMs = 150L,
                gesturePreset = GesturePresetType.SPRINT
            ),
            ButtonMapping(
                id = "def_switch_l",
                label = "Switch (L1)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_L1,
                actionType = ActionType.TAP,
                position = passOrSwitch,
                gesturePreset = GesturePresetType.PLAYER_SWITCH
            ),
            ButtonMapping(
                id = "def_sprint_r",
                label = "Sprint & Tackle (R1)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_R1,
                actionType = ActionType.HOLD,
                position = sprintOrTackle,
                gesturePreset = GesturePresetType.SPRINT
            ),
            ButtonMapping(
                id = "def_pause",
                label = "Pause (Start)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_START,
                actionType = ActionType.TAP,
                position = pauseMenu
            ),
            ButtonMapping(
                id = "def_mode_toggle",
                label = "Mode Switch (Select)",
                mode = PlayMode.DEFENCE,
                keyCode = KeyEvent.KEYCODE_BUTTON_SELECT,
                actionType = ActionType.MODE_SWITCH,
                position = NormalizedPoint(0.50f, 0.06f)
            )
        )

        val gestures = listOf(
            // Shoot swipes
            GestureConfig(
                id = "gst_finesse_shot",
                name = "Finesse Shot (Shoot ↓)",
                presetType = GesturePresetType.FINESSE_SHOT,
                start = shootOrSlide,
                end = NormalizedPoint(shootOrSlide.x, (shootOrSlide.y + 0.12f).coerceAtMost(0.98f)),
                durationMs = 160L,
                swipeDistance = 0.12f,
                directionDegrees = 90f,
                activationKeyCode = KeyEvent.KEYCODE_BUTTON_B,
                modifierKeyCode = KeyEvent.KEYCODE_BUTTON_R1
            ),
            GestureConfig(
                id = "gst_chip_shot",
                name = "Chip Shot (Shoot ↑)",
                presetType = GesturePresetType.CHIP_SHOT,
                start = shootOrSlide,
                end = NormalizedPoint(shootOrSlide.x, (shootOrSlide.y - 0.12f).coerceAtLeast(0.05f)),
                durationMs = 160L,
                swipeDistance = 0.12f,
                directionDegrees = -90f,
                activationKeyCode = KeyEvent.KEYCODE_BUTTON_B,
                modifierKeyCode = KeyEvent.KEYCODE_BUTTON_L1
            ),
            GestureConfig(
                id = "gst_fake_shot",
                name = "Fake Shot (Shoot ←)",
                presetType = GesturePresetType.FAKE_SHOT,
                start = shootOrSlide,
                end = NormalizedPoint((shootOrSlide.x - 0.10f).coerceAtLeast(0.05f), shootOrSlide.y),
                durationMs = 130L,
                swipeDistance = 0.10f,
                directionDegrees = 180f,
                activationKeyCode = KeyEvent.KEYCODE_DPAD_LEFT
            ),
            // Pass swipes
            GestureConfig(
                id = "gst_lob_pass",
                name = "Lob Pass / Cross (Pass ↑)",
                presetType = GesturePresetType.CUSTOM,
                start = passOrSwitch,
                end = NormalizedPoint(passOrSwitch.x, (passOrSwitch.y - 0.12f).coerceAtLeast(0.05f)),
                durationMs = 150L,
                swipeDistance = 0.12f,
                directionDegrees = -90f,
                activationKeyCode = KeyEvent.KEYCODE_BUTTON_A,
                modifierKeyCode = KeyEvent.KEYCODE_BUTTON_L1
            ),
            GestureConfig(
                id = "gst_driven_pass",
                name = "Driven Pass / Low Cross (Pass →)",
                presetType = GesturePresetType.DRIVEN_PASS,
                start = passOrSwitch,
                end = NormalizedPoint((passOrSwitch.x + 0.10f).coerceAtMost(0.98f), passOrSwitch.y),
                durationMs = 140L,
                swipeDistance = 0.10f,
                directionDegrees = 0f,
                activationKeyCode = KeyEvent.KEYCODE_BUTTON_A,
                modifierKeyCode = KeyEvent.KEYCODE_BUTTON_R1
            ),
            GestureConfig(
                id = "gst_pass_and_go",
                name = "Pass and Go (Pass ↓)",
                presetType = GesturePresetType.CUSTOM,
                start = passOrSwitch,
                end = NormalizedPoint(passOrSwitch.x, (passOrSwitch.y + 0.10f).coerceAtMost(0.98f)),
                durationMs = 140L,
                swipeDistance = 0.10f,
                directionDegrees = 90f,
                activationKeyCode = KeyEvent.KEYCODE_DPAD_DOWN
            ),
            // Through swipes
            GestureConfig(
                id = "gst_lob_through",
                name = "Lob Through / Trigger Run (Through ↑)",
                presetType = GesturePresetType.LOB_THROUGH_BALL,
                start = throughOr2ndDef,
                end = NormalizedPoint(throughOr2ndDef.x, (throughOr2ndDef.y - 0.12f).coerceAtLeast(0.05f)),
                durationMs = 160L,
                swipeDistance = 0.12f,
                directionDegrees = -90f,
                activationKeyCode = KeyEvent.KEYCODE_BUTTON_X,
                modifierKeyCode = KeyEvent.KEYCODE_BUTTON_L1
            ),
            // Defence: GK Rush (2nd Def ↓)
            GestureConfig(
                id = "gst_gk_rush",
                name = "GK Rush (2nd Def ↓)",
                presetType = GesturePresetType.DEFENSIVE_PRESSURE,
                start = throughOr2ndDef,
                end = NormalizedPoint(throughOr2ndDef.x, (throughOr2ndDef.y + 0.12f).coerceAtMost(0.98f)),
                durationMs = 160L,
                swipeDistance = 0.12f,
                directionDegrees = 90f,
                activationKeyCode = KeyEvent.KEYCODE_BUTTON_X,
                modifierKeyCode = KeyEvent.KEYCODE_BUTTON_R1
            ),
            // Skill move (Sprint & Skill ↑)
            GestureConfig(
                id = "gst_skill_up",
                name = "Skill Move (Sprint & Skill ↑)",
                presetType = GesturePresetType.SKILL_MOVE,
                start = sprintOrTackle,
                end = NormalizedPoint(sprintOrTackle.x, (sprintOrTackle.y - 0.11f).coerceAtLeast(0.05f)),
                durationMs = 130L,
                swipeDistance = 0.11f,
                directionDegrees = -90f,
                activationKeyCode = KeyEvent.KEYCODE_DPAD_UP
            )
        )

        return GameProfile(
            id = FC_MOBILE_DEFAULT_ID,
            name = "FC Mobile – Classic Controls",
            packageName = detectedPackageName,
            gameName = "EA SPORTS FC Mobile",
            orientation = OrientationMode.LANDSCAPE,
            description = "Calibrated from Redmi Note 14 4G screenshots. Includes Pass/Through/Shoot/Sprint swipes, 2nd Def GK Rush, and separate Attack/Defence modes.",
            leftStick = AnalogStickConfig(
                deadZone = 0.14f,
                sensitivity = 1.0f,
                maxRadius = 0.105f,
                center = leftStickCenter
            ),
            mappings = mappings,
            gestures = gestures,
            isDefault = true
        )
    }
}
