#!/usr/bin/env sh
# Optional helper script for activating Shizuku via PC ADB (USB or Wireless Debugging).
# Requires `adb` installed on your computer and USB/Wireless Debugging enabled on Redmi Note 14 4G.

set -e

echo "Checking connected Android devices..."
adb devices

echo "Starting Shizuku server (if Shizuku app is installed)..."
adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh || {
  echo "Could not start Shizuku automatically."
  echo "Ensure Shizuku is installed and launched once, or start it from Shizuku -> Start via Wireless debugging."
  exit 1
}

echo "Shizuku startup command completed. Open TouchBridge -> Settings -> Connect / Bind Shizuku Helper."
