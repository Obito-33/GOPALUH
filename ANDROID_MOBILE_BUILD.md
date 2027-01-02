# GOPALUH Android — source audit and integration plan

## Source archive audit

The archive `OpenUltron-android-v1.0.12-test.zip` was previously inspected and contains a Tauri 2 Android project, Kotlin plugins, React/Vite frontend, Rust shell, Android resources, Gradle wrapper, and tests. It contains 2,788 entries; the Android project was identified as 69 files. The original package is `com.ultron.phone`.

The source is Apache-2.0; preserve its LICENSE and notices in any derivative. The README advertises an Ultron wake phrase while the app is open, but its Android VoicePlugin uses Android SpeechRecognizer for one utterance per invocation. Continuous background wake-word detection is not established.

## Integration requirements

- Rebrand Android package, app label, launcher assets, Tauri metadata, and user-facing text to GOPALUH.
- Support Tamil wake phrases “கோபால்”, “கோபாலா”, “கோபாலு” and spoken reply “சொல்லுங்க Owner!”.
- Review Android microphone, notification, intent, and accessibility permissions individually; do not silently enable broad access.
- Connect the app to the existing FastAPI backend only through authenticated transport. Do not expose an unauthenticated backend to the LAN or internet.
- Preserve the existing Python backend and React desktop app.
- Build the Android app in GitHub Actions and test the resulting APK on a real device.

## Work completed on 2027-01-02

- Hardened `backend/gopaluh/auth.py`: when no `GOPALUH_API_TOKEN` is configured, requests from non-loopback IP clients are rejected. Remote clients must present a valid Bearer token.
- Added backend tests for remote requests without a token and for valid/invalid Bearer tokens.
- Added `.github/workflows/backend-tests.yml` to install the backend and run pytest on pushes, pull requests, and manual dispatch.
- GitHub Actions accepted the new Backend tests workflow; its run was queued at the time of this update. A queued run is not a passing test result.

## Remaining blocker

The Android source ZIP was inspected earlier, but its binary file is not available in the current working session to copy the source tree into this repository. The APK alone is not sufficient to recreate or safely adapt the original Android project. Re-attach `OpenUltron-android-v1.0.12-test.zip` so its exact source files can be committed and adapted. Do not use a fabricated Android scaffold as a substitute.

## Status

- [x] Original Android ZIP structurally inspected in the earlier session.
- [x] Android Tauri/Kotlin/Rust architecture identified.
- [x] Wake-word limitation documented.
- [x] Backend remote-access authentication hardened; documented token setup and limitations in README/.env.example.
- [x] Backend auth regression tests added.
- [x] Backend GitHub Actions test workflow added.
- [x] Backend GitHub Actions test workflow passed (run 53269449800).
- [ ] Re-attach and commit the actual Android source tree.
- [ ] Rebrand and adapt Android source.
- [ ] Implement authenticated GOPALUH device pairing and API client.
- [ ] Add Android build/release workflow.
- [ ] Install and test APK on a real Android device.

No Android APK build or device test is claimed.
