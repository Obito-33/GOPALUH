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

## Features and limits

Tamil speech recognition uses Android SpeechRecognizer when the user taps the microphone. Wake phrases (கோபால், கோபாலா, கோபாலு) are recognized within that one-shot utterance; continuous background wake-word listening is not implemented. The app can open apps by exact visible name, select a phone contact and hand the call to Android's dialer for user confirmation, open system settings, and show recent notifications after the user enables notification access in Android settings. Notification access is opt-in.

The supplied OpenUltron archive contains a Tauri 2 Android project. This native companion is not a wholesale import of that project: its Kotlin Tauri plugins and Rust build tree still need a dedicated port/integration pass before claiming source-level integration. Preserve the archive's Apache-2.0 LICENSE and NOTICE if any of its files are reused.
