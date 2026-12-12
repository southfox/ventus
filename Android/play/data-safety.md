# Play Console answers (draft)

Draft for the store build of 1.2.0. Check each answer against the build you upload.

## Data safety

| Data type | Collected | Shared | Why | Notes |
|---|---|---|---|---|
| Approximate location | Yes | Yes, Open-Meteo | App functionality | Only when the user picks "Current location". Optional. Processed ephemerally. |
| Precise location | Yes | Yes, Open-Meteo | App functionality | Only if the user grants precise location. Optional. Processed ephemerally. |
| In-app search history | Yes | Yes, Open-Meteo | App functionality | The text typed in place search. Processed ephemerally. |
| Device or other IDs | Yes | No | App functionality | Firebase installation ID used by Remote Config. Only when the build includes `google-services.json`. |

- Encrypted in transit: Yes (HTTPS only).
- Users can request deletion: No account exists. Data on the device is removed by clearing app data or uninstalling.
- Not collected: personal info, financial info, health, messages, photos, audio, files, calendar, contacts, app activity other than search, web browsing, crash logs, diagnostics.
- Ads: No. Analytics: No. In-app purchases: No.

Sending coordinates and search text to Open-Meteo could also fall under Play's "user-initiated action" exception. "Shared" is the safer answer.

## Other declarations

- Privacy policy: https://ventus.ar/privacy/
- Website: https://ventus.ar
- Content rating (IARC): utility/weather app with no violence, sexual content, gambling, user-generated content, chat or location sharing with other users. Expected rating: Everyone / PEGI 3.
- Target audience: 13 and over. Not designed for children.
- Contains ads: No.
- App access: everything works without an account or login.
- Government, financial, health, news app: No.
