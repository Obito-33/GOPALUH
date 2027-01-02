# GOPALUH Android test checklist

This checklist separates CI checks from checks that require a real Android phone.

## Automated checks

The Android GitHub Actions workflow runs:

- assembleDebug — compiles and packages the debug APK.
- testDebugUnitTest — runs available local JVM unit tests.
- lintDebug — runs Android static lint checks.

A green workflow proves these tasks completed for that commit. It does not prove microphone behavior, OEM background restrictions, notification access, or real-device UX.

## Physical-device acceptance

Install the APK from the successful GitHub Actions artifact on the target phone and verify:

1. App opens without crashing and all buttons are readable.
2. Grant microphone permission; tap the microphone; speak Tamil; verify the recognized text is acted on.
3. Say “கோபால்”; verify the app replies “சொல்லுங்க Owner!” within that listening session.
4. Test “சத்தத்தை கூட்டு”, “சத்தத்தை குறை”, “மியூட்”, “மியூட் நீக்கு”, and “பேட்டரி நிலை”.
5. Test “வைஃபை திற”, “ப்ளூடூத் திற”, “ஒலி அமைப்புகள்”, and “திரை அமைப்புகள்”.
6. Test “டைமர் 5 நிமிடம்” and “அலாரம் 7:30 pm”; verify the Clock app receives the correct request.
7. Test opening an installed app by its exact displayed name.
8. Grant contacts permission; test contact lookup and verify calls open the Android dialer for confirmation.
9. Enable GOPALUH notification access manually in Android settings; receive a notification; verify the recent-notifications screen.
10. Configure a reachable HTTPS backend and matching bearer token; tap Health and send a chat message.
11. Revoke optional permissions and verify the app remains usable for features that do not need them.
12. Reboot the phone and verify the app does not claim background wake is active; current wake listening is one-shot and user-triggered.

## Known limitations

- Persistent always-on wake-word detection is not implemented.
- QR pairing, per-device credentials, token rotation, and Ultron Pilot accessibility automation are not implemented.
- A signed release APK requires owner-controlled signing credentials. Never commit a keystore or passwords to this repository.
- A successful CI build is not a substitute for completing the physical-device checklist above.
