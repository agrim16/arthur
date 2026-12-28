# JARVIS for Android

A local-first Android voice assistant for Samsung Galaxy A05 and other Android 8+ devices.

## Features
- Offline wake-word detection ("Hey Jarvis") using Vosk.
- Offline commands for arithmetic, date/time, and launching installed apps.
- Android text-to-speech responses.
- Optional OpenRouter integration using free-model routing. A user-provided key is required for cloud AI; no key is required for local commands.
- Foreground microphone service with persistent notification and stop action.
- Android assistant role integration.

## Privacy and cost
Local commands and wake-word detection run on-device. Android speech recognition for longer dictation may use the device's configured recognition provider and may require internet. Cloud AI is optional and requires an OpenRouter API key; free-model availability and quotas are not guaranteed. No paid model fallback is configured.

## Build
Push to `main` or run GitHub Actions manually. The workflow builds a debug APK and uploads it as an artifact and GitHub Release.

## First run
Install the APK, grant microphone and notification permissions, then tap Start listening. For persistent listening, keep the foreground notification active and exempt JARVIS from Samsung battery restrictions if desired. Android may restrict microphone startup after reboot; tap the notification to start again.

## Limitations
Always-on wake word is best-effort: Android/Samsung battery management, microphone privacy controls, and foreground-service rules can interrupt it. A device test is required before calling background listening production-ready.
