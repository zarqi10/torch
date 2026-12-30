package com.touchbridge.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlayMode {
    ATTACK,
    DEFENCE
}

@Serializable
enum class OrientationMode {
    LANDSCAPE,
    PORTRAIT
}

@Serializable
enum class ActionType {
    TAP,
    HOLD,
    DOUBLE_TAP,
    SWIPE,
    JOYSTICK,
    MACRO,
    MODE_SWITCH
}

@Serializable
enum class StickBoundaryMode {
    CIRCULAR,
    SQUARE
}

@Serializable
enum class ResponseCurve {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    PRECISION
}

@Serializable
enum class GesturePresetType {
    NORMAL_SHOT,
    CHARGED_SHOT,
    FINESSE_SHOT,
    CHIP_SHOT,
    FAKE_SHOT,
    GROUND_PASS,
    DRIVEN_PASS,
    THROUGH_BALL,
    LOB_THROUGH_BALL,
    SPRINT,
    SKILL_MOVE,
    PLAYER_SWITCH,
    DEFENSIVE_PRESSURE,
    SLIDE_TACKLE,
    CUSTOM
}

@Serializable
enum class BackendType {
    SHIZUKU_PRIVILEGED,
    ACCESSIBILITY_GESTURE,
    SHELL_COMMAND,
    NONE
}

@Serializable
enum class CancellationBehaviour {
    RELEASE_IMMEDIATELY,
    FINISH_STROKE,
    CANCEL_WITH_SWIPE_BACK
}

@Serializable
data class NormalizedPoint(
    val x: Float,
    val y: Float
) {
    fun clamped(): NormalizedPoint = NormalizedPoint(
        x = x.coerceIn(0f, 1f),
        y = y.coerceIn(0f, 1f)
    )
}

@Serializable
data class AnalogStickConfig(
    val deadZone: Float = 0.14f,
    val sensitivity: Float = 1.0f,
    val maxRadius: Float = 0.12f,
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val boundaryMode: StickBoundaryMode = StickBoundaryMode.CIRCULAR,
    val responseCurve: ResponseCurve = ResponseCurve.LINEAR,
    val normalizeDiagonals: Boolean = true,
    val center: NormalizedPoint = NormalizedPoint(0.16f, 0.72f)
)

@Serializable
data class GestureConfig(
    val id: String,
    val name: String,
    val presetType: GesturePresetType = GesturePresetType.CUSTOM,
    val start: NormalizedPoint,
    val end: NormalizedPoint,
    val durationMs: Long = 160L,
    val swipeDistance: Float = 0.08f,
    val directionDegrees: Float = 0f,
    val activationKeyCode: Int,
    val modifierKeyCode: Int? = null,
    val cancellation: CancellationBehaviour = CancellationBehaviour.RELEASE_IMMEDIATELY
)

@Serializable
data class ButtonMapping(
    val id: String,
    val label: String,
    val mode: PlayMode,
    val keyCode: Int,
    val modifierKeyCode: Int? = null,
    val actionType: ActionType,
    val position: NormalizedPoint,
    val endPosition: NormalizedPoint? = null,
    val radius: Float = 0.045f,
    val durationMs: Long = 120L,
    val repeatIntervalMs: Long = 0L,
    val gesturePreset: GesturePresetType? = null
)

@Serializable
data class ControllerCalibration(
    val deviceKey: String,
    val deviceName: String,
    val leftStickDeadZone: Float = 0.14f,
    val rightStickDeadZone: Float = 0.14f,
    val leftStickSensitivity: Float = 1.0f,
    val rightStickSensitivity: Float = 1.0f,
    val buttonOverrides: Map<String, Int> = emptyMap(),
    val axisXCode: Int = android.view.MotionEvent.AXIS_X,
    val axisYCode: Int = android.view.MotionEvent.AXIS_Y,
    val axisZCode: Int = android.view.MotionEvent.AXIS_Z,
    val axisRzCode: Int = android.view.MotionEvent.AXIS_RZ
)

@Serializable
data class GameProfile(
    val id: String,
    val name: String,
    val packageName: String,
    val gameName: String,
    val orientation: OrientationMode = OrientationMode.LANDSCAPE,
    val description: String = "",
    val leftStick: AnalogStickConfig = AnalogStickConfig(),
    val rightStick: AnalogStickConfig = AnalogStickConfig(
        center = NormalizedPoint(0.82f, 0.72f),
        maxRadius = 0.08f
    ),
    val mappings: List<ButtonMapping> = emptyList(),
    val gestures: List<GestureConfig> = emptyList(),
    val isDefault: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

data class ControllerDeviceInfo(
    val deviceId: Int,
    val descriptor: String,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isGamepad: Boolean,
    val isJoystick: Boolean,
    val supportedAxes: List<Int>,
    val isConnected: Boolean = true
)

data class LiveControllerState(
    val activeDevice: ControllerDeviceInfo? = null,
    val connectedDevices: List<ControllerDeviceInfo> = emptyList(),
    val pressedKeys: Set<Int> = emptySet(),
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    val hatX: Float = 0f,
    val hatY: Float = 0f,
    val lastKeyCode: Int? = null,
    val lastAxisSummary: String = "No analog input yet",
    val eventsPerSecond: Int = 0
)

data class GameAppInfo(
    val packageName: String,
    val label: String,
    val isLikelyFcMobile: Boolean = false,
    val versionName: String = ""
)

data class DiagnosticsSnapshot(
    val controllerConnected: Boolean = false,
    val controllerName: String = "None",
    val activeBackend: BackendType = BackendType.NONE,
    val backendReady: Boolean = false,
    val shizukuAvailable: Boolean = false,
    val shizukuPermissionGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val eventsPerSecond: Int = 0,
    val avgProcessingMicros: Long = 0L,
    val successfulInjections: Long = 0L,
    val failedInjections: Long = 0L,
    val lastError: String = "None",
    val foregroundPackage: String = ""
)
