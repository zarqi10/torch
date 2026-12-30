package com.touchbridge.app.engine

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.touchbridge.app.model.ControllerDeviceInfo
import com.touchbridge.app.model.LiveControllerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

/**
 * Monitors connected Bluetooth/USB gamepads via Android InputManager and exposes
 * live button, D-pad, trigger, and dual-analog telemetry.
 */
class ControllerEngine(context: Context) : InputManager.InputDeviceListener {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(LiveControllerState())
    val state: StateFlow<LiveControllerState> = _state.asStateFlow()

    private val eventCounter = AtomicInteger(0)

    @Volatile private var rawLeftX = 0f
    @Volatile private var rawLeftY = 0f
    @Volatile private var rawRightX = 0f
    @Volatile private var rawRightY = 0f
    @Volatile private var zeroLeftX = 0f
    @Volatile private var zeroLeftY = 0f
    @Volatile private var zeroRightX = 0f
    @Volatile private var zeroRightY = 0f
    private var lastRateCheckMs = System.currentTimeMillis()

    var onKeyEventCallback: ((keyCode: Int, isDown: Boolean, pressedKeys: Set<Int>) -> Unit)? = null
    var onMotionEventCallback: ((leftX: Float, leftY: Float, rightX: Float, rightY: Float) -> Unit)? = null

    fun start() {
        inputManager.registerInputDeviceListener(this, mainHandler)
        refreshDevices()
    }

    fun stop() {
        inputManager.unregisterInputDeviceListener(this)
    }

    fun refreshDevices() {
        val devices = inputManager.inputDeviceIds
            .toList()
            .mapNotNull { inputManager.getInputDevice(it) }
            .filter { isControllerDevice(it) }
            .map { toDeviceInfo(it) }

        _state.update { current ->
            val active = devices.firstOrNull { it.deviceId == current.activeDevice?.deviceId }
                ?: devices.firstOrNull()
            current.copy(
                connectedDevices = devices,
                activeDevice = active
            )
        }
    }

    fun recenterSticks() {
        zeroLeftX = rawLeftX
        zeroLeftY = rawLeftY
        zeroRightX = rawRightX
        zeroRightY = rawRightY
        _state.update { it.copy(leftX = 0f, leftY = 0f, rightX = 0f, rightY = 0f) }
    }

    fun applyZeroOffsets(rlx: Float, rly: Float, rrx: Float, rry: Float): FloatArray {
        rawLeftX = rlx
        rawLeftY = rly
        rawRightX = rrx
        rawRightY = rry
        return floatArrayOf(
            (rlx - zeroLeftX).coerceIn(-1f, 1f),
            (rly - zeroLeftY).coerceIn(-1f, 1f),
            (rrx - zeroRightX).coerceIn(-1f, 1f),
            (rry - zeroRightY).coerceIn(-1f, 1f)
        )
    }

    fun clearStickOffsets() {
        zeroLeftX = 0f
        zeroLeftY = 0f
        zeroRightX = 0f
        zeroRightY = 0f
    }

    fun selectActiveDevice(deviceId: Int) {
        _state.update { current ->
            val match = current.connectedDevices.firstOrNull { it.deviceId == deviceId }
            current.copy(activeDevice = match ?: current.activeDevice)
        }
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        if (device != null && !isControllerDevice(device)) return false

        recordEventRate()
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false

        // Ignore repeat storms for state toggling while keeping pressed set accurate
        if (isDown && event.repeatCount > 0) return false

        val updatedKeys = _state.value.pressedKeys.toMutableSet().apply {
            if (isDown) add(event.keyCode) else remove(event.keyCode)
        }

        _state.update { current ->
            current.copy(
                activeDevice = device?.let { toDeviceInfo(it) } ?: current.activeDevice,
                pressedKeys = updatedKeys,
                lastKeyCode = event.keyCode
            )
        }

        onKeyEventCallback?.invoke(event.keyCode, isDown, updatedKeys)
        return true
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        val device = event.device
        if (device != null && !isControllerDevice(device)) return false
        if (event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK &&
            event.action != MotionEvent.ACTION_MOVE
        ) {
            return false
        }

        recordEventRate()

        val rlx = event.getAxisValue(MotionEvent.AXIS_X)
        val rly = event.getAxisValue(MotionEvent.AXIS_Y)
        val rrx = event.getAxisValue(MotionEvent.AXIS_Z)
            .takeIf { kotlin.math.abs(it) > 0.01f }
            ?: event.getAxisValue(MotionEvent.AXIS_RX)
        val rry = event.getAxisValue(MotionEvent.AXIS_RZ)
            .takeIf { kotlin.math.abs(it) > 0.01f }
            ?: event.getAxisValue(MotionEvent.AXIS_RY)

        rawLeftX = rlx
        rawLeftY = rly
        rawRightX = rrx
        rawRightY = rry

        val lx = (rlx - zeroLeftX).coerceIn(-1f, 1f)
        val ly = (rly - zeroLeftY).coerceIn(-1f, 1f)
        val rx = (rrx - zeroRightX).coerceIn(-1f, 1f)
        val ry = (rry - zeroRightY).coerceIn(-1f, 1f)
        val lt = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val rt = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)

