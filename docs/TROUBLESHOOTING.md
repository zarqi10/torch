# Troubleshooting (HyperOS 4 / Redmi Note 14 4G)

## Injection fails with SecurityException on HyperOS
Xiaomi/HyperOS devices often block shell-UID `injectInputEvent` unless **USB debugging (Security settings)** is enabled inside Developer Options alongside Wireless Debugging / USB Debugging.

## Floating overlay disappears or service is killed
HyperOS aggressively kills background apps. Open **Settings → Apps → Manage apps → TouchBridge → Battery saver** and select **No restrictions**. Also enable **Autostart** if desired.

## Controller buttons don't register while FC Mobile is open
1. Confirm **TouchBridge Input Service** is enabled in Android Accessibility Settings.
2. Confirm TouchBridge is **not paused** (check the floating bubble or notification).
3. Verify the active **Game** selected in TouchBridge matches the installed FC Mobile package name.

## Left joystick works in the app but not in the game
While a game is foregrounded the app itself no longer receives joystick MotionEvents,
so in-game stick movement depends on two things:
1. **The Shizuku helper must be bound** (Settings → request Shizuku activation; see
   `docs/ADB_ACTIVATION.md`). Its shell-UID `getevent -l` monitor is the only in-game
   stick input source, and it works with *any* selected injection backend.
   In v1.0.0 the axis values were never parsed out of the `getevent` output (fixed in
   v1.0.1), which produced exactly this symptom: analog telemetry in the app, dead
   stick in game.
2. If you cannot use Shizuku, the **Accessibility gesture backend** can still drag the
   virtual joystick via continued strokes (v1.0.1+), but quality is best-effort: only one
   gesture runs at a time on that API, so button taps while steering briefly re-anchor
   the stick. The Shizuku backend is the recommended setup for full simultaneous
   multi-touch.

Also confirm the left-stick center/radius in Mapping Studio roughly matches the game's
on-screen joystick ring, and that the stick dead zone isn't set too high in calibration.

## Joystick feels stuck after disconnecting the gamepad
Open the floating bubble and tap **Pause Mapping** (then **Resume**), which triggers `MappingEngine.releaseAll()` and clears all active touch pointers.

## GitHub Actions build fails
Open the failed run under **Actions** and download the **`TouchBridge-Build-Logs`** artifact containing `gradle-test.log` and `gradle-build.log`.
