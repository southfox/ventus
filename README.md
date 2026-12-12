<p align="center">
  <img src="docs/ventus-icon.png" width="128" height="128" alt="Ventus app icon">
</p>

<h1 align="center">Ventus</h1>

<p align="center">
  Wind and weather forecasts from open weather models, for every Apple device.
</p>

<p align="center">
  <a href="https://apps.apple.com/app/id6799129931"><img src="https://img.shields.io/itunes/v/6799129931?label=App%20Store&logo=apple&color=0D96F6" alt="App Store version"></a>
  <img src="https://img.shields.io/badge/TestFlight-Xcode%20Cloud-0D96F6?logo=xcode&logoColor=white" alt="TestFlight via Xcode Cloud">
  <a href="https://github.com/forescoop/ventus/actions/workflows/ios-pr.yml"><img src="https://github.com/forescoop/ventus/actions/workflows/ios-pr.yml/badge.svg?event=pull_request" alt="PR checks"></a>
  <a href="https://github.com/forescoop/ventus/actions/workflows/android-ci.yml"><img src="https://github.com/forescoop/ventus/actions/workflows/android-ci.yml/badge.svg?branch=dev" alt="Android CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/forescoop/ventus" alt="License"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/platforms-iOS%20%7C%20iPadOS%20%7C%20macOS%20%7C%20watchOS%20%7C%20Android%20%7C%20Wear%20OS-lightgrey" alt="Platforms">
  <img src="https://img.shields.io/badge/OS-26.0%2B-blue" alt="OS 26.0 or later">
  <img src="https://img.shields.io/badge/Swift-6.2-F05138?logo=swift&logoColor=white" alt="Swift 6.2">
  <img src="https://img.shields.io/badge/UI-SwiftUI-0A84FF" alt="SwiftUI">
  <img src="https://img.shields.io/badge/SwiftPM-compatible-brightgreen" alt="Swift Package Manager">
  <a href="https://ventus.ar"><img src="https://img.shields.io/badge/website-ventus.ar-orange" alt="Website"></a>
</p>

