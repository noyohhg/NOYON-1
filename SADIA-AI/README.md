# SADIA AI — Android Assistant

Independent Kotlin Android project in this folder. Existing NOYON-1 files are untouched.

## Build
Run the GitHub Actions workflow **SADIA AI Android APK**. It builds `SADIA-AI/app/build/outputs/apk/debug/app-debug.apk` and uploads the APK artifact.

## Features
- Kotlin + Jetpack Compose purple UI
- OpenAI and Gemini provider selection
- API keys entered by the user and stored using encrypted preferences
- Bengali tap-to-talk speech recognition and Bengali text-to-speech
- Optional Accessibility Service scaffold (must be enabled manually)

Always-on wake word and unrestricted phone control are not enabled. Android requires explicit permissions and user consent for sensitive actions. Root mode is not enabled. For production, use a secure backend to protect API credentials.