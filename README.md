# BatteryForge

Android battery monitor and optimizer by Michael Fedorovsky.

## One click: FORGE
Tap the big **FORGE — Optimize Everything** button and BatteryForge runs every
optimization automatically, showing each step live: adaptive brightness, screen
timeout, dark mode, 60 Hz cap, battery-saving location, Wi-Fi/Bluetooth scan
toggles, adaptive battery, animation scales, background-app restrictions and
kills, cache trim, and Battery Saver — then verifies every setting by reading
it back and reports a score. A Restore button reverts the settings.
For the full effect, grant the protected permissions once via ADB:
`adb shell pm grant com.michaelunkai.batteryforge android.permission.WRITE_SECURE_SETTINGS`
and `adb shell appops set com.michaelunkai.batteryforge GET_USAGE_STATS allow`.

## Features
- **Live battery monitor** — level, status, health, temperature, voltage, technology,
  current now (mA), charge/energy counters, and estimated time to full/empty.
- **Ranked optimizations** — scored, actionable checks (Battery Saver, heat, brightness,
  screen timeout, background restrictions, charging habits), each deep-linking to the
  relevant system settings.
- **Per-app drain** — top foreground apps of the last 24 h via UsageStats (the best
  per-app drain proxy Android exposes without root), after granting usage access.
- **History** — battery-level samples kept for 7 days with a chart, range, and
  charge/discharge rate (%/h) with time-to-empty/full estimates.

## Build
Requires JDK 17 and the Android SDK (platform 35).

```powershell
$env:JAVA_HOME = 'F:\AndroidStack\jdk'
# local.properties: sdk.dir=F\:\\AndroidStack\\sdk
gradle :app:assembleRelease
```

## Install
Download `BatteryForge-1.1.0.apk` from the latest GitHub Release and install it
(allow installs from your browser/files app when Android asks).

## License
MIT
