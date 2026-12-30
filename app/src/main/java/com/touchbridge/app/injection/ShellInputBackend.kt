package com.touchbridge.app.injection

import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.model.BackendType

/**
 * Fallback shell command adapter executing standard Android `input tap/swipe` commands
 * through the authorized Shizuku helper shell process.
 *
 * Platform limitation: `input tap` and `input swipe` are blocking single-touch shell
 * invocations and DO NOT support simultaneous multi-touch or smooth continuous joystick drags.
 */
class ShellInputBackend(private val shizukuBackend: ShizukuInputBackend) : InputBackend {

    override val type: BackendType = BackendType.SHELL_COMMAND
    override val displayName: String = "ADB Shell Command Fallback"
    override val supportsContinuousMultiTouch: Boolean = false

    override val isReady: Boolean
        get() = shizukuBackend.isReady

    override val statusDescription: String
        get() = if (isReady) {
            "Fallback ready (single-touch tap/swipe only; no multi-touch)"
        } else {
            "Requires active Shizuku shell helper"
        }

    override suspend fun dispatch(
        command: TouchCommand,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        if (!isReady) {
            return InjectionResult(false, type, "Shell helper is not active.")
        }
        val shellCmd = when (command) {
            is TouchCommand.Tap -> {
                val x = (command.point.x * screenWidth).toInt()
                val y = (command.point.y * screenHeight).toInt()
                "input tap $x $y"
            }
            is TouchCommand.Swipe -> {
                val s = command.stroke.points.firstOrNull()
                    ?: return InjectionResult(false, type, "Invalid stroke")
                val e = command.stroke.points.last()
                "input swipe ${(s.x * screenWidth).toInt()} ${(s.y * screenHeight).toInt()} " +
                    "${(e.x * screenWidth).toInt()} ${(e.y * screenHeight).toInt()} ${command.stroke.durationMs}"
            }
            is TouchCommand.PointerDown -> {
                "input tap ${(command.point.x * screenWidth).toInt()} ${(command.point.y * screenHeight).toInt()}"
            }
            is TouchCommand.DoubleTap -> {
                val x = (command.point.x * screenWidth).toInt()
                val y = (command.point.y * screenHeight).toInt()
                "input tap $x $y && input tap $x $y"
            }
            is TouchCommand.PointerMove,
            is TouchCommand.PointerUp,
            is TouchCommand.SwitchMode -> return InjectionResult(true, type, "Ignored on single-touch shell fallback")
        }
        val ok = shizukuBackend.runShellCommand(shellCmd)
        return InjectionResult(ok, type, if (ok) "Executed: $shellCmd" else "Shell command failed")
    }

    override suspend fun releaseAll(screenWidth: Int, screenHeight: Int) = Unit
    override fun shutdown() = Unit
}
