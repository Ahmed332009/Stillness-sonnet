# Stillness — a local-only doomscrolling blocker for Android

Kotlin · Jetpack Compose (Material 3) · Room · WorkManager · Navigation-Compose.
minSdk 26 · targetSdk/compileSdk 34 · AGP 8.5.2 · Gradle 8.7 · JDK 17.

**No backend. No `INTERNET` permission. No accounts. No analytics.** CI fails if the INTERNET permission ever appears in the APK.

## How it works

| Piece | File |
|---|---|
| Foreground-app detection + rule engine | `service/StillnessAccessibilityService.kt` |
| Full-screen block / friction screen | `service/BlockActivity.kt` |
| Shorts/Reels heuristics (**experimental**) | `service/ShortsDetector.kt` |
| "Stillness is active" notification | `service/GuardService.kt` |
| Re-arm after reboot / update | `service/BootReceiver.kt` |
| Midnight budget reset + log pruning | `work/MaintenanceWorker.kt` |
| Room entities / DAOs / DB | `data/` |
| Manual DI | `data/Graph.kt` |

### Rule semantics
* **Whole app (default, reliable):** any time the app comes to the foreground inside the rule's schedule it is blocked.
* **Hard block:** full-screen overlay with only “Go home” (Back also goes home).
* **Friction:** breathing screen for N seconds, then “Continue for M min” (or Go home). The grant is stored, so the app isn't re-blocked until the window expires.
* **Daily budget (optional):** the app is free until N minutes were used today (counted inside the schedule), then hard-blocked until midnight. A budget takes priority over mode.
* **Schedule:** start/end time (start == end → all day; start > end → overnight) plus weekday mask.
* **Pause 30 min:** dashboard escape hatch; start and early-resume are written to the history.

### ⚠️ Shorts/Reels-only mode is fragile
It looks for internal view IDs (e.g. `reel_recycler`, `clips_viewer_view_pager`) and a *selected* “Shorts”/“Reels” tab through `AccessibilityNodeInfo`. Those are implementation details of third-party apps and **will break when YouTube/Instagram/Facebook change their UI** — typically silently (nothing gets blocked). TikTok is treated as “the whole app is the feed”. Update the signatures in `ShortsDetector.kt` when needed. Use whole-app blocking when you need a guarantee.

### Honesty about permissions
If the user disables Accessibility, Stillness does not try to hide, re-enable or fight it: the dashboard shows a **“Protection is off”** banner and the persistent notification changes to **“Protection is off”**. On Android 13+ sideloaded builds need *App info → ⋮ → Allow restricted settings* before Accessibility can be enabled; onboarding explains this.

## Build

```bash
# Needs JDK 17 + Android SDK (platform 34). Gradle 8.7 or a generated wrapper:
gradle wrapper --gradle-version 8.7     # optional, then commit gradlew + gradle/wrapper/*
gradle assembleDebug                    # -> app/build/outputs/apk/debug/app-debug.apk
gradle assembleRelease                  # -> app/build/outputs/apk/release/app-release.apk (debug-signed)
```

CI (`.github/workflows/android.yml`) runs both on every push, verifies there is no INTERNET permission, and uploads the APKs as artifacts.

## Project tree

```
.
├── .github/workflows/android.yml
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/ (values, values-night, xml, drawable, mipmap-anydpi-v26)
        └── java/com/stillness/app/
            ├── StillnessApp.kt, MainActivity.kt
            ├── data/     Entities, Daos, StillnessDatabase, Prefs, Graph, Exporter
            ├── util/     TimeUtil, Permissions, Apps
            ├── service/  StillnessAccessibilityService, BlockActivity, ShortsDetector, GuardService, BootReceiver
            ├── work/     MaintenanceWorker
            └── ui/       theme, common, nav, onboarding, dashboard, rules, logs, settings
```
