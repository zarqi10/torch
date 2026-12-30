# Controller Identification & Calibration

Generic Bluetooth gamepads vary widely in keycodes and analog axis reporting. TouchBridge does not assume Xbox, PlayStation, or Nintendo codes.

## How to Calibrate
1. Pair your gamepad via Android Bluetooth settings.
2. Open **TouchBridge → Pad** tab and tap **Scan**.
3. Verify your device name, Vendor ID, and Product ID appear.
4. Move both analog sticks fully in circles and watch the live dual-analog visualizer.
5. Check **Triggers & D-Pad** progress bars and Hat X/Y readouts.
6. Press A, B, X, Y, L1, R1, Start, and Select individually and simultaneously to verify the actual reported Android `KeyCode` values.
7. Adjust **Dead Zone** (typically 10–18% for generic sticks with slight drift) and **Sensitivity**, then tap **Save Calibration**.

Saved calibrations are stored locally in the Room database keyed by vendor/product/descriptor.
