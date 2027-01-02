# GOPALUH Android companion

Native Kotlin companion for the existing GOPALUH FastAPI backend.

## Build

Requires JDK 17, Android SDK and Gradle 8.11 or compatible.

```bash
cd mobile
gradle --no-daemon assembleDebug testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Connect

1. Run the GOPALUH FastAPI backend on a trusted machine.
2. Configure an HTTPS URL reachable from the phone and set a long random `GOPALUH_API_TOKEN` on the backend for non-loopback access.
3. Enter that URL and bearer token in GOPALUH, then tap Save API and Health.

The app requires HTTPS and encrypts the bearer token using an AES-GCM key held by Android Keystore. The bearer token is only an access gate; it is not complete device pairing, token rotation, or per-device identity.

## On-device voice commands

The voice command bridge currently supports volume up/down, mute/unmute, battery status, Wi-Fi/Bluetooth/sound/display settings, Tamil/English timer phrases such as `டைமர் 5 நிமிடம்`, `5 நிமிடம் டைமர்`, and English timer phrases such as `timer 5 minutes`; alarm phrases such as `அலாரம் 7:30 pm` and `alarm 7:30 pm`. App launching accepts phrases such as `open Free Fire`, `Free Fire open`, and `Free Fire திற` when Android SpeechRecognizer returns the app name clearly. Timers and alarms are handed to the phone's Clock app through Android's public AlarmClock intents. The app does not silently bypass Android confirmation or permission screens. Buttons use explicit high-contrast text styling for readability. App launching and contact dialing continue to use the existing native implementation.

## Features and limits

Tamil speech recognition uses Android SpeechRecognizer when the user taps the microphone. Wake phrases (கோபால், கோபாலா, கோபாலு) are recognized within that one-shot utterance; continuous background wake-word listening is not implemented. The app can open apps by exact visible name, select a phone contact and hand the call to Android's dialer for user confirmation, open system settings, and show recent notifications after the user enables notification access in Android settings. Notification access is opt-in.

The supplied OpenUltron archive contains a Tauri 2 Android project. GOPALUH now includes a small native command bridge adapted from the safe Android command concepts in that source. It does not import or execute Ultron's Tauri plugins, Rust runtime, accessibility Pilot, QR pairing, or continuous voice loop. Preserve the archive's Apache-2.0 LICENSE and NOTICE if any original files are reused.


## Troubleshooting: backend URL is not configured

If the app says `Enter and save your GOPALUH backend HTTPS URL first.`, voice recognition and on-device commands can still work, but AI chat cannot reach the backend because no endpoint has been saved.

1. Start the FastAPI backend on a trusted host.
2. Make it reachable from the phone through a trusted HTTPS endpoint or VPN/tunnel that provides HTTPS. Do not expose the API without setting a long random `GOPALUH_API_TOKEN` on the backend.
3. In GOPALUH, enter the HTTPS base URL (for example, `https://your-secure-host.example`; do not append `/api/health`), enter the exact same bearer token if configured, and tap **Save API**.
4. Tap **Health**. A successful response confirms network reachability and authentication.

Important: `127.0.0.1` or `localhost` on the Android phone refers to the phone itself, not the laptop. The app intentionally rejects plain HTTP for remote connections. No production backend URL is bundled into the APK, and no secret is hard-coded in the application.
