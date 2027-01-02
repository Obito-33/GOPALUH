# GOPALUH Android — source audit, build and integration status

## Current architecture

GOPALUH remains a native Kotlin Android companion connected to its existing FastAPI backend. The supplied OpenUltron archive contains a separate Tauri 2 / Rust / React Android architecture. It was inspected, but not copied wholesale because doing so would replace the existing app architecture and package identity rather than safely extend it.

## Implemented in the repository

- Existing FastAPI backend, chat/memory/task/news endpoints and bearer-token security.
- Native Android chat and health-check client.
- One-shot Tamil speech recognition and Android text-to-speech.
- Wake phrase matching for “கோபால்”, “கோபாலா”, and “கோபாலு” during a user-started listening session.
- Exact visible-label app launching.
- Contact lookup and handoff to Android dialer (user confirms the call).
- Volume up/down, mute/unmute, battery status, and Wi-Fi/Bluetooth/sound/display settings shortcuts.
- Tamil/English timer and alarm phrase handling via Android Clock intents.
- Optional notification access and recent-notification viewer.
- Android Keystore-backed AES-GCM storage for the backend bearer token.
- HTTPS-only remote backend URL handling.
- GitHub Actions debug APK build and Android lint/test tasks.

## Security boundaries

- Backend remote access must use a configured long random Bearer token.
- The Android client rejects remote cleartext HTTP.
- Contact access and notification access are permission-gated and user-controlled.
- Calls are handed to the dialer; GOPALUH does not silently place calls.
- No broad Accessibility Service automation is enabled.
- No production backend URL, API key, or signing password is hard-coded in the app or repository.

## OpenUltron audit

The supplied OpenUltron-android-v1.0.12-test.zip contains a Tauri 2 Android app, Rust shell, React/Vite frontend, Kotlin plugins including BrainPlugin, CommandPlugin, PilotPlugin, PilotService and VoicePlugin, plus Apache-2.0 licensing. GOPALUH has not integrated the Ultron Tauri runtime, Pilot automation, QR pairing, or continuous voice loop. If any original Ultron source file is reused later, retain its Apache-2.0 LICENSE and required notices.

## Automated validation

The Android workflow now runs assembleDebug, testDebugUnitTest, and lintDebug and uploads the debug APK. A successful workflow only verifies those CI tasks for that exact commit. See mobile/TESTING.md for physical-device acceptance checks.

## Remaining work that cannot honestly be marked complete here

1. **Persistent background wake word:** requires a foreground microphone service with a visible notification, explicit opt-in/stop control, Android-version handling, battery/privacy disclosures, and testing across the target phone's OEM battery policies. Current recognition is one-shot and user-triggered.
2. **Secure QR pairing:** requires a pairing protocol, short-lived one-time codes, authenticated device registration, per-device revocation/rotation, and a reachable HTTPS backend. A QR image alone is not secure pairing.
3. **OpenUltron Pilot integration:** requires a deliberate architecture migration or carefully ported, reviewed Android components. Importing the Tauri project into this Kotlin app without a migration would be unsafe and likely break builds.
4. **Signed release APK:** requires owner-managed keystore/signing secrets. These must be supplied and stored in GitHub Actions secrets by the repository owner; they must never be committed.
5. **Real-phone acceptance:** requires installing the latest artifact and testing microphone, Tamil speech, settings intents, alarms, notifications, contacts, backend connectivity, and reboot behavior on the target device.
6. **Backend production deployment:** requires a user-controlled host/domain and secret token. No credentials or deployment target are available in the repository context, so no public endpoint is claimed.

No source-only or CI-only action can replace these account-, credential-, or hardware-dependent steps.

## Optional signed release build

The Android workflow always builds and uploads the debug APK. It additionally builds and uploads a signed release APK only when all four owner-managed GitHub Actions repository secrets are configured:

- `GOPALUH_KEYSTORE_BASE64`: base64 encoding of the Android release keystore file.
- `GOPALUH_KEYSTORE_PASSWORD`: keystore password.
- `GOPALUH_KEY_ALIAS`: key alias inside the keystore.
- `GOPALUH_KEY_PASSWORD`: key password.

The workflow decodes the keystore only into the temporary runner directory, uses it for the release build, and does not commit or upload the keystore. If these secrets are absent, the debug build still runs and no signed release artifact is produced. The repository owner must generate and safely back up their own signing key; losing it can prevent future updates from being signed with the same identity.
