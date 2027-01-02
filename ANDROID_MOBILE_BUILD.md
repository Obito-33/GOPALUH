# GOPALUH Android — source audit and integration status

## Supplied OpenUltron source audit

The supplied `OpenUltron-android-v1.0.12-test.zip` was inspected. It contains a Tauri 2 Android project, Rust shell, React/Vite frontend, Kotlin plugins, Gradle wrapper, and Apache-2.0 licensing. Its Android Kotlin sources include BrainPlugin, CommandPlugin, PilotPlugin, PilotService, VoicePlugin, and related rule files.

GOPALUH is an existing native Kotlin companion for its FastAPI backend. Replacing it wholesale with the Tauri tree would change its build architecture and package identity, so the source was not copied wholesale.

## Changes made in GOPALUH

- Kept the existing FastAPI backend and native Android application.
- Added a native `DeviceCommandHandler` and routed recognized voice commands through it before sending general chat to the backend.
- Added on-device volume up/down, mute/unmute, battery status, and Wi-Fi/Bluetooth/sound/display settings commands.
- Added English and Tamil timer/alarm command parsing. Android Clock handles the actual alarm/timer through public intents.
- Added Tamil/English app-launch phrase handling and high-contrast Android button styling.
- Preserved existing app launch, contact picker/dialer handoff, one-shot Tamil speech recognition, Tamil TTS, encrypted API token storage, and optional notification access.
- Documented the exact current feature boundaries in `mobile/README.md`.

## Security and capability boundaries

- API transport remains HTTPS-only in the Android client.
- Backend remote access requires a configured Bearer token.
- Contact calls remain a handoff to Android's dialer; the app does not place silent calls.
- Notification access remains opt-in through Android settings.
- No Accessibility Service is enabled or imported from Ultron.
- No persistent background wake-word service is claimed. Speech recognition remains user-triggered and one-shot.
- No QR-based device pairing or per-device identity is implemented yet.
- Ultron's full Rust/Tauri runtime and Pilot automation are not integrated. Any reuse of original source files must retain Apache-2.0 license and notices.

## Validation

The previously recorded Android workflow run `53270748635` succeeded and uploaded a debug APK for the earlier Android source revision. New device-command changes require a fresh workflow run before they can be called build-verified. A GitHub Actions build is not a substitute for installing and testing on a physical phone.

## Remaining work

- Integrate and rebrand the Tauri/Rust runtime only if the architecture is deliberately migrated; do not mix its generated Android project into the native Kotlin app without a tested migration.
- Expand Tamil natural-language parsing beyond the currently supported command patterns and add automated command tests.
- Implement explicit, user-approved device pairing and credential rotation.
- If accessibility automation is added, implement a visible foreground enable/disable flow, narrow allowlisted actions, confirmation for consequential actions, and an immediate stop control.
- Implement an actual persistent wake-word design only with a foreground service, visible notification, battery/privacy disclosures, and tested device-specific behavior.
- Run fresh Android CI and install the resulting APK on a physical device.

