# Changelog

## 1.0.1 (2026-12-30) — Left joystick in-game fix
- **Fixed the in-game analog stick pipeline.** `getevent -l` lines are prefixed with a
  `[ timestamp]` (and usually `/dev/input/eventN:`) column, but the axis monitor read
  the axis name from a fixed token offset — it was actually reading the *timestamp*, so
  ABS_X/ABS_Y values never updated and the joystick was dead while a game held focus
  (the in-app preview kept working because it uses framework MotionEvents). Parsing now
  locates the EV_ABS marker (labeled or raw-hex formats) via the new pure-JVM
  `GetEventParsing` object, covered by `GetEventParsingTest` regression tests.
- `getevent -pl` probe parsing now accepts both axis-label form (`ABS_X : value ...`)
  and raw-hex axis-code form (`0000 : value ...`) used by different Android versions.
- The in-game stick polling loop now runs whenever the Shizuku helper is bound —
  regardless of the preferred injection backend — instead of only when the Shizuku
  backend was selected. It pauses while TouchBridge itself or a non-game app is in the
  foreground, and its movement threshold was tightened (0.012 → 0.006) for crisper response.
- The Accessibility gesture backend now drives the virtual joystick with *continued
  strokes* (`StrokeDescription(..., willContinue = true)` + `continueStroke()`):
  the finger presses at the stick center and drags without lifting, with short
  keep-alive segments while held and a proper lift on release. Previously PointerDown
  was a 60 ms tap, PointerMove was skipped whenever a gesture was in flight, and
  PointerUp did nothing — games ignore that stream of disconnected taps, which made
  the stick unusable on this backend.
- The initial joystick DOWN now gets a full frame (~16 ms) before the first MOVE, so
  floating virtual sticks anchor before the drag starts.
- Version bump: versionCode 2, versionName 1.0.1.

## 1.0.0 (2026-12-30)
- Initial complete TouchBridge Android Studio project (Kotlin, Jetpack Compose, Room, DataStore, Shizuku AIDL).
- Implemented ControllerEngine, AnalogStickEngine, GestureEngine, MappingEngine, and BackendManager.
- Implemented Shizuku privileged multi-touch backend, Accessibility gesture fallback, and ADB shell fallback.
- Added EA SPORTS FC Mobile Classic Controls starter profile with separate Attack and Defence modes.
- Added Mapping Studio, Game Manager, Profiles CRUD/JSON backup, Floating Overlay Service, and Settings/Diagnostics.
- Added JUnit unit tests, Room instrumentation test, GitHub Actions workflows, and complete documentation.
