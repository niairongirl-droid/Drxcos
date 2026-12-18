# DRXCOS

**DRXCOS** is an Android Discord companion concept built with Kotlin and Jetpack Compose.

## Current build

- Android application ID: `com.drxcos.app`
- Minimum Android version: Android 8.0 (API 26)
- UI: dark, purple-accented Compose interface
- Screens: Home, Modules, Themes, and Profile
- Build: GitHub Actions produces a debug APK artifact

## Important scope

DRXCOS is a companion app, not a patched or injected version of the official Discord app. Account authorization will use Discord's official OAuth2 flow. Features will be limited to capabilities supported by Discord's APIs and platform rules. Never enter a Discord password or paste a user token into DRXCOS.

## Build the APK

1. Open the **Actions** tab in this repository.
2. Select **Build DRXCOS APK**.
3. Open the latest successful run.
4. Download the **DRXCOS-debug-apk** artifact.

The APK is a debug build for testing and is not a signed Play Store release.
