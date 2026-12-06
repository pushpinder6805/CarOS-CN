# CarOS-CN 0.1.0

Native Android 8+ automotive HOME launcher; designed for resource-constrained Android 10 head units. Separate package `com.caros.cn`, independent of CarKam-SN and CarControl-SN. No root or internet permission. Install the APK normally, test the app first, then choose CarOS-CN in Android Home settings only if your firmware permits it. Restore the original launcher through the same settings. Never disable or uninstall factory launcher/reverse camera services.

## Included
- Adaptive landscape dashboard, four color themes, custom Canvas GPS dial, live connectivity indicator, clock, app shortcuts.
- App drawer, search, favorites, hide/unhide inside CarOS, long-press app information/uninstall via Android settings.
- Built-in gradients and low-frame-rate animated ambient wallpapers; local image import (20 MB max) and muted looping video import (80 MB max). These are launcher backgrounds, not global live-wallpaper services. Optional explicit system photo wallpaper.
- Idle ambient clock (off by default), optional Android DreamService if system supports it. Never force the screen or CPU awake.
- Maps destination handoff via geo intent; no embedded navigation/map SDK. Foreground GPS speed estimate and approximate visible-session distance, no location history. Vehicle speedometer remains authoritative.
- Media session metadata and controls with user-granted notification access; notification list shows app names only, never message content. No notification upload.
- Internet/Wi-Fi/Bluetooth system panels, media volume, launcher-only brightness and system settings. Android 10 restricts direct network toggles.
- Launch CarKam-SN and CarControl-SN if installed. No direct car/MCU integration or factory safety override.
- Animations, video and GPS stop on Activity pause and standard Android standby signals. No foreground recording services, boot receivers or wake-lock requests.

## Test parked
1. Install and open; confirm dashboard, drawer and all settings at head-unit resolution. Keep factory launcher.
2. Select each theme; test static, animated and photo/video wallpaper (device may lack a file picker or support for a given video codec).
3. Test Home selection, return to factory launcher and confirm factory reverse display. Do not run camera/launcher tests while driving.
4. Grant GPS only if desired; grant notification access only if desired. Check music control and native connectivity panels.
5. Check screensaver, standby, ignition-off USB behavior and restart. Some vendor firmware may reject alternate HOME activities or not support Android dreams. Device performance and power-down require physical verification.

## Build
JDK 17, Gradle 8.7, Android SDK 34. `gradle :app:assembleDebug`. GitHub Actions builds and verifies a signed debug APK and generates SHA256SUMS. CI-generated debug keys can differ between runs; a signature mismatch requires reinstalling, which resets local settings. Configuration export is not implemented in this first build.

## Roadmap
Actual navigation rendering, album art, richer notification controls, layout editor, configuration export, additional screensavers and verified car integration require further testing. No claim of direct vehicle controls in this release.
