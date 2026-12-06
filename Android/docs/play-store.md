# Google Play release

Package `org.forescoop.ventus`, `versionName` 1.1.0 (same as the iOS release), target API 36, compiled against API 37.

## What the repository does

- **Release build**: R8 minification and resource shrinking (`app/proguard-rules.pro` and `wear/proguard-rules.pro` keep the Gson models and the view model constructors). Request logging is off in release builds, and debug logs mask Windguru usernames and passwords.
- **Signing**: `app/build.gradle.kts` signs release builds with the upload key from `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Without them, a local release build is signed with the debug key so it can be installed and tested; Play rejects such a bundle.
- **Version code**: `ANDROID_VERSION_CODE` (CI uses 1000 + twice the workflow run number, an even number) for the phone app and one more (odd) for the Wear OS app. Each run reserves two codes, so no run reuses a code from an earlier one; local builds use 19 and 20.
- **Credentials**: the Windguru password is encrypted with an Android Keystore key (AES-GCM) and excluded from cloud backup and device transfer.
- **Workflow**: *Android release* (`.github/workflows/android-release.yml`, run by hand) runs the Android checks, builds the phone and Wear OS bundles and uploads each with its mapping file: the phone app to the chosen track (internal by default) and the Wear OS app to the matching Wear OS track (`wear:internal`, `wear:production`, …). Untick *Also build and upload the Wear OS app* to release only the phone app. The bundle and mapping are also kept as a workflow artifact.
- **Store listing**: title, short and full description in en-US, de-DE, es-ES, fr-FR and pt-BR in `Android/play/listings/`.
- **Privacy policy**: https://ventus-52c5b.web.app/privacy/ (covers the Android app).

## One-time setup (Play Console and GitHub)

1. Create the app in the Play Console with package `org.forescoop.ventus`, default language English (United States), app, free. Enrol in Play App Signing.
2. Create the upload key locally and keep it out of the repository:
   ```sh
   keytool -genkeypair -v -keystore ventus-upload.jks -alias ventus-upload -keyalg RSA -keysize 4096 -validity 10000
   base64 -i ventus-upload.jks | pbcopy
   ```
3. In Google Cloud, create a service account for the Play Developer API, download its JSON key, and invite it in Play Console → Users and permissions with release rights for this app.
4. Add the repository secrets:
   | Secret | Value |
   |---|---|
   | `ANDROID_KEYSTORE_BASE64` | base64 of `ventus-upload.jks` |
   | `ANDROID_KEYSTORE_PASSWORD` | keystore password |
   | `ANDROID_KEY_ALIAS` | `ventus-upload` |
   | `ANDROID_KEY_PASSWORD` | key password |
   | `PLAY_SERVICE_ACCOUNT_JSON` | service account JSON key |
   | `GOOGLE_SERVICES_JSON_BASE64` | base64 of `Android/app/google-services.json` (optional, enables Remote Config) |
5. The Play Developer API only accepts uploads after the first bundle has been uploaded by hand: run *Android release* once with status `draft`, download the `.aab` from the run's artifacts, and upload it in Play Console → Testing → Internal testing. Later runs upload automatically.
6. Wear OS: in Play Console → Test and release → Advanced settings → Form factors, add **Wear OS**, then upload the first `wear-release.aab` by hand to the Wear OS internal testing track. Until then, run the workflow without the Wear OS option, or the Wear OS upload step fails after the phone app is uploaded.

## Play Console forms

- **Store listing**: paste the texts from `Android/play/listings/`; icon 512×512 (`Website/public/icon-512.png`), feature graphic 1024×500, phone screenshots (at least 2) and 7- and 10-inch tablet screenshots. For Wear OS, add at least one square 384×384 watch screenshot of the app (not a watch face) and opt in to Wear OS distribution.
- **Privacy policy**: https://ventus-52c5b.web.app/privacy/
- **Store settings → Store listing contact details → Website**: https://ventus-52c5b.web.app (the custom domain once #284 is live)
- **Data safety**:
  - Location: approximate location, collected only when the user taps *Current location*, sent to Windguru to find nearby forecasts, not shared for other purposes, optional.
  - Account: Windguru username and password, optional, sent to Windguru to sign in, stored encrypted on the device.
  - App info and performance / device IDs: Firebase Remote Config uses a Firebase installation ID to deliver settings.
  - Data is encrypted in transit; users can delete their data by signing out or uninstalling.
- **Ads**: no ads. **Content rating**: questionnaire (utility, no user-generated content). **Target audience**: 18+ (or 13+), not designed for children. **News app**: no. **Government app**: no.
- **Testing**: new personal developer accounts need a closed test with at least 12 testers opted in for 14 days before production access.

## Before the public release

- Confirm with Windguru that the `wgapp` client and the forecast and login endpoints may be used by a public app, and keep the "Forecast data by Windguru" attribution in the listing and the app.
- Test the minified release on a phone and a tablet: forecasts, search, favorites, widgets, sign-in and Remote Config.
- Test the minified Wear OS release on a watch: forecast, spots, settings, tile, complications, and the account from a paired phone.
