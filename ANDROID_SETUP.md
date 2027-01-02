# Android setup

A native Kotlin Android companion now exists in `mobile/`. It connects to the existing GOPALUH FastAPI backend and currently provides:
- Chat and API health checks.
- Tamil one-shot speech recognition through Android SpeechRecognizer.
- Android TextToSpeech for assistant replies.
- App launching by exact app label and a user-confirmed dialer handoff.
- Android settings shortcuts.
- Optional notification access through Android's user-controlled Notification Listener settings.

## Build

The GitHub Actions workflow `.github/workflows/android-build.yml` builds a debug APK and runs the Android unit-test task on changes to `mobile/`. The APK is uploaded as the `gopaluh-android-debug-apk` artifact when the workflow succeeds.

## Backend connectivity

The backend defaults to loopback-only. Do not expose it to the public internet. For a phone to connect, use a trusted HTTPS endpoint and configure a strong random `GOPALUH_API_TOKEN` on the backend. The Android app stores that token encrypted with an Android Keystore AES-GCM key and sends it as a Bearer token. This is still not complete device pairing: there is no per-device identity, enrollment flow, token rotation/revocation, or certificate pinning.

## Not yet implemented or verified

- Continuous always-on background wake-word detection.
- Complete import/port of the supplied OpenUltron Tauri 2 Android plugins and Rust shell.
- Full authenticated device pairing protocol.
- Android backend-to-device command channel and complete action execution.
- Release signing and production APK publishing.
- Physical Android device testing, battery/performance testing, and permission-flow QA.

The microphone permission and notification access are user-controlled. The app opens the dialer rather than placing calls automatically.