Ventus is a SwiftUI weather-forecast app built on the open weather models served by [Open-Meteo](https://open-meteo.com). Its shared `Ventus` Swift package provides the forecast client, typed domain models, unit conversions, persistence helpers, and reusable views used by the Apple-platform app targets.

![Ventus architecture](docs/architecture.png)

The editable source for this diagram is [docs/architecture.puml](docs/architecture.puml).

## Highlights

- Forecasts for any place or map point from eight global models (GFS, ECMWF IFS, ECMWF AIFS, ICON, GEM, Météo-France, UK Met Office, JMA), plus Open-Meteo marine waves and place search. No account needed.
- SwiftUI dashboards and a dense forecast grid for iPhone, iPad, Mac and Apple Watch.
- Forecast-model multi-selection combined locally into one forecast (Ventus Mix, an equal average of the selected models), including circular wind-direction averaging and per-model source comparisons.
- Explicit units for wind, temperature, precipitation, freezing level, and sea-level pressure.
- A weather-aware native SwiftUI animated background shared by the dashboard and forecast grid, including wind, clouds, rain, snow, and atmospheric effects.
- Saved map locations and searched places, synced to the watch, widgets and App Clip by coordinates.
- A provider protocol with stub implementations, so previews and tests don't make network requests.

## Download

| Where | Link |
| --- | --- |
| App Store (iPhone, iPad, Mac and Apple Watch) | [Ventus Forecast](https://apps.apple.com/app/id6799129931) |
| Website | [ventus.ar](https://ventus.ar) |
| Development website | [dev.ventus.ar](https://dev.ventus.ar), updated from `dev` |
| Support | [ventus.ar/support](https://ventus.ar/support/) |
| Privacy policy | [ventus.ar/privacy](https://ventus.ar/privacy/) |

Ventus is a single universal purchase (`org.forescoop.iOSnowatch`): buying it once covers every platform as each one is released. Every merge to `dev` is built by Xcode Cloud, which uploads the builds to TestFlight with the same version and build number. Pull requests are tested and built on GitHub Actions.

Pushing a feature branch opens a pull request to `dev` automatically, with the template filled from the issue in the branch name (`190-…`), the commits and the changed files; later pushes refresh only the generated parts, and the Testing section is filled when the checks finish. Add `[no-pr]` to the commit message to skip it. Each push to a branch with an open pull request also comments `@codex review` on it, posted with `AUTO_PR_TOKEN` so Codex accepts the request; add `[no-review]` to the commit message to skip that. A pull request where Codex has left a comment or review is never merged automatically; merge it by hand once the feedback is handled. The TestFlight notes of each build use only the pull request's Summary and Release notes. When GitHub has no macOS runner available, the failed jobs are retried automatically up to 3 times (after 5, 10 and 15 minutes); real build or test failures are never retried.

## Codex pull request reviews

Codex can review changes across this entire repository: Apple apps and packages,
Android, the website, and CI. Repository-specific review rules live in
[AGENTS.md](AGENTS.md).

Enable reviews for `forescoop/ventus` in
[Codex code review settings](https://chatgpt.com/settings/code-review): select the
repository and turn on **Automatic review** under **Review code**. Under
**Personal preferences**, enable **Automatic review** and choose the desired
**Review trigger** for your pull requests. These account settings are configured
outside the repository; adding `AGENTS.md` does not enable reviews by itself.

To turn Codex reviews off, set the repository variable `CODEX_REVIEW` to `off`
(Settings → Secrets and variables → Actions → Variables). Pushes then post no
`@codex review` request, the **Codex review** status reports success, and
auto-merge no longer waits for Codex. Delete the variable to turn reviews back on.

To request a review manually, comment `@codex review` on a pull request. The
built-in integration uses your ChatGPT plan and does not require an
`OPENAI_API_KEY` GitHub secret. Reviews complement the existing platform checks;
they do not add a required approval or change the auto-merge policy. See the
[Codex GitHub review guide](https://learn.chatgpt.com/docs/third-party/github).

## Compatibility

The package requires Swift tools 6.2 and Apple platform version 26.0 or later.

| Platform | Minimum OS | Experience | Availability |
| --- | --- | --- | --- |
| iPhone / iPad | iOS / iPadOS 26.0 | Dashboard, forecast grid and graph, place and map picker, saved locations, model comparison | App Store |
| Widgets | iOS / iPadOS 26.0 | Home Screen and Lock Screen forecast widgets | App Store |
| App Clip | iOS 26.0 | A place's current conditions and next hours from a `ventus.ar/forecast/<city>` link, with a button to get the full app | App Store (1.1) |
| Apple Watch | watchOS 26.0 | Compact forecast, place search and model picker; ships inside the iPhone app | App Store (1.1) |
| Mac | macOS 26.0 | Wide dashboard, saved-location map workspace, desktop and Notification Center widgets | App Store (1.1) |
| Android phone / tablet | Android 8.0 (API 26) | Kotlin and Jetpack Compose app: dashboard, forecast grid and graph, location picker, favorites, Glance home-screen widgets; still loads from Windguru until [#332](https://github.com/forescoop/ventus/issues/332) | Google Play (1.1); see [Android/](Android/README.md) |
| Wear OS | Wear OS 3 (API 30) | Standalone watch app, tile and complications; uses the phone's Windguru account | Google Play (1.1) |

Release 1.1 ships on iPhone, iPad, Mac, Apple Watch, Android phones and tablets, and Wear OS, plus the iPhone App Clip, which opens a city's forecast from a `ventus.ar/forecast/<city>` link without installing the app. Apple TV, Vision Pro and Android TV are kept in the code but aren't part of 1.1.

`VentusIOS` is the iOS app target. `VentusWatchOnly` is the watchOS app, embedded in and companion to `VentusIOS`.

## Repositories

Ventus is split across four repositories in the [forescoop](https://github.com/forescoop) organization:

| Repository | Visibility | Contents |
|---|---|---|
| [forescoop/ventus](https://github.com/forescoop/ventus) | public | The apps (`App/`), the Android app, the website, CI, and the small `VentusProviders`, `VentusWidgets` and `VentusFirebase` packages |
| [forescoop/ventus-core](https://github.com/forescoop/ventus-core) | public | The `Ventus` package: forecast domain, `ForecastProviding`, the provider registry, the combined provider, views and view models |
| [forescoop/ventus-openmeteo](https://github.com/forescoop/ventus-openmeteo) | public | The Open-Meteo provider (`VentusOpenMeteo`) |
| forescoop/ventus-windguru | private | The Windguru provider (`VentusWindguru`), used only by Ventus Dev |

Each package is versioned with its own tags. Providers depend only on `ventus-core`; the core never imports a provider.

## Run the app

The Xcode projects are not in git: they are generated from an [XcodeGen](https://github.com/yonaskolb/XcodeGen) spec. After cloning, and after pulling a change to the spec, run:

```sh
App/Scripts/generate-projects.sh
```

It uses `xcodegen` if version 2.49.0 is installed, and otherwise downloads that release once and checks its SHA-256. The first run also turns on the repo's git hooks (`.githooks/`), which run the script again after every `git pull`, branch switch and rebase, so the projects always match the checked-out branch. Generation problems are printed as a warning and never stop the git command. To turn the hooks off, run `git config --unset core.hooksPath`. It writes two projects. Both build the same sources, assets and Info.plists:

| Project | App | Providers | Who can build it |
|---|---|---|---|
| `App/Ventus.xcodeproj` | **Ventus**, the App Store app (`org.forescoop.iOSnowatch`) | Public only (Open-Meteo) | Anyone |
| `App/VentusDev/VentusDev.xcodeproj` | **Ventus Dev** (`org.forescoop.ventusdev`), with flask-badged icons and no App Clip | Public plus private (Windguru) | Only with access to `forescoop/ventus-windguru` |

Ventus Dev defines the `VENTUS_DEV` compilation condition in its Debug and Release configurations, and registers private providers only under it. Each app has its own App Group (`VENTUS_APP_GROUP`: `group.org.forescoop.shared` for Ventus, `group.org.forescoop.ventusdev` for Ventus Dev), so their settings, saved places, caches and widgets stay separate on one device. CI builds and tests only `Ventus.xcodeproj`.

### Packages during development

The apps use `ventus-core`, `ventus-openmeteo` and (Ventus Dev) `ventus-windguru` from their `dev` branches. The committed `Package.resolved` files (`Package.resolved`, and one inside each generated project's `project.xcworkspace`) pin the exact commits that are built, also on Xcode Cloud. After a package change merges, update them with **File → Packages → Update to Latest Package Versions** (or `swift package update`) and commit them. Android pins the same commits in `Android/dependencies.properties`.

To build against your local checkouts of those repos, next to this one, without pushing anything:

```sh
VENTUS_LOCAL_PACKAGES=YES App/Scripts/generate-projects.sh
```

Don't commit the `Package.resolved` files while using local packages; run the script again without the variable first. When a build goes to the App Store, every repo is tagged at the commits it used, with the same release-candidate name (for example `1.2.0-rc.1`).

### Editing the projects

Changes made in Xcode's project editor are lost at the next generation. Change targets, files and build settings in the spec, then regenerate. Source files are picked up from their folders, so adding a file to an existing folder only needs a regeneration.

| File | Contains |
|---|---|
| `App/xcodegen/common.yml` | Everything both apps share: targets, files, build settings, Watch and widget embedding, the launch-screen script |
| `App/project.yml` | The App Store app: bundle ID prefix, icons, App Store signing, the App Clip, schemes |
| `App/VentusDev/project.yml` | Ventus Dev: its bundle ID prefix and icons, automatic signing, `VENTUS_DEV`, the private Windguru package, schemes |

Shared build settings read a few per-app variables: `VENTUS_BUNDLE_ID_PREFIX`, `VENTUS_DISPLAY_NAME`, `VENTUS_APP_DIR`, `VENTUS_APP_ICON` and `VENTUS_IOS_ENTITLEMENTS`.

Only each project's `Package.resolved` is committed, which pins package versions for everyone and for Xcode Cloud. GitHub Actions and Xcode Cloud (`App/ci_scripts/ci_post_clone.sh`, `App/VentusDev/ci_scripts/ci_post_clone.sh`) run the same script before building.

To run the app repo's own package tests from the command line:

```sh
swift test
```

## Forecast data and privacy

Ventus has no accounts. Forecasts come from Open-Meteo's free API, which needs no key: `api.open-meteo.com` for the weather models, `marine-api.open-meteo.com` for waves and `geocoding-api.open-meteo.com` for place search. Forecast requests send only the coordinates (rounded to four decimals), the chosen models and the variables; place search sends the text typed and the app's language. Nothing identifies the user.

The dashboard starts at Bariloche when nothing is selected. It remembers the active place, saved map locations, the models chosen for each place and the units. Model lists come from a fixed catalog (`OpenMeteoModel.catalog`, IDs 9001–9008), with GFS, ECMWF IFS, ICON and GEM selected by default.

The dashboard and grid can blend selected models into one local forecast (**Forecast models**). Every model counts the same. When more than one model is selected, the comparison controls reveal the original source values per metric.

Updating from 1.0 migrates saved Windguru locations to coordinates where possible, clears forecasts cached from Windguru, and removes the stored Windguru password from the Keychain. Locations saved only by a Windguru spot number ask to be searched again.

## Architecture

Forecast providers plug in through the `ForecastProviding` protocol in `ventus-core`, and each app project chooses which ones it ships:

- **Registry.** At launch each app registers its providers with `ForecastProviderRegistry.register(_:)`. `VentusProviders.register()` registers the public ones (today Open-Meteo); Ventus Dev also registers Windguru under `#if VENTUS_DEV && canImport(VentusWindguru)`. The registry starts empty; with nothing registered, `current` fails with `noProviderRegistered`.
- **Several providers at once.** When more than one provider is registered and turned on (Settings → Forecast providers), `CombinedForecastProvider` loads from all of them. Forecast models are grouped by provider, each group with Select all / Select none, and the Ventus Mix averages every selected model equally.
- **Open-Meteo.** `OpenMeteoForecastService` uses `URLSession` to fetch forecasts, waves and places, and `OpenMeteoForecastTranslator` maps the responses into the shared forecast domain (`SpotForecast`, one forecast per model). `ForecastPlaceLoader` turns a saved place, map point or city link into coordinates and blends the models for the widgets, watch, App Clip, alerts and Siri.
- Tests inject stub providers, so no test makes network requests.

### Adding a provider

1. Create a package that depends on `ventus-core` and implements `ForecastProviding`: model list, forecast for coordinates, and place search.
2. Expose a `ForecastProviderOption` (ID, name, short name for the widget footer, models).
3. Register it in the app: in `VentusProviders.register()` for a public provider, or behind `#if VENTUS_DEV` in the app entry points for a private one. Private providers are linked only from `VentusDev.xcodeproj`.

The [PlantUML source](docs/architecture.puml) is the canonical diagram. Regenerate `docs/architecture.png` with PlantUML after changing it:

```sh
PLANTUML_LIMIT_SIZE=16384 plantuml -tpng docs/architecture.puml
```

## Migration notes

The former standalone migration log is maintained here.

- The internal library was migrated to the root Swift package, with resources processed by Swift Package Manager and loaded through `Bundle.module`. Legacy dependency-manager configuration, generated workspace metadata, framework references, and build phases were removed.
- Every package and app target has a 26.0 deployment target. The Xcode project links the local `Ventus` product directly for iOS, watchOS, macOS, tvOS, and visionOS.
- UIKit view controllers and the main storyboard were removed in favor of SwiftUI app lifecycles across the app targets.
- The SwiftUI `ForecastDashboardView` provides the adaptive dashboard, while `WindguruForecastGridView` (named before the move to Open-Meteo) provides the dense horizontal forecast grid. Both share the animated weather background and selected-hour state.
- Forecast display is based on the current local day, so an hour key of `27` means tomorrow at 03:00. The detail view includes wind speed, gusts, direction, cloud cover, humidity, precipitation, freezing level, waves, and pressure, with selectable units.
- Multiple selected models are combined locally into one forecast as an equal average.
- The location flow supports place search, device location, map points and saved locations, all by coordinates.
- Forecast models are tied to the active spot or coordinate rather than global settings. 
- The forecast grid supports frozen row and hour labels, per-metric source comparison, and model selection in the grid. Dashboard comparison uses the same per-metric expansion behavior for the selected hour.
- visionOS uses a native `App`/`WindowGroup` lifecycle, and the watchOS app uses its own local saved locations because its container is separate from the iPhone app.
- Release 1.1 moved from Windguru to Open-Meteo. The last Windguru-based version is kept in the `windguru-final` tag.

## License

Ventus is available under the MIT license. See [LICENSE](LICENSE). The license covers the Ventus software only; it doesn't cover weather data, forecasts or third-party trademarks.

## Data sources

Weather data by [Open-Meteo.com](https://open-meteo.com/), licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Open-Meteo serves numerical weather models from national weather services and other providers: NOAA NCEP (GFS), ECMWF (IFS and AIFS), DWD (ICON), Environment and Climate Change Canada (GEM), Météo-France, the UK Met Office and the Japan Meteorological Agency. Waves come from Open-Meteo's marine models. Ventus Mix is calculated by Ventus from those models.

Ventus is an independently developed application and is not affiliated with or endorsed by Open-Meteo or its forecast model providers.

## Last test fight build
Version 1.1.0 - Build 108 (Discontinued)

## Author

southfox — admin@ventus.ar
