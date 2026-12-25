# QSFire 1.6 — development foundation

Target device: Amazon Fire TV Stick 3rd Generation (AFTSSS), Fire OS 7.7.1.8 / Android 9 API 28, 32-bit ARM.

## Current functionality
- Startup diagnostics for Wi-Fi IPv4, local HTTP server, Bluetooth adapter, generic BLE advertising API, generic Android NSD/mDNS registration, and multicast lock.
- Optional browser-based local Wi-Fi upload/download fallback with a six-digit PIN.
- The fallback no longer applies an artificial 200 MB app-level file-size cap. Actual device storage, Android HTTP stack and available memory/storage remain practical limits.

## Google Quick Share status — NOT IMPLEMENTED
This build does **not** yet receive files from the phone's built-in Google Quick Share. Generic BLE and mDNS checks are capability diagnostics only. They do not implement the Quick Share discovery, authenticated handshake, encrypted protocol frames or transfer channel. The app UI labels this clearly.

See [QUICK_SHARE_PROTOCOL_PORT.md](QUICK_SHARE_PROTOCOL_PORT.md) for the protocol-port plan and acceptance criteria.

## Build
Use GitHub Actions: `Actions` → `Build QSFire APK` → `Run workflow`. The workflow uses JDK 17 and Gradle 8.9.
