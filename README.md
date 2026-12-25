# Quick Share Fire TV — local Wi-Fi transfer

This project provides a simple browser-based file transfer server. Install the same APK on an Android phone and Fire TV. Keep Quick Share open on the receiving device; it shows its local address and a six-digit PIN. On the sending device, open that address in a browser, enter the PIN, choose a file and upload. The other device can also run the app and receive files, so transfers can go in either direction.

## Build free with GitHub Actions (no Android Studio required)

1. Extract this ZIP on your PC.
2. Open your GitHub repository and upload/replace the project files with the contents of this folder. Keep the `.github/workflows/build-apk.yml` file.
3. Commit the changes to the `main` branch.
4. In GitHub, open **Actions** → **Build Android APK** → **Run workflow**.
5. Wait for the green check mark. Open that workflow run and download the **QuickShareFireTV-debug-apk** artifact.
6. Extract the downloaded artifact. The APK inside is `app-debug.apk`.

## Install and use

- Install the APK on both Android devices (phone and Fire TV). On Fire TV, allow installation from the app/source used to open the APK.
- Connect both devices to the same Wi-Fi network. Guest Wi-Fi or router client isolation can block device-to-device connections.
- Open Quick Share on the device that should receive the file. Keep the app open. Note its address and six-digit PIN.
- On the other device, open a browser and enter the address exactly as shown, including `:8765`.
- Enter the PIN, choose a file, and tap **Upload file**. The received file appears in the app's list and is available to download from the page.
- To transfer in the opposite direction, open the app on the other device and use its displayed address and PIN.

## Important behavior and limitations

- This is a local HTTP transfer app, not Google's Quick Share protocol.
- The receiver app must remain open in the foreground. Android may stop its server if the app is closed or the device sleeps.
- Maximum upload size is 200 MB per file.
- Received files are stored in the app-specific `QuickShareReceived` folder. Uninstalling the app may delete those files; copy anything important elsewhere first.
- The six-digit PIN is a basic same-network access check, not encryption. Use a trusted private Wi-Fi network; do not use public Wi-Fi. HTTP traffic is not encrypted.
- QR pairing is provided by encoding the receiver's local web address and PIN in a QR code. This is not automatic radio-based device discovery.
- This version does not provide background receiving or Google's proprietary Quick Share interoperability.
- Google Nearby Connections is a separate peer-to-peer API and is not compatible with Google's Quick Share device list. It also depends on Google Play services, which are generally unavailable on Fire TV.

## Build settings

- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- JDK 17
- Android SDK 35
- Minimum Android API 23
