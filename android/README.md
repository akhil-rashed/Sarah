# Sarah for Android

Sarah is a native Android companion app added alongside the original OpenJarvis source tree. It is an early, serverless-first Android client, not a port of the complete OpenJarvis Python runtime.

## What works in this starter

- Native Compose interface with a modern dark visual style.
- Gemini 3.8 Flash text chat using the Gemini REST API directly from the phone. No personal server is required.
- API key entry in Settings; the key is stored on-device using AndroidX EncryptedSharedPreferences backed by Android Keystore. Never commit a real key.
- Android speech recognition for voice input (uses the installed Android recognition provider).
- Android TextToSpeech output and selection from up to four voices exposed by the device's current TTS engine.
- App picker and basic spoken/text commands such as `open YouTube`, `go home`, and `go back`.
- Gmail compose handoff and Calendar event-form handoff through Android intents.
- Optional AccessibilityService declaration for user-enabled Home/Back global actions.
- GitHub Actions workflow that builds a sideloadable APK and publishes/updates the `sarah-android-latest` release when Android files change or the workflow is manually run.

## Build on GitHub

1. Upload/push the repository contents to a GitHub repository using the `main` or `master` branch.
2. Open **Actions** and enable workflows if GitHub asks.
3. Push a change under `android/`, or run **Build Sarah Android APK** manually.
4. Open **Releases** and download `Sarah-Android.apk` from **Sarah Android - Latest build**.

The workflow uses a debug signing key supplied by the Android Gradle plugin. This is suitable for personal sideload testing, not a production Play Store release. A production release should use a private signing key stored as GitHub Actions secrets.

## First launch

1. Install the APK and open Sarah.
2. Open Settings and paste your own Gemini API key. Obtain one from https://aistudio.google.com/app/apikey.
3. The key is encrypted in the app's private storage on this phone; it is not compiled into the APK or committed to GitHub.
4. Choose one of the voices exposed by the Android TextToSpeech engine.
5. Grant microphone permission when using the microphone button.
6. If you want Home/Back automation, open Settings → Phone control permission and manually enable Sarah in Android Accessibility settings.

## Important limitations (not hidden)

- **No server is included or required for Gemini chat.** The phone calls Google's Gemini API directly over HTTPS. API use is subject to Google's availability, rate limits, billing and terms. A client-side API key can be extracted from a rooted/compromised device or by the device owner; encryption at rest does not make a user-supplied key impossible to extract. Use a key with appropriate restrictions and spending limits where available.
- Hugging Face is not wired up in this first build. Gemini is the implemented provider.
- The four voice slots are the first four voices available in the phone's installed TTS engine. Android does not expose reliable male/female labels for all engines, so Sarah cannot promise exactly two male and two female voices. Install additional language/voice data in Android settings if needed.
- Gmail opens a compose handoff; it does not read inbox messages. Calendar opens the Android event-entry form; it does not silently read or modify calendars.
- App launching is supported. Android AccessibilityService can invoke Home and Back global actions after the user explicitly enables it. This starter does **not** implement arbitrary screen tapping, background surveillance, app force-stop, or unrestricted control. Android does not let ordinary apps force-stop other apps.
- The existing OpenJarvis Python framework is preserved in this repository, but its desktop/server runtime is not bundled into the APK. This Android app is a separate native client with its own direct Gemini connection.
- The starter has not been device-tested on every Android skin. Xiaomi/POCO background restrictions and Accessibility settings may differ by OS version.

## Privacy and permissions

Sarah requests Internet access for Gemini and microphone access for speech recognition. Accessibility is optional and must be enabled manually by the user. The service does not store accessibility event text. The app does not upload contacts, messages, screen contents, or calendar contents in this starter.

## License

The original OpenJarvis project is Apache-2.0. This Android addition is provided under the same license; retain the upstream LICENSE and attribution notices when redistributing the repository.
