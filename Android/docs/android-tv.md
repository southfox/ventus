# Android TV

Ventus runs on Android TV and Google TV (#108): D-pad focus, remote keys for
the hours, TV-safe margins and a home-screen banner. TV is hidden for the 1.1
release (#277), the same way tvOS is hidden on Apple (#195). The code stays in
the app; only the manifest entries that make the launcher and Google Play offer
the app on TV were removed.

## Turning TV back on

In `app/src/main/AndroidManifest.xml`:

1. Declare the leanback feature as optional, next to the other `uses-feature`
   entries:

   ```xml
   <uses-feature
       android:name="android.software.leanback"
       android:required="false" />
   ```

2. Add the banner to `<application>`:

   ```xml
   android:banner="@drawable/tv_banner"
   ```

3. Add the TV launcher category to the `MainActivity` intent filter:

   ```xml
   <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
   ```

4. Remove `app/src/main/res/raw/keep_tv.xml`, which only keeps the unused
   banner in the build while TV is off.

Then opt in to the Android TV form factor in the Play Console (Release →
Advanced settings → Form factors) and add TV screenshots to the listing.

## What stays in the code

- `MainActivity`: 48×27 dp overscan padding when `FEATURE_LEANBACK` is present
- `ui/theme/Theme.kt`: stronger focus highlight on TV
- `ui/common/DpadScroll.kt`: D-pad scrolling for the tutorial and help
- `ui/common/KeyboardShortcuts.kt`: remote keys (fast-forward, rewind, channel
  up/down, search)
