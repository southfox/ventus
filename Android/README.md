# Ventus for Android

Android port of the Ventus/Forescoop weather app. It lives in the `Android/`
folder of the [ventus](https://github.com/forescoop/ventus) repository, next to the
Swift/SwiftUI apps, as its own Gradle project. It was imported from the former
`forescoop-android` repository with its full git history.

## Android 1.0 scope

The phone, tablet and standalone Wear OS apps ship as version 1.0.0, independently
of Apple's 1.2.0 release. Android TV is out of scope. The Android 1.0 release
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

## Architecture

The modules follow the Apple apps' layout ([#396](https://github.com/forescoop/ventus/issues/396), [#412](https://github.com/forescoop/ventus/issues/412)):

| Module | Repository | Contains |
|---|---|---|
| `org.forescoop.ventus:core` | [ventus-core](https://github.com/forescoop/ventus-core), `android/` | Models, storage, the city list and the provider contract: `ForecastProvider`, `ForecastLocation`, `ForecastModelInfo`, `ForecastProviderRegistry` and `ForecastModelSelection` (`data/provider`). Knows no provider. |
| `org.forescoop.ventus:openmeteo` | [ventus-openmeteo](https://github.com/forescoop/ventus-openmeteo), `android/` | `OpenMeteoForecastProvider` and its client, model catalog and translator. |
| `:ui` | this repo | Shared Compose views for phone and Wear. |
| `:app`, `:wear` | this repo | The phone and Wear OS apps. They register providers at startup and use only the contract. |

### Core and providers from other repositories

`settings.gradle.kts` includes the core and each provider as a Gradle composite build, from source. The version of each is pinned in `dependencies.properties` (a tag, branch or commit), the way `Package.resolved` pins the Swift packages. At sync time Gradle fetches each pinned ref into `.deps/<repo>` (ignored by git) and refetches when the pin changes, so a fresh clone, Android Studio and CI need no extra step.

To work on the app and a provider together, point Gradle at your own checkout in `local.properties`:

```properties
ventus-core.dir=../../ventus-core
ventus-openmeteo.dir=../../ventus-openmeteo
```

### Private providers in Ventus Dev

The private Windguru provider is included only on a machine that asks for it in `local.properties`, either from a checkout or from the commit pinned in `dependencies.properties` (which needs read access to forescoop/ventus-windguru):

```properties
ventus-windguru.dir=../../ventus-windguru
# or
ventus.windguru=true
```

Then the `dev` flavor of `:app` and `:wear` compiles `src/providers/windguru` instead of `src/providers/public`, which registers `WindguruForecastProvider` next to Open-Meteo. With more than one provider registered, `ForecastProviderRegistry.current` is a `CombinedForecastProvider`: every provider's models are offered, each request goes to the provider that owns the model, and the results are merged so the mix averages across providers. The `store` flavor always compiles `src/providers/public` and never depends on a private provider; CI builds without it.

### Two apps: product flavors

`:app` and `:wear` each have two flavors, like the Apple projects generated from one spec:

| Flavor | App ID | Name | Icons | `BuildConfig.VENTUS_DEV` |
|---|---|---|---|---|
| `store` | `org.forescoop.ventus` | Ventus | normal | `false` |
| `dev` | `org.forescoop.ventus.dev` | Ventus Dev | orange flask badge | `true` |

The dev flavor skips the Firebase config, so Remote Config stays off there and the app uses its built-in defaults. Private providers will be registered only in the dev flavor.

### Adding a provider

1. Implement `ForecastProvider` from the core in an `android/` build in the provider's repository, as ventus-openmeteo does.
2. Pin it in `dependencies.properties`, add it to the list in `settings.gradle.kts`, and depend on it from `:app` and `:wear`.
3. Register it next to Open-Meteo in `VentusApplication.onCreate` and `WearForecastSource`.

## Build and checks

Open the project in Android Studio or install JDK 17 and Android SDK 35, then run:

```sh
./gradlew testDebugUnitTest testStoreDebugUnitTest testDevDebugUnitTest lintDebug lintStoreDebug :app:assembleStoreDebug
```

`./install-testapp.swift --dev` builds and installs Ventus Dev instead of Ventus.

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
PR into `dev`; then tag the release candidate there as `android-v1.0.0-rc.N` and submit
that snapshot to Google Play. After Google approves it, merge the same approved
snapshot to `master` and tag it `android-v1.0.0`. The `android-` prefix keeps these
tags apart from Apple's `vX.Y.Z` tags (`v1.0.0` is already Apple's). Also tag
ventus-core and ventus-openmeteo at the commits pinned in `dependencies.properties`.
`versionName` is `1.0.0 (yyyyMMddHHmmss)`, the build time in Argentina. The Open-Meteo migration and store readiness are tracked in [#332](https://github.com/forescoop/ventus/issues/332),
[#364](https://github.com/forescoop/ventus/issues/364) and [#365](https://github.com/forescoop/ventus/issues/365).
