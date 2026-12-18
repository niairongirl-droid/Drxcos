# DRXCOS

**DRXCOS** is an Android Discord companion concept built with Kotlin and Jetpack Compose.

## Current build

- Android application ID: `com.drxcos.app`
- Discord application ID: `1583622459087654935`
- Minimum Android version: Android 8.0 (API 26)
- UI: dark, purple-accented Compose interface
- Screens: Home, Modules, Themes, Activity Studio, and Profile
- Themes: Midnight Purple, Obsidian, and Violet Glow; selections update the app palette
- Activity Studio: editable local activity-card preview (does not publish Discord Rich Presence)
- Modules: early prototype switches; not yet installable plugins
- Discord sign-in: OAuth2 authorization-code flow with PKCE; requests only the `identify` scope
- Build: GitHub Actions produces a debug APK artifact

## Discord Developer Portal setup

Before testing Connect Discord, configure the OAuth2 settings for the Discord application:

1. Add this exact redirect URI:
   `discord-1583622459087654935:/authorize/callback`
2. Enable **Public Client** for the application so the mobile PKCE flow can exchange authorization codes without embedding a Client Secret in the APK.
3. Save the settings.

Do not put a Client Secret or bot token in this repository or the Android app.

## Important scope

DRXCOS is a companion app, not a patched or injected version of the official Discord app. Account authorization uses Discord's OAuth2 flow. Features will be limited to capabilities supported by Discord's APIs and platform rules. Never enter a Discord password or paste a user token into DRXCOS.

The early OAuth implementation keeps the access token in memory only and reads the basic profile after authorization. It does not persist the token between app launches.

## Build the APK

1. Open the **Actions** tab in this repository.
2. Select **Build DRXCOS APK**.
3. Open the latest successful run.
4. Download the **DRXCOS-debug-apk** artifact.

The APK is a debug build for testing and is not a signed Play Store release.
