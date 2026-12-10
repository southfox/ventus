# Ventus for Android

Android port of the Ventus/Forescoop weather app. It lives in the `Android/`
folder of the [ventus](https://github.com/forescoop/ventus) repository, next to the
Swift/SwiftUI apps, as its own Gradle project. It was imported from the former
`forescoop-android` repository with its full git history.

## Android 1.0 scope

The phone, tablet and standalone Wear OS apps ship as version 1.0.0, independently
of Apple's 1.1.0 release. Android TV is out of scope. The Android 1.0 release
candidate and readiness checklist are tracked in [#260](https://github.com/forescoop/ventus/issues/260)
and [#365](https://github.com/forescoop/ventus/issues/365).

The app includes dashboard, grid, graph and overview forecasts; saved locations,
search, widgets and Wear OS tiles and complications. Forecasts and place search
use Open-Meteo. Provider attribution appears in the apps.
- **Tech Stack**:
    - Kotlin + Jetpack Compose + Material3
    - Jetpack Glance for widgets
    - Compose Canvas for custom charts
    - OkHttp + Gson for Open-Meteo requests
    - Android DataStore for local persistence

## Build and checks

Open the project in Android Studio or install JDK 17 and Android SDK 35, then run:

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The checked-in Gradle wrapper downloads the configured Gradle version. CI runs
unit tests and lint on pull requests targeting `dev` or `main`, pushes to those
branches, and manual runs. The lint baseline records existing findings; new lint
errors fail CI. Reduce the baseline as existing issues are fixed. Instrumented
tests need an emulator or device and are not currently run in CI.

## Download a test build

After checks pass, the **Android CI** workflow builds a debug APK. Open the
workflow run on GitHub Actions and download the `ventus-android-debug-apk`
artifact from its summary, unzip it, and install the APK on an Android device
(Android 8.0 or newer). GitHub sign-in and repository read access are required;
artifacts expire after 14 days. Standard GitHub-hosted runners are free for
public repositories. Reports are also retained for 14 days.

These builds use a temporary debug signing key. Different runs may have different
keys, so installing an update can require uninstalling the previous build and
losing its local data. They are for testing, not Play Store distribution.

For release-candidate testers, use Google Play internal or closed testing through
the **Android release** workflow, as described in [docs/play-store.md](docs/play-store.md).
The Actions debug APK is for quick smoke tests only; it is not signed for Play
distribution and a build from a different run may require uninstalling the prior
APK before installation.

## Release flow

Android follows `dev` for development. First merge the reviewed release-preparation
PR into `dev`; then tag the release candidate there as `v1.0.0-rc.N` and submit
that snapshot to Google Play. After Google approves it, merge the same approved
snapshot to `master` and tag it `v1.0.0`. Keep this release independent of Apple's
1.1.0 tags. The Open-Meteo migration and store readiness are tracked in [#332](https://github.com/forescoop/ventus/issues/332),
[#364](https://github.com/forescoop/ventus/issues/364) and [#365](https://github.com/forescoop/ventus/issues/365).
