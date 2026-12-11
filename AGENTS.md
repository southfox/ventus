# Ventus

This repository contains the Swift/SwiftUI Apple apps and packages (`App/`,
`Sources/`, `Tests/`), the Kotlin/Jetpack Compose Android app (`Android/`: `:core` with the
provider contract, one module per provider such as `:openmeteo`, and `store`/`dev`
flavors of `:app` and `:wear`),
the Firebase Hosting website (`Website/`), and shared automation (`.github/`).
The forecast core and views live in `forescoop/ventus-core`, and each forecast
provider in its own repo (`forescoop/ventus-openmeteo`, public;
`forescoop/ventus-windguru`, private). `App/Ventus.xcodeproj` is the App Store
app with public providers only; `App/VentusDev/VentusDev.xcodeproj` is Ventus
Dev, which also links private providers and registers them under `VENTUS_DEV`.

## Code Review Rules

Review the full pull request across all affected platforms, including Android
and the website. Trace changes into their callers and shared data contracts.
Report actionable bugs introduced by the change, with a concrete failure
scenario and the smallest relevant line range. Prioritize correctness, data
loss, security, and user-visible regressions; leave formatting and lint to CI.

### Forecasts and accounts

- Preserve forecast units, timestamps, missing-value handling, and circular
  wind-direction averaging. Check Swift and Kotlin consumers when a shared
  forecast resource or API contract changes; platform-specific UI changes do
  not require matching implementations.
- Keep cached forecasts, selected models, favorites, and asynchronous responses
  scoped to the active account and location. Flag changes that can display a
  previous account's or location's data after switching or signing out.
- Keep passwords, session credentials, and binding tokens out of logs,
  analytics, and public resources. Preserve the website's local-only demo login
  behavior and validate redirect destinations when changing account links.

### Platform and delivery behavior

- Check persistence compatibility, widget/app data sharing, background work,
  and platform API availability when Apple or Android changes touch them.
  An intentional data reset or minimum-OS change should be explicit in the PR.
- Check website routes, Firebase Hosting configuration, and universal/App Clip
  links together when changing URLs or domain associations.
- Flag any change that makes `App/Ventus.xcodeproj` reference a private repo
  or register a private provider, or that defines `VENTUS_DEV` outside
  `VentusDev.xcodeproj`.
- For CI changes, check PR event coverage, token permissions, fork behavior,
  and failure propagation. Flag paths that expose secrets to untrusted code,
  publish from an unintended branch, or allow auto-merge after failed checks.
