# GOPALUH Android — source audit and integration plan

## Source archive received and inspected

The archive `OpenUltron-android-v1.0.12-test.zip` contains a real Android source project, not only an APK. It includes:

- Tauri 2 Android project under `android/src-tauri/`
- Kotlin Android plugins: voice, commands, brain, Pilot/accessibility, and updater
- Android manifest, Gradle wrapper/configuration, resources, and unit tests
- React/Vite frontend under `frontend/`
- Rust Tauri shell under `android/src-tauri/src/`

The supplied APK is a separate ARM64 build. The source archive has 2,788 entries; the Android project itself has 69 files. The source identifies itself as Open Ultron 1.0.12 and uses package ID `com.ultron.phone`.

## Important integration findings

1. The source is an Apache-2.0 project. Preserve its LICENSE and notices when redistributing a derivative.
2. Android build configuration is Tauri 2 + Kotlin + Rust. The source expects the frontend at `frontend/`; Android's Tauri config points to `../../frontend/dist`.
3. The Android module includes microphone, camera, notification/intent-related capabilities, accessibility Pilot, and local AI support. Each capability must be reviewed before enabling it in GOPALUH.
4. The source README advertises the “Ultron” wake word while the app is open, but the Android VoicePlugin implementation uses Android SpeechRecognizer for one utterance per invocation. This archive does not prove a continuously running wake-word detector. GOPALUH must not claim always-on/background wake listening until a dedicated implementation is added and tested.
5. The existing GOPALUH project is a separate Python FastAPI backend plus React desktop app. It does not currently expose a secure Android pairing protocol. Do not point a phone app at an unauthenticated public backend.
6. The Ultron app's standalone AI providers and desktop-linking architecture are not the same as GOPALUH's local-first Ollama/FastAPI design. Copying the source unchanged would not constitute backend integration.

## Required GOPALUH changes

- Rebrand the Android app, launcher resources, Tauri product name, window title, package ID, and user-facing strings to GOPALUH.
- Add Tamil voice phrases: “கோபால்”, “கோபாலா”, “கோபாலு”; wake response: “சொல்லுங்க Owner!”.
- Keep the existing Kotlin voice/command/Pilot capabilities only where their permission model and Android behavior are verified.
- Implement a secure pairing/authentication design before connecting to the GOPALUH backend.
- Keep the current Python backend and desktop app intact.
- Add GitHub Actions to build and publish an APK artifact after the complete source tree is integrated.

## Build environment

The current execution environment has Java 21 and Node 22, but no detected Cargo/Rust toolchain or Android SDK. Therefore a local Android APK build cannot be verified here. A GitHub Actions cloud build can provide the Android SDK/NDK and Rust targets once the source is committed.

## Status

- [x] Android source ZIP received and structurally inspected.
- [x] Android project and build architecture identified.
- [x] GOPALUH backend integration mismatch documented.
- [x] Android voice implementation inspected; continuous wake-word capability not established.
- [ ] Rebrand and adapt Android source.
- [ ] Add secure GOPALUH device pairing.
- [ ] Add and run GitHub Actions Android build.
- [ ] Install and test APK on a real Android device.

No APK build or device test is claimed by this audit.
