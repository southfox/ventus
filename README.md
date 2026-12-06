<p align="center">
  <img src="docs/ventus-icon.png" width="128" height="128" alt="Ventus app icon">
</p>

<h1 align="center">Ventus</h1>

<p align="center">
  Wind and weather forecasts powered by Windguru, for every Apple device.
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
  <a href="https://ventus-52c5b.web.app"><img src="https://img.shields.io/badge/website-ventus--52c5b.web.app-orange" alt="Website"></a>
</p>

Ventus is a SwiftUI weather-forecast app powered by Windguru. Its shared `Ventus` Swift package provides the forecast client, typed domain models, unit conversions, persistence helpers, and reusable views used by the Apple-platform app targets.

![Ventus architecture](docs/architecture.png)

The editable source for this diagram is [docs/architecture.puml](docs/architecture.puml).

## Highlights

- Live Windguru public and PRO forecasts, spot search, favorites, model metadata, and authenticated exact-coordinate forecasts.
- SwiftUI dashboards and a Windguru-inspired forecast grid for iPhone, iPad, Mac and Apple Watch.
- Forecast-model multi-selection combined locally into one forecast with Windguru's default fine-tune, including circular wind-direction averaging and per-model source comparisons.
- Explicit units for wind, temperature, precipitation, freezing level, and sea-level pressure.
- A weather-aware native SwiftUI animated background shared by the dashboard and forecast grid, including wind, clouds, rain, snow, and atmospheric effects.
- Saved map locations, public Windguru spots, and account favorites, with location-aware model availability.
- Fixture-backed mock service for SwiftUI previews and tests that do not make network requests.

## Download

