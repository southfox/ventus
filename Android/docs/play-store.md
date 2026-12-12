# Google Play release

Android phone/tablet and Wear OS ship as version `1.0.0`, independently of
Apple's `1.2.0`. The package is `org.forescoop.ventus`; phone/tablet require
Android 8.0 (API 26) or later and Wear OS requires API 30 or later. Both target
API 36 and compile against API 37.

## Forecast data and privacy

The Android app requests weather forecasts, marine forecasts and place search
directly from Open-Meteo. It currently uses the public endpoints in
`OpenMeteoTranslator.kt` without an API key. The app credits Open-Meteo and the
forecast model providers; API data are offered under [CC BY 4.0](https://open-meteo.com/en/license).

Data licensing does not itself authorize use of an API endpoint. As checked for
this release preparation, Open-Meteo's free API is for non-commercial use; its
commercial plans provide a commercial-use licence and a customer endpoint. Review
the current [terms](https://open-meteo.com/en/terms) and [pricing](https://open-meteo.com/en/pricing),
and confirm that Ventus's distribution and request volume are authorized before
public release. Record the provider decision and Android-specific sign-off in
[#336](https://github.com/forescoop/ventus/issues/336) and [#365](https://github.com/forescoop/ventus/issues/365).
Do not ship a reusable provider key in the Android app.

The [Ventus privacy policy](https://ventus.ar/privacy/) describes the Android
data flows. Forecast coordinates (including a current location only when the
user chooses it) and place-search text are sent to Open-Meteo. Saved locations,
preferences and recent forecasts are stored on-device. Android has no account,
analytics or advertising service; Firebase Remote Config may process a Firebase
installation identifier when `google-services.json` is configured. Verify the
Play Data safety answers against the exact release bundle and enabled Firebase
configuration before submission.

## Build, signing and version codes

- Release builds enable R8 minification and resource shrinking.
- Release signing uses the upload key at `ANDROID_KEYSTORE_PATH` and the
  `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and
  `ANDROID_KEY_PASSWORD` environment variables. A local release build falls back
  to the debug key when no upload key is configured; never upload that bundle.
- The Android Release workflow checks the signing and Play service-account
  secrets before building. Verify the phone and Wear AAB signatures against the
  Play upload certificate before the first public rollout.
- CI assigns the phone app version code `1000 + 2 * GITHUB_RUN_NUMBER` and the
  Wear OS app the next odd number. Local builds default to 19 and 20; those are
  for local installs, not Play uploads. Set `ANDROID_VERSION_CODE` to override
  them.
- `GOOGLE_SERVICES_JSON_BASE64` is optional. Without it, the build runs without
  Firebase Remote Config and prints a workflow warning.

The manual **Android release** workflow runs Android CI, builds signed AABs and
uploads them to the selected phone and Wear OS tracks. First merge the reviewed
release-preparation PR into `dev`. Then tag the approved RC snapshot on `dev` as
`android-v1.0.0-rc.N` and dispatch the production submission from that tag; the
workflow refuses any other ref. After Google approves the release, merge that same
snapshot to `master` and tag it `android-v1.0.0`. The prefix keeps these tags apart
from Apple's `vX.Y.Z` tags. Tag ventus-core and ventus-openmeteo at the commits
pinned in `Android/dependencies.properties` too. See
[#260](https://github.com/forescoop/ventus/issues/260) and
[#365](https://github.com/forescoop/ventus/issues/365).

## Play Console setup and checks

1. Create the Play app with package `org.forescoop.ventus` and enable Play App
   Signing.
2. Create an upload key and keep it outside the repository. Register its
   certificate with Play App Signing.
3. Create a Play Developer API service account and grant it release access to
   this app. Store its JSON as `PLAY_SERVICE_ACCOUNT_JSON`.
4. Add `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
   `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` and `PLAY_SERVICE_ACCOUNT_JSON`
   as repository secrets. Add `GOOGLE_SERVICES_JSON_BASE64` only if this release
   should use Firebase Remote Config.
5. The Play Developer API may require an initial manual upload. Run the workflow
   with status `draft`, then upload the phone AAB to the phone internal track.
   If Wear OS distribution is enabled, configure the Wear OS form factor and
   upload its first AAB to the Wear OS internal track. Later runs can upload to
   the matching tracks (`internal` and `wear:internal`, for example).
6. Verify the Play Console account's current testing eligibility. Personal
   developer accounts created after November 13, 2023 require a closed test with
   at least 12 opted-in testers continuously for 14 days before applying for
   production access; confirm the account-specific state in Play Console and the
   [official requirements](https://support.google.com/googleplay/android-developer/answer/14151465).
7. Recheck the [current target API requirement](https://developer.android.com/google/play/requirements/target-sdk)
   at submission time. The phone and Wear builds currently target API 36.

Complete Play's privacy and Data safety forms, content rating, target-audience
and ads declarations, and reviewer access. Set the privacy policy and website
to `https://ventus.ar/privacy/` and `https://ventus.ar`. Store assets are in
`Android/play/listings/`; prepare the feature graphic, phone/tablet screenshots
and Wear OS screenshots in Play Console.

Before production, record the candidate SHA, CI/security results, signed AAB
version codes, upload-certificate checks, and phone/tablet/watch install and
upgrade results. Follow the Open-Meteo, migration, link, accessibility, offline
and regression checklist in [#365](https://github.com/forescoop/ventus/issues/365).
