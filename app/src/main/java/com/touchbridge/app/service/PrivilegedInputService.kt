package com.touchbridge.app.service

import android.annotation.SuppressLint
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import com.touchbridge.app.IPrivilegedInput
import com.touchbridge.app.engine.GetEventParsing
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Executed inside Shizuku's privileged shell-UID process (no root required).
 * 1) Injects MotionEvents through Android's InputManager API for continuous multi-touch.
 * 2) Runs an auto-reconnecting `getevent -l` background reader on the gamepad's
 *    /dev/input/event* node so analog stick axes stay live while games are foregrounded.
 */
class PrivilegedInputService : IPrivilegedInput.Stub() {

    private data class AxisRange(val min: Long, val max: Long) {
        fun normalize(raw: Long): Float {
            val signed = if (min < 0 && raw > Int.MAX_VALUE) raw.toInt().toDouble() else raw.toDouble()
            val center = (min + max) / 2.0
            val half = ((max - min) / 2.0).coerceAtLeast(1.0)
            return ((signed - center) / half).toFloat().coerceIn(-1f, 1f)
        }
    }

    private val inputManagerInstance: Any? by lazy {
        runCatching {
            val clazz = Class.forName("android.hardware.input.InputManagerGlobal")
            clazz.getMethod("getInstance").invoke(null)
        }.getOrElse {
            runCatching {
                InputManager::class.java.getMethod("getInstance").invoke(null)
            }.getOrNull()
        }
    }

    private val injectMethod: Method? by lazy {
        inputManagerInstance?.javaClass?.getMethod(
            "injectInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType
        )
    }

    private val axisMonitorRunning = AtomicBoolean(false)
    @Volatile private var axisProcess: Process? = null
    @Volatile private var axisThread: Thread? = null

    @Volatile private var axisLx = 0f
    @Volatile private var axisLy = 0f
    @Volatile private var axisRx = 0f
    @Volatile private var axisRy = 0f


    override fun ping(): Boolean = inputManagerInstance != null && injectMethod != null

    override fun injectMotionDown(
        pointerId: Int,
        x: Float,
        y: Float,
        downTime: Long,
        eventTime: Long
    ): Boolean = injectMultiTouch(
        action = MotionEvent.ACTION_DOWN,
        actionIndex = 0,
        pointerIds = intArrayOf(pointerId),
        xs = floatArrayOf(x),
        ys = floatArrayOf(y),
        downTime = downTime,
        eventTime = eventTime
    )

    override fun injectMotionMove(
        pointerId: Int,
        x: Float,
        y: Float,
        downTime: Long,
        eventTime: Long
    ): Boolean = injectMultiTouch(
        action = MotionEvent.ACTION_MOVE,
        actionIndex = 0,
        pointerIds = intArrayOf(pointerId),
        xs = floatArrayOf(x),
        ys = floatArrayOf(y),
        downTime = downTime,
        eventTime = eventTime
    )

    override fun injectMotionUp(
        pointerId: Int,
        x: Float,
        y: Float,
        downTime: Long,
        eventTime: Long
    ): Boolean = injectMultiTouch(
        action = MotionEvent.ACTION_UP,
        actionIndex = 0,
        pointerIds = intArrayOf(pointerId),
        xs = floatArrayOf(x),
        ys = floatArrayOf(y),
        downTime = downTime,
        eventTime = eventTime
    )

