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
  <a href="https://github.com/southfox/ventus/actions/workflows/ios-pr.yml"><img src="https://github.com/southfox/ventus/actions/workflows/ios-pr.yml/badge.svg?event=pull_request" alt="PR checks"></a>
  <a href="https://github.com/southfox/ventus/actions/workflows/android-ci.yml"><img src="https://github.com/southfox/ventus/actions/workflows/android-ci.yml/badge.svg?branch=dev" alt="Android CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/southfox/ventus" alt="License"></a>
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
| Support | [ventus.ar/support](https://ventus.ar/support/) |
| Privacy policy | [ventus.ar/privacy](https://ventus.ar/privacy/) |

Ventus is a single universal purchase (`org.forescoop.iOSnowatch`): buying it once covers every platform as each one is released. Every merge to `dev` is built by Xcode Cloud, which uploads the builds to TestFlight with the same version and build number. Pull requests are tested and built on GitHub Actions.

Pushing a feature branch opens a pull request to `dev` automatically, with the template filled from the issue in the branch name (`190-…`), the commits and the changed files; later pushes refresh only the generated parts, and the Testing section is filled when the checks finish. Add `[no-pr]` to the commit message to skip it. Each push to a branch with an open pull request also comments `@codex review` on it, posted with `AUTO_PR_TOKEN` so Codex accepts the request; add `[no-review]` to the commit message to skip that. A pull request where Codex has left a comment or review is never merged automatically; merge it by hand once the feedback is handled. The TestFlight notes of each build use only the pull request's Summary and Release notes. When GitHub has no macOS runner available, the failed jobs are retried automatically up to 3 times (after 5, 10 and 15 minutes); real build or test failures are never retried.

### Approving with a comment

GitHub doesn't let the repository owner approve their own pull requests. Instead, the owner comments exactly `/approve` (or 👍) on the pull request: the **Approve by comment** workflow approves it as `github-actions[bot]`, reacts 👍 to the comment, and merges it once every check passes. Comments from anyone else are ignored. It needs **Settings → Actions → General → "Allow GitHub Actions to create and approve pull requests"** turned on (it is for this repository); without it the workflow fails with a message saying so. Pull requests into `master` are merged automatically only after this approval of their latest commit (a new push needs a new `/approve`; approvals from anyone else don't count), with every check green, no changes requested and no conflicts; Codex isn't required there, since each change already passed it on its way into `dev`.

## Codex pull request reviews

Codex can review changes across this entire repository: Apple apps and packages,
Android, the website, and CI. Repository-specific review rules live in
[AGENTS.md](AGENTS.md).

Enable reviews for `southfox/ventus` in
[Codex code review settings](https://chatgpt.com/settings/code-review): select the
repository and turn on **Automatic review** under **Review code**. Under
**Personal preferences**, enable **Automatic review** and choose the desired
**Review trigger** for your pull requests. These account settings are configured
outside the repository; adding `AGENTS.md` does not enable reviews by itself.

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
| Android phone / tablet | Android 8.0 (API 26) | Kotlin and Jetpack Compose app: dashboard, forecast grid and graph, location picker, favorites, Glance home-screen widgets; still loads from Windguru until [#332](https://github.com/southfox/ventus/issues/332) | Google Play (1.1); see [Android/](Android/README.md) |
| Wear OS | Wear OS 3 (API 30) | Standalone watch app, tile and complications; uses the phone's Windguru account | Google Play (1.1) |

Release 1.1 ships on iPhone, iPad, Mac, Apple Watch, Android phones and tablets, and Wear OS, plus the iPhone App Clip, which opens a city's forecast from a `ventus.ar/forecast/<city>` link without installing the app. Apple TV, Vision Pro and Android TV are kept in the code but aren't part of 1.1.

`VentusIOS` is the iOS app target. `VentusWatchOnly` is the watchOS app, embedded in and companion to `VentusIOS`.

## Add the framework

Add this repository in Xcode's **Package Dependencies** UI, or declare it in a package manifest:

```swift
.package(url: "https://github.com/southfox/ventus.git", from: "0.1.0")
```

Add the `Ventus` product to your target, then import it:

```swift
import Ventus
```

The package container is named `VentusPackage`; its public library product and module are both named `Ventus`.

## Run the app

Open [App/Ventus.xcodeproj](App/Ventus.xcodeproj) in Xcode. It resolves the local Swift package directly and contains shared schemes for iOS, macOS, tvOS, visionOS, and watchOS.

To exercise the framework and its bundled fixtures from the command line:

```sh
swift test
```

## Forecast data and privacy

Ventus has no accounts. Forecasts come from Open-Meteo's free API, which needs no key: `api.open-meteo.com` for the weather models, `marine-api.open-meteo.com` for waves and `geocoding-api.open-meteo.com` for place search. Forecast requests send only the coordinates (rounded to four decimals), the chosen models and the variables; place search sends the text typed and the app's language. Nothing identifies the user.

The dashboard starts at Bariloche when nothing is selected. It remembers the active place, saved map locations, the models chosen for each place and the units. Model lists come from a fixed catalog (`OpenMeteoModel.catalog`, IDs 9001–9008), with GFS, ECMWF IFS, ICON and GEM selected by default.

The dashboard and grid can blend selected models into one local forecast (**Forecast models**). Every model counts the same. When more than one model is selected, the comparison controls reveal the original source values per metric.

Updating from 1.0 migrates saved Windguru locations to coordinates where possible, clears forecasts cached from Windguru, and removes the stored Windguru password from the Keychain. Locations saved only by a Windguru spot number ask to be searched again.

## Architecture

The app targets depend on `ForecastProviding`, rather than on the network implementation directly. `OpenMeteoForecastService` uses `URLSession` to fetch forecasts, waves and places, and `OpenMeteoForecastTranslator` maps the responses into the shared forecast domain (`SpotForecast`, one forecast per model). `OpenMeteoSpotLoader` turns a saved place, map point or city link into coordinates and blends the models for the widgets, watch, App Clip, alerts and Siri. Tests inject stub providers.

The [PlantUML source](docs/architecture.puml) is the canonical diagram. Regenerate `docs/architecture.png` with PlantUML after changing it:

```sh
plantuml -tpng docs/architecture.puml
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
