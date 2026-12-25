# QSFire Google Quick Share protocol port — engineering status

## Target
Amazon Fire TV Stick 3rd Generation (AFTSSS), Fire OS 7.7.1.8 / Android 9 (API 28), 32-bit ARM.

## Important status
This 1.6 development-foundation build is **not** a Google Quick Share receiver. It deliberately does not claim that a generic BLE advertisement or a generic `_http._tcp` mDNS record makes the TV discoverable to Google Quick Share. The browser-based Wi-Fi server is retained only as a clearly labelled fallback.

## Protocol work required before native Quick Share receiving can be claimed
1. Implement the Quick Share receiver endpoint advertisement and endpoint-info encoding.
2. Implement the exact mDNS service type/TXT records and endpoint identity handling.
3. Implement Android-compatible BLE receiver discovery/GATT behavior where required by sender versions.
4. Port the UKEY2 authenticated key exchange and verify peer identity/PIN flow.
5. Implement the versioned protobuf control frames, introduction/acceptance/rejection and keep-alive behavior.
6. Implement the negotiated encrypted data channel, streaming writes, multi-file handling and completion acknowledgements.
7. Test real sends from Google Quick Share on multiple Android versions and OEMs, including the user's Realme 8 4G.

## Protocol research references
- RQuickShare: https://github.com/Martichou/rquickshare — useful protocol implementation reference; its desktop transport integrations are not directly portable to Android.
- Packet: https://github.com/nozwock/packet — documented partial Quick Share protocol implementation; Wi-Fi LAN/mDNS constraints apply.
- NearDrop protocol notes: https://github.com/grishka/NearDrop/blob/master/PROTOCOL.md — protocol framing and handshake research.
- UKEY2: https://github.com/google/ukey2 — authenticated key-exchange reference.

## Changes in 1.6 development foundation
- Removed QSFire's artificial 200 MB upload rejection from the optional browser fallback.
- Updated the UI so local browser fallback readiness cannot be mistaken for Google Quick Share readiness.
- Renamed generic BLE and mDNS diagnostics to explicitly state they are not Quick Share protocol tests.
- Updated Android app version to 1.6-dev-foundation.

## Acceptance criteria for a future Quick Share-ready release
A release is not Quick Share-ready until the Fire TV appears as a target in the phone's built-in Google Quick Share UI and successfully receives a real file. A successful Gradle build or passing generic network diagnostics is insufficient.
