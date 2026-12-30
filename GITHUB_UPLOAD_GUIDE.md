# GitHub Upload & Automated APK Compilation Guide

Follow these steps to compile TouchBridge into an installable Android APK using GitHub Actions — no local Android Studio or Gradle installation required.

## Step 1: Download & Extract
1. Download `TouchBridge-GitHub-Ready.zip`.
2. Right-click the ZIP file on Windows and select **Extract All...**.
3. Open the extracted `TouchBridge` folder. Inside, you should directly see:
   - `app/`
   - `gradle/`
   - `.github/`
   - `docs/`
   - `helper/`
   - `build.gradle.kts`
   - `settings.gradle.kts`
   - `gradlew` and `gradlew.bat`
   - `README.md`

## Step 2: Create a GitHub Repository
1. Sign in to GitHub and click **New repository**.
2. Name it `TouchBridge` (public or private).
3. Do **not** initialize with a README, `.gitignore`, or license (they are already included).

## Step 3: Upload Project Contents
- **Option A (Git CLI — Recommended)**:
  ```bash
  cd TouchBridge
  git init
  git add .
  git commit -m "Initial TouchBridge project"
  git branch -M main
  git remote add origin https://github.com/<YOUR_USERNAME>/TouchBridge.git
  git push -u origin main
  ```
- **Option B (GitHub Web UI)**:
  Drag and drop all files and folders *inside* the `TouchBridge` folder into the repository root on GitHub (do **not** upload only the ZIP archive). Ensure `.github/workflows/android-build.yml` is present.

## Step 4: Download the Compiled APK
1. Once pushed to `main`, open the **Actions** tab in your GitHub repository.
2. Select the **Android CI Build** workflow run.
3. Wait for the build and unit tests to finish.
4. Scroll down to **Artifacts** and download **`TouchBridge-Android-APK`**.
5. Extract the downloaded artifact ZIP to get `app-debug.apk`.
6. Transfer `app-debug.apk` to your Redmi Note 14 4G and install it.

## Note on Gradle Wrapper JAR
Because the project was packaged offline without network access, `gradle/wrapper/gradle-wrapper.jar` is not bundled. The GitHub Actions workflow uses `gradle/actions/setup-gradle@v4` with Gradle 8.9 automatically, so CI builds work cleanly without it. To generate the JAR locally on a PC with Gradle installed, run `gradle wrapper --gradle-version 8.9`.
