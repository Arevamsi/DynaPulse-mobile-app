# DynaPulse Privacy Policy

**Effective Date:** December 2026  
**Application Name:** DynaPulse  
**Package ID (Placeholder):** `com.dynapulse.island`

## 1. Overview
DynaPulse is a native Android application that displays a customizable Dynamic Island floating pill overlay on your device. Your privacy is fundamental to our design: DynaPulse operates **100% locally** on your smartphone.

## 2. Information We Do Not Collect
- DynaPulse does **not** request the `INTERNET` permission.
- DynaPulse does **not** collect, store, sell, or transmit personal data, usage analytics, device identifiers, or crash telemetry to any server or third party.

## 3. Permissions & How They Are Used Locally

### A. Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)
Used solely to render the Dynamic Island pill overlay at the top of your screen over other apps.

### B. Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`)
Optional permission used solely to:
- Read active media playback metadata (song title, artist, album art) and transport controls.
- Display temporary notification previews in the Dynamic Island.

**Notification Data Handling:** Notification titles, messages, and app icons are processed strictly in volatile memory (RAM) for immediate display and are discarded when dismissed or replaced. They are never written to disk, logged, or transmitted. DynaPulse respects Android's lock-screen privacy visibility flags (`VISIBILITY_SECRET` / `VISIBILITY_PRIVATE`) and lets you disable notification previews at any time.

### C. Post Notifications (`POST_NOTIFICATIONS`)
Used on Android 13+ to display the foreground service status notification and local alerts when battery charging reaches 100% or a timer completes.

### D. Camera Cutout Alignment (No Camera Access)
DynaPulse never requests `CAMERA` permission and never accesses or activates camera hardware. Camera punch-hole alignment uses only Android's `DisplayCutout` geometric bounds and touch events on the floating overlay.

## 4. Local Storage
Your visual preferences (pill width, height, corner radius, position offsets, theme, and feature toggles) are stored locally on your device using Android `SharedPreferences`.

## 5. Contact
Replace this placeholder with your support email before publishing on Google Play:  
**Support Email:** `support@example.com`
