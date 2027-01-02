# GOPALUH Android — mobile-first build plan

This repository currently contains the Python backend and desktop client. It does **not** contain an Android Gradle project or Android wrapper yet. The existing `ANDROID_SETUP.md` also records that the Android companion is not implemented.

## Build from an Android phone

The intended build path is GitHub Actions (cloud build), so no Android Studio installation is required on the phone.

### Required source layout

Before a workflow can build an APK, the Android Studio project must be added to this repository under:

```text
android/
  gradlew
  gradle/wrapper/gradle-wrapper.properties
  app/build.gradle
  app/src/main/AndroidManifest.xml
```

The Android source archive previously supplied for the Ultron-based app must be inspected and merged into this project first. Do not overwrite the existing Python backend or desktop client.

### Planned cloud build

After the Android project is committed, add a GitHub Actions workflow that:

1. Checks out the repository.
2. Installs the supported JDK and Android SDK.
3. Runs `./gradlew assembleDebug` from `android/`.
4. Uploads the debug APK as a workflow artifact.
5. Lets the owner download and install the APK on an Android phone for testing.

### Important integration requirements

- Preserve the existing GOPALUH backend and desktop application.
- Set the Android app identity and branding to GOPALUH only after checking the source manifest and Gradle configuration.
- Add Tamil wake phrases and the response “சொல்லுங்க Owner!”.
- Implement wake-word listening as an Android foreground service with a visible notification and explicit microphone permission. Do not claim always-on listening until tested on-device.
- Contact calling, notifications, and device controls must use Android's supported APIs and request only the permissions each feature needs.
- Keep backend pairing authenticated and encrypted. Do not expose the current localhost-only backend directly to the public internet.

## Current blocker

The Android project files are not present in this GitHub repository at the moment. The Android source ZIP/APK supplied earlier is not available in this repository tree. The source ZIP must be reattached or committed before the actual APK workflow can be built and tested. No APK build or device test is claimed by this document.
