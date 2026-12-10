# Dashboard parity review

The [Android phone capture](android-phone.png) shows the dashboard with a live
forecast on the Android 35 emulator. Compare its structure with the iOS
[dashboard reference](https://github.com/forescoop/ventus/blob/main/AppStoreAssets/Screenshots/ventus-home-iphone-17-pro-max.png).
The screenshots use different locations, times, forecast data and themes, so
weather values and background colors should not be compared directly.

The Android dashboard includes the date/hour picker and configured hour step,
daylight and selected-day moon information, overview, wind and weather rows,
forecast insight, retry and a responsive two-column layout. Direction toggles
between the travel arrow and source degrees. Values that are unavailable are
shown as a dash rather than zero.

Key parity alignments with iOS:
- **Offline & Empty States**: `ForecastOfflineView` reproduces the visual aesthetic
  of iOS with sky-to-dunes gradient background, sun circle, floating wind graphic,
  pulsing connectivity icon, and prominent action buttons.
- **Thermal Label & Direct Unit Toggles**: Temperature uses `WeatherColorScale` for
  context-aware coloring and thermometer icons. Two-option units (temperature, precipitation,
  freezing level, wave height) toggle directly upon click matching iOS `ForecastUnitSelector`,
  while multi-option units (wind speed, pressure) open the full menu picker.
- **Location Header & Model Summary**: Location name features a pin icon with tap-to-search
  affordance and coordinate summary; model header features CPU icon, model switcher, and
  direct link to Windguru's model documentation.
- **Status & Updating Banners**: Live updates display an in-line progress banner with a stop/cancel
  control and non-destructive error banners rather than blanking the screen during refresh.
- **Weather Breakdown & Insight**: Cloud cover supports high/mid/low layer breakdown expansion,
  and the Overview card aligns with the iOS glass/rounded aesthetic and sparkles icon.
- **Localization**: Full strings parity across English, Spanish, German, French, and Portuguese.

Verification: unit tests, lint, and debug builds pass.

Known differences requiring follow-up:

- The model menu can switch among models returned in the currently loaded
  forecast; Android does not yet load the full iOS model catalog or provide
  the combined forecast and per-model comparison rows.
- The iOS map and saved-location workspace are not yet available on Android.
- Android uses Material controls and the current Android weather backgrounds;
  iOS uses its own themes and weather renderers.

The iOS reference is a repository screenshot; it is not a side-by-side capture
of the same live forecast. A matching-location comparison and full TalkBack
review should accompany further visual refinements.
