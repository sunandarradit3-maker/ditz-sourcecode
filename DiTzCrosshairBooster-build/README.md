# DiTz Crosshair Booster

This folder contains the compressed Android project as base64 text split into numbered parts. The GitHub Actions workflow at `.github/workflows/ditz-crosshair-booster.yml` joins these parts, validates the gzip/tar archive, and compiles a debug APK.

## Build output
After the workflow completes, open the Actions run and download the artifact named `ditz-crosshair-booster-debug-apk`. The source archive is also attached as `ditz-crosshair-booster-source`.

## Local extraction
From the repository root:
```bash
cat DiTzCrosshairBooster-build/parts/part*.b64 | tr -d '\r\n' | base64 -d > DiTzCrosshairBooster-source.tar.gz
tar -xzf DiTzCrosshairBooster-source.tar.gz
```

## App capabilities and limits
- Static configurable crosshair overlay. Android overlay permission is required, and compatibility with Blood Strike is not guaranteed.
- Shortcut to launch Blood Strike if installed.
- Device-settings shortcuts for display/refresh rate and battery-related settings.
- The 180-degree rotation helper opens Android Auto Rotate settings. It cannot force another app or the whole device to rotate; the game and device firmware decide whether inverted landscape is supported.
- It does not inject touch input, adjust aim, control recoil, modify game memory, or bypass anti-cheat.
- It cannot force FPS, reduce network ping, or change the physical touch-sampling rate.

The APK must pass the GitHub Actions build and then be tested on a real device before daily use.
