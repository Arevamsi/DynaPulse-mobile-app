# DynaPulse – Google Play Store Listing & Compliance Draft

## Store Listing Copy

- **App Name:** DynaPulse
- **Short Description (<= 80 chars):**
  Sleek Dynamic Island overlay for music, charging, timers, volume & alerts.
- **Category:** Personalization / Tools

### Full Description
Bring a fluid, customizable Dynamic Island experience to your Android smartphone with **DynaPulse**—crafted natively in Java with Material Design 3 and smooth spring animations.

**Key Features:**
- **Camera Punch-Hole Alignment:** Smartly detects centered and edge display cutouts so the black pill sits cleanly around your front camera without blocking your status bar or activating the camera hardware.
- **Tap to Expand & Collapse:** Smooth spring-like expansion with single-tap controls and automatic collapse when you tap outside.
- **Music Player Controls:** Live song title, artist, album artwork, animated equalizer bars, and Play/Pause/Next/Previous controls for your favorite media apps.
- **Charging & Battery Status:** Animated charging indicator, fast-charge status, live percentage, temperature readout, and 100% charging completion alert.
- **Smart Notification Previews:** App icon and message previews with lock-screen privacy protection and one-tap Open or Dismiss.
- **Built-In Timer & Stopwatch:** Live countdown and elapsed timer right inside the pill with completion alerts.
- **Compact Volume Indicator:** Instant visual feedback on volume key presses without background polling.
- **Deep Customization:** Adjust pill width, height, corner radius, X/Y offset, animation speed, haptics, and choose between Dark, AMOLED, and Light themes.

**Privacy First:**
DynaPulse has **no internet permission**, zero ads, and zero tracking. All notification and media info stays strictly on your device in memory.

---

## Google Play Console Policy Declarations

1. **Foreground Service (`specialUse`):**
   - **Justification:** DynaPulse's core user-facing feature is a persistent floating Dynamic Island overlay (`WindowManager` `TYPE_APPLICATION_OVERLAY`) toggled explicitly by the user so they can monitor media, charging, timers, and notifications across apps. A foreground service keeps the overlay responsive and prevents unexpected OS termination while active.
2. **Notification Listener (`BIND_NOTIFICATION_LISTENER_SERVICE`):**
   - **Data Safety:** Notification content is processed ephemerally in RAM for on-screen display only, never stored or transmitted off-device.
3. **Overlay Permission (`SYSTEM_ALERT_WINDOW`):**
   - **Disclosure:** Prominent in-app disclosure in Onboarding and Permissions screen before directing the user to Android Overlay Settings.
4. **No Accessibility Service:**
   - DynaPulse intentionally avoids `AccessibilityService` to comply cleanly with Google Play's Accessibility Policy.
