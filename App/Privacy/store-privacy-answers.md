# Store privacy answers for Ventus 1.1

Draft for #287, updated for the move to Open-Meteo (#335) on December 8, 2026. Confirm each answer in App Store Connect and the Play Console. The Google Play answers assume Android has moved to Open-Meteo (#332), which is required before its release.

## What leaves the device

| Data | Platforms | Sent to | Why | Optional |
| --- | --- | --- | --- | --- |
| Random install ID (`ventus.analytics.deviceIdentifier`) | iPhone, iPad, Mac, Apple Watch | Firebase Analytics, Crashlytics | Analytics, crash reports | No |
| Screen and feature events, city and saved-location IDs, unit and theme choices | iPhone, iPad, Mac | Firebase Analytics | Analytics | No |
| Crash reports and diagnostic logs | iPhone, iPad, Mac, Apple Watch | Crashlytics | App functionality | No |
| Firebase installation ID | iPhone, iPad, Mac (Remote Config), Android | Firebase Remote Config | Download app settings | No |
| Device coordinates | All, when the user picks Current location | Open-Meteo | Forecast for the current location | Yes |
| Coordinates of places and map points the user picks | All | Open-Meteo | Load the forecast and waves | No |
| Text typed in place search, and the app's language | All | Open-Meteo | Find places | Yes |

Nothing is used for tracking or advertising, and nothing is sold. No data reaches a server run by Ventus. Ventus has no accounts and stores no credentials; updating from 1.0 deletes the Windguru password it kept in the Keychain. Open-Meteo requests carry only coordinates rounded to four decimals, model names and weather variables, with no identifier. Analytics events never include coordinates: a map point is logged as `coordinate`. Android has no analytics or crash reporting: its analytics logger only writes to the debug log.

## App Store Connect (iOS and macOS app privacy)

Tracking: **No**.

| Category | Type | Linked to you | Purposes |
| --- | --- | --- | --- |
| Identifiers | Device ID | Yes | Analytics, App Functionality |
| Usage Data | Product Interaction | Yes | Analytics |
| Diagnostics | Crash Data | Yes | App Functionality |
| Diagnostics | Other Diagnostic Data | Yes | App Functionality |
| Location | Precise Location | No | App Functionality |

Device ID, Product Interaction and the diagnostics are linked because the apps attach a persistent install ID to every analytics event and crash report, and Apple counts linkage through a device. Precise Location is still declared because the chosen coordinates go to Open-Meteo, a third party that may keep request logs beyond the request. It is no longer linked: the request carries no account or identifier, and the coordinates never reach analytics. User ID is no longer collected, since there are no accounts.

The app privacy manifests in `App/Privacy` declare data by target, plus the `UserDefaults` reasons CA92.1 and 1C8F.1. The widget extensions and the App Clip declare no collected data: they send only coordinates to Open-Meteo, without telemetry. The Apple Watch app declares its install ID and diagnostics; it sends the coordinates of saved places, never the watch's own location.

## Google Play Data safety (phone and Wear OS)

- Does the app collect or share any required user data types? **Yes**
- Is all collected data encrypted in transit? **Yes** (HTTPS to Open-Meteo and Firebase)
- Do you provide a way for users to request that their data is deleted? **Yes**: everything is stored on the device, and uninstalling removes it. Ventus keeps no server-side copy.

| Data type | Collected | Shared | Optional | Purpose |
| --- | --- | --- | --- | --- |
| Location → Precise location | Yes | No (sent to Open-Meteo at the user's request) | Yes | App functionality |
| Device or other IDs (Firebase installation ID) | Yes | No | No | App functionality |

Not collected: name, email, user IDs, contacts, photos, messages, financial data, health data, app activity, crash logs, web browsing.

Ads: **No ads**. Target audience: not designed for children. Content rating: weather tool with no user-generated content.
