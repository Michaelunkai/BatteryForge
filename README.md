# BatteryForge

Android battery monitor and optimizer by Michael Fedorovsky.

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
Download `BatteryForge-1.0.0.apk` from the latest GitHub Release and install it
(allow installs from your browser/files app when Android asks).

## License
MIT
