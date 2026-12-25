# QSFire 1.3 — Startup checks

This project automatically runs device/network checks when the app opens and displays a checkmark or cross for each result.

## Startup checks
- Wi-Fi IPv4 address
- Local NanoHTTPD receiving server on port 8765
- Bluetooth adapter presence and enabled state
- Temporary BLE advertising API test
- Temporary Android NSD/mDNS service registration test
- Wi-Fi multicast lock acquisition

The green **READY TO RECEIVE FILES** banner means only that the local Wi-Fi upload fallback has a running server and a detected local IPv4 address. Open the displayed URL on a phone connected to the same Wi-Fi and enter the displayed PIN.

**Important:** Google Quick Share interoperability is not implemented in this project. A successful generic BLE or mDNS diagnostic does not mean this Fire TV will appear in Google's Quick Share device list. The BLE and mDNS checks are temporary capability tests, not the real Quick Share protocol.

## Build
Use the included GitHub Actions workflow (`Actions` → `Build QSFire APK` → `Run workflow`) or push the project to the `main` branch. The workflow uses JDK 17 and Gradle 8.9.


## v1.5 build fix
The GitHub Actions workflow removes stale Groovy Gradle scripts (`build.gradle`, `settings.gradle`, and `app/build.gradle`) before configuration so they cannot shadow the Kotlin DSL Android application scripts. It then verifies that assembleDebug exists before building.
