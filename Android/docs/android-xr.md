# Android XR evaluation

Research for #109 (December 2026). Apple counterpart: `App/VentusVisionOS`.

## Where Android XR stands

- **Devices**: Samsung Galaxy XR is on sale; wired XR glasses are announced. The Android XR emulator is in the SDK, so testing needs no hardware.
- **SDK**: the Jetpack XR SDK libraries (SceneCore, ARCore for Jetpack XR, XR Runtime) are in beta. Jetpack Compose for XR is at `androidx.xr.compose:compose:1.0.0-beta02` (October 2026). It adds subspace composables: `SpatialPanel`, `Orbiter`, `SpatialRow`, `SpatialColumn`, `SpatialBox`.
- **Existing apps**: Android XR runs phone and large-screen apps as resizable 2D panels in Home Space, so Ventus already works there as it does on a tablet. Spatial features only appear after the app requests Full Space.
- **Display glasses** use a separate toolkit (Jetpack Compose Glimmer) and are out of scope.

## What Ventus gets today, with no code

The app opens as a panel. It uses the window-size layouts from #100 and the keyboard, mouse and resizing support from #110: the two-column dashboard when the panel is wide, plus right-click menus and shortcuts with a paired keyboard and mouse. Nothing blocks running on a headset.

## What a spatial version would add (like visionOS)

| Feature | Jetpack XR building block | Effort |
|---|---|---|
| Dashboard and grid side by side as two panels the user can resize and place | `Subspace` + `SpatialRow` with two `SpatialPanel`s | 2–3 days |
| Navigation (Dashboard, Grid, Graph, Overview, search) as a floating bar | `Orbiter` on the main panel | 1 day |
| Larger grid panel with more hours visible | separate `SpatialPanel` with its own size | 1 day |
| Switch between Home Space and Full Space | `LocalSpatialCapabilities`, `requestFullSpaceMode()` | 1 day |
| Weather environment (sky, wind) as an immersive background | SceneCore environments, 3D assets | 1–2 weeks, needs art |
| Map window | depends on the Android map (#83) | after #83 |

The layout work (the first four rows) is about **1–1.5 weeks**, including testing on the XR emulator. The code would sit behind `LocalSpatialCapabilities.current.isSpatialUiEnabled`, so phones and tablets are unaffected.

## Recommendation

1. **Now**: no XR-specific code. Keep the large-screen quality high (done in #100 and #110), and add Android XR to the Play device catalogue when the app is published (#260).
2. **Next**: when Compose for XR reaches 1.0 stable, build the spatial layout (two panels plus an orbiter, about 1–1.5 weeks) as a follow-up issue. This mirrors the visionOS app's multi-window layout.
3. **Later**: immersive weather environments only if there's demand. The install base is small and the art cost is high.

To test the current app, install an Android XR system image from the SDK Manager (several GB) and run the debug build as a Home Space panel.

## Sources

- https://developer.android.com/jetpack/androidx/releases/xr-compose
- https://developer.android.com/develop/xr/jetpack-xr-sdk/develop-ui
- https://android-developers.googleblog.com/2026/08/jetpack-xr-sdk-core-libraries-beta.html
- https://android-developers.googleblog.com/2026/06/what-is-new-android-xr.html
