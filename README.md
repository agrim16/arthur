# Arthur

Say "Hey Arthur" and it calls people, messages them on WhatsApp, opens apps, or answers questions.

Wake word: Vosk (offline, free) · Speech to text: Android · Brain: OpenRouter · Voice: ElevenLabs (optional) or phone voice

## Where to put the OpenRouter key
Open the app > **Settings** card > **OpenRouter API key** > **Save**. It is stored only on your phone.

## Build
Push to `main`. GitHub Actions downloads the Vosk model, builds the APK and attaches it to a Release.
Download `app-debug.apk` from the repo's **Releases** page on your phone and install it.