        val summary = "L(%.2f, %.2f) R(%.2f, %.2f) T(%.2f/%.2f) Hat(%.0f, %.0f)"
            .format(lx, ly, rx, ry, lt, rt, hatX, hatY)

        _state.update { current ->
            current.copy(
                activeDevice = device?.let { toDeviceInfo(it) } ?: current.activeDevice,
                leftX = lx,
                leftY = ly,
                rightX = rx,
                rightY = ry,
                leftTrigger = lt,
                rightTrigger = rt,
                hatX = hatX,
                hatY = hatY,
                lastAxisSummary = summary
            )
        }

        onMotionEventCallback?.invoke(lx, ly, rx, ry)
        return true
    }

    private fun recordEventRate() {
        val count = eventCounter.incrementAndGet()
        val now = System.currentTimeMillis()
        val elapsed = now - lastRateCheckMs
        if (elapsed >= 1000L) {
            val eps = ((count * 1000L) / elapsed).toInt()
            eventCounter.set(0)
            lastRateCheckMs = now
            _state.update { it.copy(eventsPerSecond = eps) }
        }
    }

    override fun onInputDeviceAdded(deviceId: Int) = refreshDevices()

    override fun onInputDeviceRemoved(deviceId: Int) = refreshDevices()

    override fun onInputDeviceChanged(deviceId: Int) = refreshDevices()

    private fun isControllerDevice(device: InputDevice): Boolean {
        val src = device.sources
        val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        return (isGamepad || isJoystick) && !device.isVirtual
    }

    private fun toDeviceInfo(device: InputDevice): ControllerDeviceInfo {
        val src = device.sources
        val axes = device.motionRanges.map { it.axis }.distinct().sorted()
        return ControllerDeviceInfo(
            deviceId = device.id,
            descriptor = device.descriptor,
            name = device.name,
            vendorId = device.vendorId,
            productId = device.productId,
            isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD,
            isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK,
            supportedAxes = axes,
            isConnected = true
        )
    }

    companion object {
        fun keyCodeLabel(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> "A"
            KeyEvent.KEYCODE_BUTTON_B -> "B"
            KeyEvent.KEYCODE_BUTTON_X -> "X"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y"
            KeyEvent.KEYCODE_BUTTON_L1 -> "L1 / LB"
            KeyEvent.KEYCODE_BUTTON_R1 -> "R1 / RB"
            KeyEvent.KEYCODE_BUTTON_L2 -> "L2 / LT"
            KeyEvent.KEYCODE_BUTTON_R2 -> "R2 / RT"
            KeyEvent.KEYCODE_BUTTON_START -> "Start"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
            KeyEvent.KEYCODE_BUTTON_MODE -> "Home"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
            KeyEvent.KEYCODE_DPAD_UP -> "D-Pad Up"
            KeyEvent.KEYCODE_DPAD_DOWN -> "D-Pad Down"
            KeyEvent.KEYCODE_DPAD_LEFT -> "D-Pad Left"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "D-Pad Right"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        }
    }
}
