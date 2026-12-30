package com.touchbridge.app

import com.touchbridge.app.engine.GetEventParsing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Regression tests for the getevent parsing that feeds the in-game analog stick
 * monitor. The original parser assumed fixed token offsets and read the *timestamp*
 * as the axis name, so no axis value ever updated and the left joystick was dead
 * in game while the in-app (framework MotionEvent) preview kept working.
 */
class GetEventParsingTest {

    // ------------------------------------------------------------------
    // Live `getevent -l` lines
    // ------------------------------------------------------------------

    @Test
    fun liveLineWithDevicePathIsParsed() {
        val line = "[  4567.892345] /dev/input/event5: EV_ABS ABS_X 00008000"
        val parsed = GetEventParsing.parseLiveAxis(line)
        assertEquals("ABS_X" to 0x8000L, parsed)
    }

    @Test
    fun liveLineWithoutDevicePathIsParsed() {
        val line = "[  4567.892345] EV_ABS ABS_RY ffff8000"
        val parsed = GetEventParsing.parseLiveAxis(line)
        assertEquals("ABS_RY" to 0xffff8000L, parsed)
    }

    @Test
    fun liveLineRawHexCodesAreMappedToAxisNames() {
        // Unlabeled output: 0003 = EV_ABS type code, 0000 = ABS_X axis code.
        val line = "[  1234.500000] /dev/input/event2: 0003 0000 00008000"
        val parsed = GetEventParsing.parseLiveAxis(line)
        assertEquals("ABS_X" to 0x8000L, parsed)
    }

    @Test
    fun liveLineLeftStickAxesMapCorrectly() {
        assertEquals(
            "ABS_Y" to 0L,
            GetEventParsing.parseLiveAxis("[  4567.892346] /dev/input/event5: EV_ABS ABS_Y 00000000")
        )
        assertEquals(
            "ABS_Z" to 255L,
            GetEventParsing.parseLiveAxis("[  4567.892347] /dev/input/event5: EV_ABS ABS_Z 000000ff")
        )
        assertEquals(
            "ABS_RX" to 255L,
            GetEventParsing.parseLiveAxis("[  4567.892348] /dev/input/event5: EV_ABS ABS_RX 000000ff")
        )
        assertEquals(
            "ABS_RZ" to 1L,
            GetEventParsing.parseLiveAxis("[  4567.892349] /dev/input/event5: EV_ABS ABS_RZ 00000001")
        )
    }

    @Test
    fun nonAxisLiveLinesReturnNull() {
        assertNull(GetEventParsing.parseLiveAxis("[  1234.5] /dev/input/event5: EV_KEY BTN_SOUTH DOWN"))
        assertNull(GetEventParsing.parseLiveAxis("[  1234.5] /dev/input/event5: EV_SYN SYN_REPORT 00000000"))
        assertNull(GetEventParsing.parseLiveAxis("[  1234.5] /dev/input/event5: EV_ABS ABS_HAT0X 00000001"))
        assertNull(GetEventParsing.parseLiveAxis("add device: /dev/input/event5"))
        assertNull(GetEventParsing.parseLiveAxis(""))
    }

    // ------------------------------------------------------------------
    // Probe `getevent -pl` lines
    // ------------------------------------------------------------------

    @Test
    fun probeLineWithLabelsIsParsed() {
        val line = "    ABS (0003): ABS_X : value 0, min -32768, max 32767, fuzz 0, flat 4096, resolution 0"
        assertEquals(Triple("ABS_X", -32768L, 32767L), GetEventParsing.parseProbeAxisInfo(line))
    }

    @Test
    fun probeLineWithHexAxisCodesIsParsed() {
        val line = "    ABS (0003): 0000  : value 0, min -32768, max 32767, fuzz 0, flat 4096, resolution 0"
        assertEquals(Triple("ABS_X", -32768L, 32767L), GetEventParsing.parseProbeAxisInfo(line))
    }

    @Test
    fun probeContinuationLineIsParsed() {
        // Indented follow-up axis lines carry no "ABS (0003):" prefix.
        val line = "                0001  : value 0, min -32768, max 32767, fuzz 0, flat 4096, resolution 0"
        assertEquals(Triple("ABS_Y", -32768L, 32767L), GetEventParsing.parseProbeAxisInfo(line))
    }

    @Test
    fun probeLineWithoutColonBeforeValueIsParsed() {
        val line = "    ABS_X value 0, min -32768, max 32767, fuzz 0, flat 4096, resolution 0"
        assertEquals(Triple("ABS_X", -32768L, 32767L), GetEventParsing.parseProbeAxisInfo(line))
    }

    @Test
    fun probeTriggerAxisRangeIsParsed() {
        val line = "    ABS (0002): ABS_Z : value 0, min -1, max 1, fuzz 0, flat 0, resolution 0"
        assertEquals(Triple("ABS_Z", -1L, 1L), GetEventParsing.parseProbeAxisInfo(line))
    }

    @Test
    fun nonAxisProbeLinesReturnNull() {
        assertNull(GetEventParsing.parseProbeAxisInfo("add device: /dev/input/event5"))
        assertNull(GetEventParsing.parseProbeAxisInfo("  name: \"Xbox Wireless Controller\""))
        assertNull(GetEventParsing.parseProbeAxisInfo("    KEY (0001): 00a4 00b0 00b2"))
        assertNull(
            GetEventParsing.parseProbeAxisInfo("    ABS_MT_POSITION_X : value 0, min 0, max 4095, fuzz 0, flat 0, resolution 0")
        )
        assertNull(GetEventParsing.parseProbeAxisInfo(""))
    }
}
