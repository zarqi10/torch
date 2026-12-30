# Build Instructions

## Automated GitHub Actions Build (Recommended)
See `GITHUB_UPLOAD_GUIDE.md` in the repository root. Pushing to `main` runs `.github/workflows/android-build.yml`, executes unit tests, builds `app/build/outputs/apk/debug/app-debug.apk`, and uploads it as the artifact **`TouchBridge-Android-APK`**.

## Local Build (Android Studio / CLI)
Requirements: JDK 17, Android SDK 35 (`platforms;android-35`, `build-tools;35.0.0`), Gradle 8.9 (or generate wrapper JAR via `gradle wrapper --gradle-version 8.9`).

Commands:
- Linux/macOS:
  ```bash
  ./gradlew --no-daemon testDebugUnitTest
  ./gradlew --no-daemon assembleDebug
  ```
- Windows:
  ```cmd
  gradlew.bat testDebugUnitTest
  gradlew.bat assembleDebug
  ```

## Release Signing (Optional)
Never commit keystores or passwords. Configure these GitHub repository secrets to enable `.github/workflows/android-release.yml`:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`
