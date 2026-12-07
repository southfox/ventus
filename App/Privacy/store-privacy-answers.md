# Store privacy answers for Ventus 1.1

Draft for #287. Based on the code on `dev` on December 7, 2026. Confirms each answer in App Store Connect and the Play Console.

## What leaves the device

| Data | Platforms | Sent to | Why | Optional |
| --- | --- | --- | --- | --- |
| Random install ID (`ventus.analytics.deviceIdentifier`) | iPhone, iPad, Mac, Apple Watch | Firebase Analytics, Crashlytics | Analytics, crash reports | No |
| Screen and feature events, spot IDs, unit and theme choices | iPhone, iPad, Mac | Firebase Analytics | Analytics | No |
| Crash reports and diagnostic logs | iPhone, iPad, Mac, Apple Watch | Crashlytics | App functionality | No |
| Firebase installation ID | iPhone, iPad, Mac (Remote Config), Android | Firebase Remote Config | Download app settings and forecast tuning | No |
| Device coordinates | All, when the user picks Current location | Windguru | Forecast for the current location | Yes |
| Windguru username and password | All, when the user signs in | Windguru only | Sign in to the user's own Windguru account | Yes |
| Spot IDs and map coordinates the user picks | All | Windguru | Load the forecast | No |

Nothing is used for tracking or advertising, and nothing is sold. No data reaches a server run by Ventus. Credentials stay in the Keychain on Apple devices and in encrypted storage on Android, and are only sent to Windguru. Android has no analytics or crash reporting: its analytics logger only writes to the debug log.

## App Store Connect (iOS and macOS app privacy)

Tracking: **No**.

| Category | Type | Linked to you | Purposes |
| --- | --- | --- | --- |
| Identifiers | Device ID | Yes | Analytics, App Functionality |
| Usage Data | Product Interaction | Yes | Analytics |
| Diagnostics | Crash Data | Yes | App Functionality |
| Diagnostics | Other Diagnostic Data | Yes | App Functionality |
| Location | Precise Location | No | App Functionality |
| Identifiers | User ID | Yes | App Functionality |

Device ID, Product Interaction and the diagnostics are linked because the apps attach a persistent install ID to every analytics event and crash report, and Apple counts linkage through a device. Precise Location is sent to Windguru without an identifier. Precise Location and User ID cover the coordinates and the Windguru username sent to Windguru. Apple counts data a third party can keep beyond the request, so the owner chose to declare them (December 7, 2026). The Apple Watch app sends the synced Windguru account but never its location.

The privacy manifests in `App/Privacy` declare the table above plus the `UserDefaults` reasons CA92.1 and 1C8F.1.

## Google Play Data safety (phone and Wear OS)

- Does the app collect or share any required user data types? **Yes**
- Is all collected data encrypted in transit? **Yes** (HTTPS to Windguru and Firebase)
- Do you provide a way for users to request that their data is deleted? **Yes**: everything is stored on the device; signing out removes the credentials, and uninstalling removes the rest. Ventus keeps no server-side copy.

| Data type | Collected | Shared | Optional | Purpose |
| --- | --- | --- | --- | --- |
| Location → Precise location | Yes | No (sent to Windguru at the user's request) | Yes | App functionality |
| Personal info → User IDs (Windguru username) | Yes | No (sent to Windguru at the user's request) | Yes | App functionality, Account management |
| Device or other IDs (Firebase installation ID) | Yes | No | No | App functionality |

Not collected: name, email, contacts, photos, messages, financial data, health data, app activity, crash logs, web browsing.

Ads: **No ads**. Target audience: not designed for children. Content rating: weather tool with no user-generated content.
