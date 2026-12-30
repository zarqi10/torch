package com.touchbridge.app.engine

import java.util.regex.Pattern

/**
 * Pure-JVM parsers for Android `getevent` output (no Android framework dependencies,
 * so this logic is directly unit-testable).
 *
 * `getevent` prints lines in several shapes depending on Android version and whether
 * the event type is labeled (`-l`) or raw hex, e.g.:
 *
 *   [  4567.892345] /dev/input/event5: EV_ABS ABS_X 00008000     <- labeled, device printed
 *   [  4567.892345] EV_ABS ABS_Y ffff8000                         <- labeled, device omitted
 *   [  1234.500000] /dev/input/event2: 0003 0000 00008000         <- raw hex (0003 = EV_ABS)
 *
 * The probe dump (`getevent -pl`) similarly prints axis info either as labels or as
 * 4-hex-digit axis codes:
 *
 *     ABS (0003): ABS_X : value 0, min -32768, max 32767, fuzz 0, flat 4096, resolution 0
 *     ABS (0003): 0000  : value 0, min -32768, max 32767, fuzz 0, flat 4096, resolution 0
 *                 0001  : value 0, min -32768, max 32767, ...     <- continuation line
 *
 * All parsing here is token/regex based and tolerant of every known shape: it locates
 * the EV_ABS marker (or raw `0003` type code) and reads the axis + value tokens that
 * FOLLOW it, instead of assuming fixed token offsets which breaks when the timestamp
 * prefix / device name columns are present.
 */
object GetEventParsing {

    /** Maps raw 4-hex-digit ABS axis codes to canonical axis names. */
    val AXIS_CODE_NAMES: Map<String, String> = mapOf(
        "0000" to "ABS_X",
        "0001" to "ABS_Y",
        "0002" to "ABS_Z",
        "0003" to "ABS_RX",
        "0004" to "ABS_RY",
        "0005" to "ABS_RZ"
    )

    private const val AXIS_LABELS = "ABS_X|ABS_Y|ABS_Z|ABS_RX|ABS_RY|ABS_RZ"
    private const val AXIS_CODES = "0000|0001|0002|0003|0004|0005"

    // Live line: <EV_ABS or raw 0003> <axis label or axis code> <hex value>
    private val livePattern =
        Pattern.compile("(EV_ABS|0003)\\s+($AXIS_LABELS|$AXIS_CODES)\\s+([0-9a-fA-F]+)")

    // Probe line: <axis label or code> [":"] value N, min A, max B
    private val probePattern = Pattern.compile(
        "($AXIS_LABELS|$AXIS_CODES)\\s*:?\\s*value\\s*-?\\d+,\\s*min\\s*(-?\\d+),\\s*max\\s*(-?\\d+)"
    )

    /**
     * Parses one live `getevent -l` line into (axisName, rawValue) or null when the
     * line does not carry an ABS axis we track.
     */
    fun parseLiveAxis(line: String): Pair<String, Long>? {
        val m = livePattern.matcher(line)
        if (!m.find()) return null
        val axisToken = m.group(2) ?: return null
        val axisName = AXIS_CODE_NAMES[axisToken] ?: axisToken
        val raw = m.group(3)?.toLongOrNull(16) ?: return null
        return axisName to raw
    }

    /**
     * Parses one `getevent -pl` probe line into (axisName, min, max) or null when the
     * line does not describe one of the tracked analog axes.
     */
    fun parseProbeAxisInfo(line: String): Triple<String, Long, Long>? {
        val m = probePattern.matcher(line)
        if (!m.find()) return null
        val axisToken = m.group(1) ?: return null
        val axisName = AXIS_CODE_NAMES[axisToken] ?: axisToken
        val min = m.group(2)?.toLongOrNull() ?: return null
        val max = m.group(3)?.toLongOrNull() ?: return null
        return Triple(axisName, min, max)
    }
}