    @SuppressLint("Recycle")
    override fun injectMultiTouch(
        action: Int,
        actionIndex: Int,
        pointerIds: IntArray,
        xs: FloatArray,
        ys: FloatArray,
        downTime: Long,
        eventTime: Long
    ): Boolean {
        val manager = inputManagerInstance ?: return false
        val method = injectMethod ?: return false
        if (pointerIds.isEmpty() || pointerIds.size != xs.size || xs.size != ys.size) return false

        val count = pointerIds.size
        val properties = Array(count) { i ->
            MotionEvent.PointerProperties().apply {
                id = pointerIds[i]
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(count) { i ->
            MotionEvent.PointerCoords().apply {
                x = xs[i]
                y = ys[i]
                pressure = 1.0f
                size = 1.0f
            }
        }

        val maskedAction = if (count > 1 && (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP)) {
            action or (actionIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        } else {
            action
        }

        val event = MotionEvent.obtain(
            downTime,
            eventTime,
            maskedAction,
            count,
            properties,
            coords,
            0,
            0,
            1.0f,
            1.0f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0
        )

        return try {
            (method.invoke(manager, event, 0) as? Boolean) ?: false
        } catch (_: Throwable) {
            false
        } finally {
            event.recycle()
        }
    }

    override fun executeShellCommand(command: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            process.waitFor() == 0
        } catch (_: Throwable) {
            false
        }
    }

    override fun startAxisMonitor(): Boolean {
        if (axisMonitorRunning.get()) return true

        axisMonitorRunning.set(true)
        val worker = Thread({
            while (axisMonitorRunning.get()) {
                val discovered = discoverGamepadEventDevice()
                if (discovered == null) {
                    axisLx = 0f
                    axisLy = 0f
                    axisRx = 0f
                    axisRy = 0f
                    try {
                        Thread.sleep(1200L)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }
                val (eventPath, ranges) = discovered
                try {
                    val proc = Runtime.getRuntime().exec(arrayOf("getevent", "-l", eventPath))
                    axisProcess = proc
                    BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                        while (axisMonitorRunning.get()) {
                            val line = reader.readLine() ?: break
                            // getevent prefixes every line with "[ timestamp]" (and usually
                            // "/dev/input/eventN:"), so the axis/value must be located AFTER
                            // the EV_ABS marker rather than at fixed token offsets.
                            val parsed = GetEventParsing.parseLiveAxis(line) ?: continue
                            val (axisName, raw) = parsed
                            val range = ranges[axisName] ?: continue
                            val normalized = range.normalize(raw)
                            when (axisName) {
                                "ABS_X" -> axisLx = normalized
                                "ABS_Y" -> axisLy = normalized
                                "ABS_Z", "ABS_RX" -> axisRx = normalized
                                "ABS_RZ", "ABS_RY" -> axisRy = normalized
                            }
                        }
                    }
                } catch (_: Throwable) {
                    // Bluetooth controller briefly disconnected; loop will auto-reconnect
                } finally {
                    runCatching { axisProcess?.destroy() }
                    axisProcess = null
                }

                if (axisMonitorRunning.get()) {
                    try {
                        Thread.sleep(1200L)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            }
            axisMonitorRunning.set(false)
        }, "tb-axis-monitor").apply { isDaemon = true }

        axisThread = worker
        worker.start()
        return true
    }

    override fun stopAxisMonitor() {
        axisMonitorRunning.set(false)
        runCatching { axisProcess?.destroy() }
        axisProcess = null
        axisThread?.interrupt()
        axisThread = null
        axisLx = 0f
        axisLy = 0f
        axisRx = 0f
        axisRy = 0f
    }

    override fun latestAxes(): FloatArray = floatArrayOf(axisLx, axisLy, axisRx, axisRy)

    /**
     * Scans `getevent -pl` for a non-touchscreen input node exposing ABS_X and ABS_Y
     * along with each axis's hardware min/max range.
     */
    private fun discoverGamepadEventDevice(): Pair<String, Map<String, AxisRange>>? {
        data class Candidate(
            val path: String,
            var name: String = "",
            var hasMt: Boolean = false,
            val ranges: MutableMap<String, AxisRange> = mutableMapOf()
        )

        val candidates = mutableListOf<Candidate>()
        var current: Candidate? = null

        val output = runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("getevent", "-pl"))
            val text = proc.inputStream.bufferedReader().readText()
            proc.waitFor()
            text
        }.getOrNull() ?: return null

        output.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("add device") && line.contains("/dev/input/event")) {
                val path = line.substringAfter(": ").trim()
                current = Candidate(path)
                candidates.add(current!!)
            } else {
                val c = current ?: return@forEach
                if (line.startsWith("name:")) {
                    c.name = line.substringAfter("name:").trim().trim('"').lowercase()
                }
                if (line.contains("ABS_MT_POSITION_X") || line.contains("ABS_MT_SLOT")) {
                    c.hasMt = true
                }
                // Tolerate both label form ("ABS_X : value 0, min ...") and raw hex-code
                // form ("0000  : value 0, min ...") used by different Android versions.
                if (line.contains("min") && line.contains("max")) {
                    val info = GetEventParsing.parseProbeAxisInfo(line)
                    if (info != null) {
                        val (axisName, min, max) = info
                        c.ranges[axisName] = AxisRange(min, max)
                    }
                }
            }
        }

        val valid = candidates.filter {
            !it.hasMt && it.ranges.containsKey("ABS_X") && it.ranges.containsKey("ABS_Y")
        }
        val preferred = valid.firstOrNull {
            it.name.contains("gamepad") ||
                it.name.contains("controller") ||
                it.name.contains("joystick") ||
                it.name.contains("wireless") ||
                it.name.contains("xbox") ||
                it.name.contains("dual") ||
                it.name.contains("bt")
        } ?: valid.firstOrNull() ?: return null

        return preferred.path to preferred.ranges
    }
}
