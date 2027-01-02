# GOPALUH Android HUD

This directory contains the Open Ultron-derived Android HUD, kept alongside the existing Kotlin companion in `mobile/`. It uses React, Vite, Tauri 2, Rust and Kotlin. The Android package retains its native plugins and resources. The original license and notices are included here.

## Build

Install Node.js 22.22 or newer, npm 11, Rust with the `aarch64-linux-android` target, JDK 17, the Android SDK with platform 37, and an Android NDK. Set `JAVA_HOME`, `ANDROID_HOME` and `NDK_HOME` to their installed locations. On Windows, Rust also requires the Visual Studio C++ build tools and Windows SDK.

From this directory, run the following commands in a terminal with the toolchain environment loaded.

```sh
cd frontend
npm ci
npm test
npm run build:tauri
cd ../android
../frontend/node_modules/.bin/tauri android build --debug --target aarch64 --apk --ci
```

On Windows, use `..\frontend\node_modules\.bin\tauri.cmd` for the last command. The debug APK is intended for development testing. Release builds require an owner-managed signing identity before distribution.

## Tamil voice

Select Tamil (India) in the HUD settings. On Android, Tamil and mixed Tamil/English responses use the phone's installed text-to-speech engine. Voice availability and pronunciation depend on the device and installed language data. Install Tamil voice data in Android's text-to-speech settings if the engine reports it unavailable. Speech recognition uses the phone's recognizer with the selected language and requires microphone permission. Mixed-language recognition depends on that recognizer.

For the local GOPALUH Piper voice, follow [the voice setup](../VOICE_SETUP.md#local-tamil-speech-output) on the backend computer. In **AI and keys → Another AI**, enter the GOPALUH backend address ending in `/v1`, enter its access token if required, and enable **GOPALUH Tamil voice**. Save the settings and use the voice sample to check playback. The phone must be able to reach the backend. If synthesis fails during a reply, the HUD tries the phone voice. The selected speed also applies to Piper playback. The Rasa model's pronunciation and mixed-language quality should be checked by a Tamil speaker.

## Integration limitations

The HUD's linked-PC mode expects the original Ultron API routes. For the GOPALUH FastAPI backend, the HUD can use the text completion adapter at `/v1/chat/completions` through **AI and keys → Another AI**. Set the API address to the backend's HTTPS origin followed by `/v1`, select an installed model or leave the model blank, and use the backend's existing access token in the API key field. Enable Another AI in the provider selection. The adapter uses the backend's stored conversation and returns a completed answer as one event. Image input and incremental token streaming are unavailable through this adapter.

Device launch, microphone, voice quality and live provider responses require device and service testing.
