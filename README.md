# TouchBridge

TouchBridge is a no-root, native Android gamepad-to-touchscreen controller mapping application built in Kotlin and Jetpack Compose. It is tailored for generic Bluetooth dual-analog controllers, the Xiaomi Redmi Note 14 4G (HyperOS 4 / Android 12+ API 31), and EA SPORTS FC Mobile (Classic Controls).

## Key Features
- **Automatic Gamepad Detection & Calibration** (`InputManager`, `KeyEvent`, `MotionEvent`): Live dual-analog visualizer, trigger/D-pad gauges, simultaneous button press monitor, adjustable dead zone, and sensitivity curves.
- **No-Root Input Injection Architecture**:
  - **Shizuku Multi-Touch Backend (Recommended)**: Runs a privileged shell-UID `UserService` (`PrivilegedInputService`) via AIDL to inject continuous multi-touch `MotionEvent` streams without root.
  - **Accessibility Gesture Backend**: Fallback using `AccessibilityService.dispatchGesture()` that drags the virtual joystick via continued strokes (`willContinue`/`continueStroke`) — honestly documented limitation: cannot sustain arbitrary *simultaneous* pointers, so button taps while steering briefly re-anchor the stick.
  - **ADB Shell Fallback**: Single-touch `input tap`/`input swipe` fallback for diagnostics.
- **EA SPORTS FC Mobile Classic Starter Profile**: Separate **Attack** and **Defence** modes with normalized `[0.0–1.0]` coordinates, modifier gestures (Finesse Shot, Chip Shot, Driven Pass, Lob Through Ball, Skill Move), and Select-button mode toggling.
- **Mapping Studio**: Drag virtual mapping points and left-stick center on a landscape 20:9 viewport; add, duplicate, and delete controls.
- **Game Manager**: Dynamically discovers launchable installed apps via `PackageManager` and identifies EA SPORTS FC Mobile without hardcoding a single package ID.
- **Floating Overlay**: Draggable `WindowManager` quick bubble with Attack/Defence toggle, pause/resume mapping, transparency control, and app shortcut.
- **Offline Storage**: Room database for profiles, calibrations, and game history, plus DataStore preferences and JSON export/import.

## Repository Structure
- `.github/workflows/android-build.yml` — Automated unit tests, debug APK build, and artifact upload (`TouchBridge-Android-APK`).
- `.github/workflows/android-release.yml` — Optional signed release build using GitHub repository secrets.
- `app/` — Android application module (Kotlin, Jetpack Compose, Room, DataStore, Shizuku AIDL).
- `helper/` — Optional ADB activation script for Shizuku.
- `docs/` — Architecture, ADB activation, calibration, FC Mobile profile, build, and troubleshooting guides.

## Build Status Transparency
This repository was generated in an offline environment without `javac`, Gradle, or the Android SDK installed. Local APK compilation and physical-device testing on the Redmi Note 14 4G could not be performed during generation. Upload this repository to GitHub to run automated compilation via GitHub Actions, then install and verify on your device.

## License
Original TouchBridge source code is released under the MIT License. See `LICENSE`.
Third-party dependencies (AndroidX, Jetpack Compose, Kotlinx, Room, Shizuku API) retain their respective licenses (Apache 2.0 / MIT).
