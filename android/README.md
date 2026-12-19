# Shorts Scene Studio Android (V5 alpha)

Native Java Android companion to the web editor and desktop production pipeline. Android 8.0+ (API 26); no account or API key required. The application itself declares no Internet or storage permissions; Android's installed TTS engine may use its own network services.

## Features

- Multilingual narration to scene plans, estimated scene timings and visual prompts.
- Native Canvas stickman animation and timeline seek/play.
- Device text-to-speech preview and separate narration WAV export, if the chosen installed voice supports file synthesis.
- Separate SRT and Markdown exports through Android's system file picker.
- Experimental silent H.264 MP4 rendering with MediaCodec, EGL and MediaMuxer. 360p, 720p and 1080p vertical resolutions; actual encoder availability depends on the device.
- Local narration draft.

**Limitations:** This is procedural 2D animation, not generative cinematic 3D. The visual style selector changes prompts, not the animation renderer. Voice WAV and silent MP4 are separate files; narration is not automatically muxed into the video. Timing is estimated and does not align to synthesized speech. No Android integration with the optional desktop AI services yet. Device rendering and TTS require real-device validation.

## Build

Open the android folder in Android Studio with JDK 17, Android SDK 35, AGP 8.7.3 and Gradle 8.9. Or use an installed Gradle 8.9:

```sh
cd android
gradle :app:testDebugUnitTest :app:assembleDebug
```

The APK is at app/build/outputs/apk/debug/app-debug.apk. The GitHub Actions Android workflow builds the debug APK and publishes it as an artifact after unit tests. Debug APKs are for evaluation, not Play Store production releases.

## Device test checklist

1. Install the debug APK on a test Android device and launch.
2. Build a Hindi or English example and play/scrub the preview.
3. Save an SRT and compare the end timestamp with the chosen duration.
4. Select an installed language, listen, and save a WAV.
5. Export a 3-second 360p MP4, open it in a player and verify orientation and duration.
6. Repeat at 720p/1080p if supported. Test cancel and activity lifecycle.

Use the desktop production pipeline for automatic narration and MP4 muxing today. Future work: audio muxing, scene editing and local AI backend integration.
