# Arthur

Arthur is an Android voice assistant using Vosk offline wake-word detection, Android speech recognition, OpenRouter, optional ElevenLabs voice, phone calls and WhatsApp actions.

## OpenRouter

The app always sends requests to `openrouter/free`. Paste an OpenRouter API key in the app settings and save it. This router selects from available free models; availability, quotas and rate limits are controlled by OpenRouter and its providers.

## Android assistant role

Tap **Set Arthur as default assistant** in the app and approve Android's role request if available. The manifest exposes the Android ASSIST entry point. Android/Samsung and headset manufacturers control which gestures and headset buttons invoke the selected assistant.

## Updates

The app's **Check for Arthur updates** button opens the GitHub Releases page. Download the latest APK and approve installation. This version does not silently install or download APKs inside the app. Android requires user confirmation, and updates must use the same signing certificate as the installed app. Configure a persistent signing key in CI before relying on seamless in-place updates.

## Build with GitHub Actions

Push to `main`. The included workflow downloads the Vosk model, builds a debug APK and publishes it as an artifact and GitHub release.

## Termux

See `TERMUX/START_HERE.txt` for the complete phone setup and extraction commands.
