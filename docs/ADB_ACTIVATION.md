# No-Root ADB & Shizuku Activation (Redmi Note 14 4G / HyperOS 4)

TouchBridge never requires root. For full continuous joystick movement and simultaneous multi-touch, activate the **Shizuku** backend via Android's built-in **Wireless Debugging**.

## Option 1: On-Device via Wireless Debugging (No PC)
1. Install **Shizuku** from Google Play or GitHub.
2. On your Redmi Note 14 4G: **Settings → About phone → tap OS version** until Developer Options unlocks.
3. Open **Settings → Additional settings → Developer options**.
4. Enable **USB debugging**, **Wireless debugging**, and on HyperOS enable **USB debugging (Security settings)** if present (required for input injection under shell UID on many Xiaomi/HyperOS builds).
5. Open **Shizuku → Pairing**, pair using the Wireless Debugging pairing code.
6. Tap **Start** inside Shizuku.
7. Open **TouchBridge → Settings → Connect / Bind Shizuku Helper**, and approve the permission prompt.

## Option 2: From a PC via USB ADB
1. Connect your phone via USB with USB Debugging enabled.
2. Run `helper/activate_adb.sh` (macOS/Linux/Git Bash) or:
   ```cmd
   adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
   ```
3. Open TouchBridge and bind the Shizuku helper.

## Fallback Without Shizuku
If Shizuku is not started, TouchBridge can fall back to the **Accessibility Gesture Service** (enable *TouchBridge Input Service* in Accessibility settings). Note that Android's Accessibility API cannot hold arbitrary simultaneous pointers indefinitely (e.g., holding the joystick while tapping Shoot independently).
