# DynaPulse – Dynamic Island for Android

Native Java Android application (`minSdk 26`, `targetSdk 35`) inspired by Apple's Dynamic Island, tailored for Android 14+ smartphones including the **Redmi K50i** (centered front camera punch-hole).

## Architecture

- `DynaPulseApplication`: Theme initialization & notification channel setup.
- `ui.activities`:
  - `SplashActivity`: Branded intro routing to onboarding or dashboard.
  - `OnboardingActivity`: 3-step intro & transparent permission disclosure.
  - `MainActivity`: Master toggle, live activity previews (Expand, Charging, Volume, Notification, Call, Navigation, Bluetooth), multi-timer & stopwatch, and navigation.
  - `SettingsActivity`: Live sliders for collapsed width, expanded panel width, height, corner radius, X/Y offset, cutout alignment mode, animation speed, Light/Dark/AMOLED themes, privacy, and module toggles.
  - `AppShortcutsActivity`: `RecyclerView`-based picker & order manager for favorite quick-launch apps.
  - `PermissionsActivity`: Guided permission checks, Android 14 sideload restricted-setting guide, and MIUI/HyperOS battery tip.
  - `PrivacyPolicyActivity`: In-app offline-first privacy policy.
- `service`:
  - `DynamicIslandService`: `specialUse` Foreground Service managing `WindowManager` overlay, gestures (tap, long-press, horizontal swipe switching, upward swipe collapse, outside tap), and lifecycle cleanup.
  - `DynaNotificationListenerService`: `NotificationListenerService` routing calls, navigation prompts, live activities, and notification queues in-memory.
- `ui.island`: `DynamicIslandView`, `IslandShortcutAdapter`, `CutoutHelper`, `IslandData`, `IslandState`.
- `animation`: `IslandAnimatorController` (`ValueAnimator`, `ObjectAnimator`, spring expand/collapse, 6-bar waveform, charging pulse, alert flash).
- `media`: `MediaSessionController` (artwork, title/artist, elapsed/remaining time, live seekbar, play/pause/next/prev, open media app).
- `connectivity`: `ConnectivityMonitor` (Bluetooth/wired audio via `AudioDeviceCallback`, Wi-Fi via `NetworkCallback`, Hotspot broadcasts).
- `shortcut`: `AppShortcutManager` (discovers launchable apps via `<queries>` without `QUERY_ALL_PACKAGES`).
- `timer`, `receiver`, `permission`, `prefs`, `util`.

## Before Publishing

1. Replace placeholder `applicationId "com.dynapulse.island"` in `app/build.gradle` with your unique reverse-domain package ID if desired.
2. Host `PRIVACY_POLICY.md` at a public HTTPS URL for Google Play Console.
3. Generate a release keystore and copy `keystore.properties.example` to `keystore.properties`.

## Build Commands

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat bundleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`

## Redmi K50i (Android 14 / HyperOS) Testing Checklist

1. Install via USB debugging (`adb install -r app/build/outputs/apk/debug/app-debug.apk`) to avoid Android 14's sideloaded "Restricted setting" lock on Notification Access (or unlock via **Settings → Apps → Manage apps → DynaPulse → Allow restricted settings**).
2. Grant **Display Over Other Apps**, **Notification & Media Access**, and **Post Notifications**.
3. Set **Battery saver → No restrictions** in App Info.
4. Test gestures & activities across Home Screen, YouTube, Instagram, and Browser:
   - Single tap to expand/collapse; swipe up to collapse; tap outside to collapse; long press for Quick Actions; swipe left/right to switch simultaneous activities.
   - Music SeekBar, elapsed/remaining timestamps, Play/Pause/Next/Prev.
   - Hardware volume buttons + interactive expanded Volume SeekBar.
   - Charging & low-battery indicators, multi-timers, incoming/ongoing call actions, Maps turn-by-turn navigation, Bluetooth audio & Wi-Fi status, and favorite app shortcuts.
