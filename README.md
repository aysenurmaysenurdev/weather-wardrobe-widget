# Weather Wardrobe — Android Home Screen Widget

A storybook-style Android Home Screen widget that illustrates what to wear based on your local weather, drawn on a deep teal backdrop with big, colorful clothes hanging on a metallic silver rail — **no icons anywhere**.

## Direct APK Download

Install directly on Android 8.0+ (API 26+) from [`apk/WeatherWardrobe.apk`](apk/WeatherWardrobe.apk).

## Features

- **Storybook Canvas Clothes Rail (`StorybookRailRenderer`)**: Procedurally draws big, colorful, detailed clothes hanging on hangers and hooks from a 3D metallic silver rail on deep teal with continuous vertical closet panel seams and soft drop shadows (22 garments across rain, snow, cold, cool, mild, and hot sunny weather).
- **Responsive Widget Sizes (`1x1` up to `4x4` 1:1 Square)**:
  - **1x1 Tile**: Hero illustrated garment hanging on the silver rail + current feels-like temperature.
  - **Small (4x2 / 2x2)**: Headline, feels-like range, location, and the full clothes rail.
  - **Medium (4x3)**: Adds the `7AM – 2PM – 9PM` color-matched wear schedule bars.
  - **Large (4x4 1:1 Square)**: Full storybook layout with header, clothes rail, per-item schedule bars, and text-only white **"Too cold"** / **"Too warm"** tuning buttons.
- **Instant Comfort Tuning**: Tap **"Too cold"** or **"Too warm"** right on the Home Screen widget to shift personal comfort calibration (`±3°F` per tap, up to `±15°F`) and immediately update recommendations from the cached hourly forecast.
- **Live Local Weather (No API Key Needed)**: Uses Android `LocationManager` + `Geocoder` (plus manual city search fallback) with the free **Open-Meteo** API, including yesterday's baseline for `"Today, 6° colder"` comparisons.

## Building Locally

```bash
./gradlew testDebugUnitTest assembleDebug
```
