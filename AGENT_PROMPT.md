# Prompt for your coding agent (compile Stillness on GitHub Actions)

Copy everything below the line into your agent.

---

You are working in a Git repository that contains a complete native Android project called **Stillness** (Kotlin, Jetpack Compose, Room, WorkManager; AGP 8.5.2, Gradle 8.7, JDK 17, compileSdk/targetSdk 34, minSdk 26). The project root contains `settings.gradle.kts`, `build.gradle.kts`, `app/`, and `.github/workflows/android.yml`.

**Goal:** get the GitHub Actions workflow `Android CI` to go green and produce a downloadable debug APK (and a debug-signed release APK). I could not compile this code locally, so expect a few small compile errors and fix them.

**Steps**

1. Make sure the repo is on GitHub (`gh repo create stillness --private --source=. --push` if there is no remote). The workflow file must be at `.github/workflows/android.yml` in the repo root.
2. Push to a branch and watch the run: `gh run watch` (or `gh run list` + `gh run view <id> --log-failed`).
3. If the build fails, read the *first* real error (Kotlin compile error, KSP/Room error, manifest merge error, resource error, dependency resolution). Fix it with the **smallest possible change** and push again. Repeat until both `gradle assembleDebug` and `gradle assembleRelease` succeed. Typical things that may need fixing: a missing import, a Compose/Material3 API signature, a Room query/type issue, a manifest attribute.
4. When it is green, download the artifacts with `gh run download` and tell me the path of `app-debug.apk` and `app-release.apk`. Also show the output of the workflow step "Verify the manifest has no INTERNET permission".
5. Optional: run `gradle wrapper --gradle-version 8.7` locally or in CI and commit `gradlew`, `gradlew.bat`, `gradle/wrapper/*` (the workflow works without them because it uses `gradle/actions/setup-gradle` with Gradle 8.7).

**Hard constraints — do not violate**

* Never add `android.permission.INTERNET` (or any networking library, analytics, crash reporter, Firebase, ads). The CI step that checks for it must keep passing.
* Do not add accounts, login, servers or telemetry.
* Keep minSdk 26, compileSdk/targetSdk 34, Kotlin 1.9.24 + Compose compiler 1.5.14 + KSP 1.9.24-1.0.20, AGP 8.5.2 (change versions only if a build error truly requires it, and say why).
* Do not add Hilt/Dagger. Keep the manual singleton `Graph`.
* Do not try to make the app hide itself, auto-re-enable Accessibility, or defeat Android's permission model. If Accessibility is off, the UI must keep showing the “Protection is off” banner.
* Keep whole-app blocking as the default; the Shorts/Reels-only mode stays marked **experimental/fragile** in the UI and README.
* Don't restructure the architecture — only fix what is broken.

**Definition of done:** the latest workflow run on the default branch is green, both APK artifacts are uploaded, and you have summarised every change you made to the source (file + one line each).