| Where | Link |
| --- | --- |
| App Store (iPhone, iPad, Mac and Apple Watch) | [Ventus Forecast](https://apps.apple.com/app/id6799129931) |
| Website | [ventus-52c5b.web.app](https://ventus-52c5b.web.app) |
| Support | [ventus-52c5b.web.app/support](https://ventus-52c5b.web.app/support/) |
| Privacy policy | [ventus-52c5b.web.app/privacy](https://ventus-52c5b.web.app/privacy/) |

Ventus is a single universal purchase (`org.forescoop.iOSnowatch`): buying it once covers every platform as each one is released. Every merge to `dev` is built by Xcode Cloud, which uploads the builds to TestFlight with the same version and build number. Pull requests are tested and built on GitHub Actions.

Pushing a feature branch opens a pull request to `dev` automatically, with the template filled from the issue in the branch name (`190-…`), the commits and the changed files; later pushes refresh only the generated parts, and the Testing section is filled when the checks finish. Add `[no-pr]` to the commit message to skip it. Each push to a branch with an open pull request also comments `@codex review` on it, posted with `AUTO_PR_TOKEN` so Codex accepts the request; add `[no-review]` to the commit message to skip that. A pull request where Codex has left a comment or review is never merged automatically; merge it by hand once the feedback is handled. The TestFlight notes of each build use only the pull request's Summary and Release notes. When GitHub has no macOS runner available, the failed jobs are retried automatically up to 3 times (after 5, 10 and 15 minutes); real build or test failures are never retried.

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
| iPhone / iPad | iOS / iPadOS 26.0 | Dashboard and Windguru-style forecast grid, spot/map picker, favorites, saved locations, model comparison, Windguru sign-in | App Store |
| Widgets | iOS / iPadOS 26.0 | Home Screen and Lock Screen forecast widgets | App Store |
| App Clip | iOS 26.0 | A spot's current conditions and next hours from a `ventus.ar/forecast/<spot>` link, with a button to get the full app | App Store (1.1) |
| Apple Watch | watchOS 26.0 | Compact forecast and local spot selector; ships inside the iPhone app | App Store (1.1) |
| Mac | macOS 26.0 | Wide dashboard, saved-location map workspace, desktop and Notification Center widgets | App Store (1.1) |
| Android phone / tablet | Android 8.0 (API 26) | Kotlin and Jetpack Compose app: dashboard, forecast grid and graph, location picker, favorites, Glance home-screen widgets | Google Play (1.1); see [Android/](Android/README.md) |
| Wear OS | Wear OS 3 (API 30) | Standalone watch app, tile and complications; uses the phone's Windguru account | Google Play (1.1) |

Release 1.1 ships on iPhone, iPad, Mac, Apple Watch, Android phones and tablets, and Wear OS, plus the iPhone App Clip, which opens a spot's forecast from a `ventus.ar/forecast/<spot>` link without installing the app. Apple TV, Vision Pro and Android TV are kept in the code but aren't part of 1.1.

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

## Forecast data, accounts, and privacy

The dashboard starts with Windguru's live public forecast service and defaults to spot `64141` when no account preference is available. It remembers the active spot and saved map locations. A signed-in user's first Windguru favorite becomes the initial spot when available. The username is stored with app preferences; the password remains only in Keychain.

Public users can load Windguru spots and use the device's current location to resolve a public spot. Windguru PRO enables exact latitude/longitude forecasts and additional models where Windguru makes them available. Model lists are scoped to the active spot or coordinate and are refreshed when the location or account session changes.

The dashboard and grid can blend selected models into one local forecast (**Forecast models**). When more than one model is selected, the comparison controls reveal the original source values per metric. PRO response fields are normalized so integer and decimal values render consistently for wind speed, wind direction, and freezing level.

For offline previews and tests, inject `ForecastWindguruMockup`; it reads JSON fixtures from `Sources/Ventus/Resources` through `Bundle.module`.

## Architecture

The app targets depend on `ForecastWindguruProtocol`, rather than on the network implementation directly. `ForecastWindguruService` uses `URLSession` to map public and PRO Windguru responses into the shared forecast domain. `ForecastWindguruMockup` implements the same protocol with bundled fixtures.

The [PlantUML source](docs/architecture.puml) is the canonical diagram. Regenerate `docs/architecture.png` with PlantUML after changing it:

```sh
plantuml -tpng docs/architecture.puml
```

## Migration notes

The former standalone migration log is maintained here.

- The internal library was migrated to the root Swift package, with resources processed by Swift Package Manager and loaded through `Bundle.module`. Legacy dependency-manager configuration, generated workspace metadata, framework references, and build phases were removed.
- Every package and app target has a 26.0 deployment target. The Xcode project links the local `Ventus` product directly for iOS, watchOS, macOS, tvOS, and visionOS.
- UIKit view controllers and the main storyboard were removed in favor of SwiftUI app lifecycles across the app targets.
- The SwiftUI `ForecastDashboardView` provides the adaptive dashboard, while `WindguruForecastGridView` provides the dense horizontal forecast grid. Both share the animated weather background and selected-hour state.
- Forecast display is based on the current local day, so an hour key of `27` means tomorrow at 03:00. The detail view includes wind speed, gusts, direction, cloud cover, humidity, precipitation, freezing level, waves, and pressure, with selectable units.
- The available models are discovered for the active spot or coordinate. Multiple selected models are combined locally into one forecast; Windguru's metadata-only `WG` mix is not used.
- The location flow supports public search, device/map selection, favorites, saved locations, and the Windguru PRO exact-coordinate path. Search-derived saved locations retain their resolved spot ID.
- Forecast models are tied to the active spot or coordinate rather than global settings. Signing in or out clears session-scoped model and location state before reloading the forecast.
- The forecast grid supports frozen row and hour labels, per-metric source comparison, and model selection in the grid. Dashboard comparison uses the same per-metric expansion behavior for the selected hour.
- visionOS uses a native `App`/`WindowGroup` lifecycle, and the watchOS app uses its own local saved locations because its container is separate from the iPhone app.

## License

Ventus is available under the MIT license. See [LICENSE](LICENSE). The license covers the Ventus software only; it doesn't cover weather data, forecasts or third-party trademarks.

## Data sources

Forecasts, spots and models are provided by [Windguru](https://www.windguru.cz/), which compiles numerical weather models from national weather services and other providers. Ventus is an independently developed application and is not affiliated with or endorsed by Windguru or its forecast model providers.

## Author

southfox — javier.fuchs@gmail.com
