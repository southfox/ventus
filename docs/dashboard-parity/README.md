# Dashboard parity review

The [Android phone capture](android-phone.png) shows the dashboard with a live
forecast on the Android 35 emulator. Compare its structure with the iOS
[dashboard reference](https://github.com/southfox/ventus/blob/main/AppStoreAssets/Screenshots/ventus-home-iphone-17-pro-max.png).
The screenshots use different locations, times, forecast data and themes, so
weather values and background colors should not be compared directly.

The Android dashboard includes the date/hour picker and configured hour step,
daylight and selected-day moon information, overview, wind and weather rows,
forecast insight, retry and a responsive two-column layout. Direction toggles
between the travel arrow and source degrees. Values that are unavailable are
shown as a dash rather than zero.

Verification: unit tests, lint, a debug build and three Android 15 emulator UI
tests passed. On the emulator, the three-hour navigation advanced the displayed
forecast, the offline state offered retry and search, retry recovered after
connectivity returned, and the wide layout displayed two columns.

Known differences requiring follow-up:

- The model menu can switch among models returned in the currently loaded
  forecast; Android does not yet load the full iOS model catalog or provide
  Ventus Mix and per-model comparison rows.
- The iOS map and saved-location workspace are not yet available on Android.
- Android uses Material controls and the current Android weather backgrounds;
  iOS uses its own themes and weather renderers.
- Android uses Material dropdowns for unit selection in place of the iOS picker.

The iOS reference is a repository screenshot; it is not a side-by-side capture
of the same live forecast. A matching-location comparison and full TalkBack
review should accompany further visual refinements.
