# Remote Config

Firebase project `ventus-52c5b`. Every parameter is optional: the apps ship with typed defaults, work offline, and ignore missing, invalid or out-of-range values. A user's own settings always win. Values are cached and apply on the next launch, except `minimum_version` and `message_banner`, which apply as soon as the fetch completes.

| Parameter | Type | Example | Default |
|---|---|---|---|
| `windguru_fine_tune` | JSON | contents of `WindguruFineTune.json` | bundled file; a remote value is used only when its `version` is newer |
| `minimum_version` | JSON | `{"android":"0.2","ios":"1.1"}` | none; older versions show "Update Ventus" |
| `message_banner` | JSON | `{"id":"wg-down","title":"Windguru is having problems","text":"Forecasts may arrive late.","link":"https://www.windguru.cz","severity":"warning","platforms":["android","ios"],"minVersion":"0.1","maxVersion":"1.1"}` | none |
| `windguru_api` | JSON | `{"baseUrl":"https://www.windguru.cz/","client":"wgapp","appVersion":"1.1.10"}` | as shown |
| `forecast_models` | JSON | `{"skip":["100"],"default":"3","hidden":[]}` | as shown |
| `features` | JSON | `{"ventusMix":true}` | as shown |
| `tuning` | JSON | `{"forecastFreshnessMinutes":30,"storedMaxAgeHours":24,"recentForecastsKept":20}` | as shown |
| `links` | JSON | `{"help":"https://www.windguru.cz/help.php","models":"https://www.windguru.cz/help.php?sec=models","playStore":"https://play.google.com/store/apps/details?id=org.forescoop.ventus","appStore":"https://apps.apple.com/app/id6799129931","website":"https://ventus-52c5b.web.app"}` | as shown |

Rules:
- `severity` is `info`, `warning` or `critical`; a banner needs a `title` or `text`. Leaving out `platforms` shows it on every platform.
- Versions are dotted numbers (`0.1`, `1.1.2`). Model ids are numeric strings. Links must be `https://`; `appStore` must be on `apps.apple.com`. `website` (the Ventus website, shown in About and Help on Apple and Android) must be `https://` without a user name or password; change it here when the site moves to its own domain (#284). The Wear OS app always shows the built-in address.
- The Apple apps read only `links.playStore` (it must be a `https://play.google.com/store/apps/…` link). Until it is set, they mention Android without a Google Play link; add it once the Play listing is live (#260).
- Ranges: freshness 5–240 minutes, stored max age 1–168 hours, recent forecasts kept 1–100.

Publishing the fine-tune: `python3 .github/scripts/windguru-fine-tune.py publish --input Sources/Ventus/Resources/WindguruFineTune.json` (requires `firebase login`; add `--print` to output the value for pasting in the console). The other parameters are edited in the Firebase console.

Android needs `Android/app/google-services.json` (not committed; `firebase apps:sdkconfig ANDROID 1:219210080593:android:b2b61c2ece80b461157370 --project ventus-52c5b -o Android/app/google-services.json`). Without it the app builds and runs on defaults.
