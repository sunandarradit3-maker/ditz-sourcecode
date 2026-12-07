# DiTz Space

DiTz Space is a native Kotlin + Jetpack Compose Android gaming utility (package `com.ditzstore.space`), targeting Android 8.0+ (API 26–35).

## Current Android functionality
- Launcher-visible application library scan and app launch shortcuts.
- Device RAM usage and battery temperature telemetry.
- Basic centered crosshair overlay using `TYPE_APPLICATION_OVERLAY` and `FLAG_NOT_TOUCHABLE`.
- Notification-policy settings shortcut.
- Android package visibility declaration for launcher applications.

The Android client currently remains an MVP. Per-game UsageStats automation, custom PNG crosshair editor, a packet-forwarding VPN/DNS implementation, app-level network firewall, true external-game FPS telemetry, and VIP cloud-client integration are not implemented in this revision. Android's public non-root APIs do not permit arbitrary process killing, guaranteed RAM cleaning, or reading another game's internal FPS counter; those capabilities must not be represented as working features.

## Build
Requires JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and Gradle 8.9:
```sh
cd DiTzSpace
gradle assembleDebug testDebugUnitTest
```
The debug APK is signed with the standard debug key and can be installed directly. GitHub Actions additionally runs a Pixel 2 API 35 emulator instrumentation smoke test and publishes the APK to the repository's rolling `android-latest` Release when all checks pass.

## Backend API
See [server/README.md](server/README.md) for the device-bound SQLite API, one-time VIP voucher redemption, and profile synchronization endpoints. The API is delivered as a separate service; the current Android MVP does not yet call these endpoints. Configure HTTPS, a strong voucher list, and restricted CORS before production deployment.

## CI
Workflow: [../.github/workflows/ditz-space-android.yml](../.github/workflows/ditz-space-android.yml)
