# TouchBridge Architecture

TouchBridge uses MVVM / clean separation of concerns on native Android (Kotlin + Jetpack Compose).

## Layers
1. **Model (`model/Models.kt`)**: Immutable Kotlin data classes and enums (`GameProfile`, `ButtonMapping`, `AnalogStickConfig`, `GestureConfig`, `ControllerCalibration`, `PlayMode`, `BackendType`, `DiagnosticsSnapshot`). Coordinates are normalized `[0.0..1.0]`.
2. **Persistence (`data/`)**:
   - **Room** (`TouchBridgeDatabase`, `ProfileDao`, `ControllerCalibrationDao`, `SavedGameDao`) stores profiles, calibrations, and game history offline.
   - **DataStore** (`PreferencesManager`) persists selected game, active profile, play mode, preferred backend, and overlay settings.
   - **JSON Backup** (`ProfileSerializer`) handles export/import using `kotlinx.serialization`.
3. **Input & Mapping Engines (`engine/`)**:
   - `ControllerEngine`: Registers an `InputManager.InputDeviceListener`, parses `KeyEvent`/`MotionEvent`, and computes live events/sec.
   - `AnalogStickEngine`: Applies dead zone, sensitivity, axis inversion, circular/square clamping, diagonal normalization, and response curves.
   - `GestureEngine`: Expands presets (finesse shot, chip shot, driven pass, lob through, skill move, etc.) into normalized multi-point strokes.
   - `MappingEngine`: Allocates pointer IDs (`0` for left stick, `1..8` for simultaneous buttons/gestures) and emits `TouchCommand` sealed actions.
4. **Injection Backends (`injection/`)**:
   - `InputBackend`: Common contract returning `InjectionResult` with real status & errors.
   - `ShizukuInputBackend`: Primary no-root backend binding `PrivilegedInputService` (AIDL) inside Shizuku's shell-UID process for continuous multi-touch `MotionEvent` injection.
   - `AccessibilityInputBackend`: Fallback using `AccessibilityService.dispatchGesture()`. Cannot maintain arbitrary independent simultaneous pointers indefinitely.
   - `ShellInputBackend`: Single-touch `input tap`/`input swipe` fallback.
5. **Android Services (`service/`)**:
   - `TouchBridgeAccessibilityService`: Tracks foreground package and routes `KeyEvent` streams while another app is active.
   - `MappingForegroundService`: Maintains the mapping session notification and lifecycle.
   - `FloatingOverlayService`: Draggable `WindowManager` quick-control overlay.
6. **UI (`ui/`)**: 6-tab Jetpack Compose interface (`Home`, `Games`, `Pad`, `Studio`, `Profiles`, `Settings`) backed by `MainViewModel`.
