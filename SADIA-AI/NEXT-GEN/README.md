# SADIA AI — Next Gen Android

An isolated native Android project added alongside the existing SADIA-AI project. Existing files in NOYON-1 and the original SADIA-AI project are preserved.

## Included
- Kotlin + Jetpack Compose purple interface and animated AI orb
- Bengali speech-to-text through Android Speech Recognizer (tap-to-talk)
- Bengali text-to-speech using the installed Android TTS engine
- Gemini and OpenAI chat provider selection
- Ten selectable AI personalities
- API keys stored with Android EncryptedSharedPreferences
- Chat history within the active session

## Build
Open this folder as a standalone Android Studio project, or run the repository workflow **SADIA AI Next Gen APK**. The workflow uploads a debug APK artifact.

## Configure
Open Settings in the app and add your own Gemini and/or OpenAI API key. API usage may incur charges. Do not commit API keys to Git.

## Safety and platform notes
This version uses tap-to-talk, not an always-listening wake-word engine. Continuous microphone operation while locked requires a separately implemented, user-started foreground microphone service and Android's visible microphone notification/permissions. Phone-control, accessibility, and root actions are not silently enabled. Android and Google Play impose user-consent and policy restrictions; root features require a rooted device and are not included in this build.

The app is an installable starter with working chat and voice I/O, not a claim that all LIA Guide features (Gemini Live streaming, full 3D Forge, screen agent, or root control) are already implemented.
