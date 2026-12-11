# My Audio Video Player

**Professional Android Audio & Video Player**  
Created by **Mir Nasir**

A complete, accessible, feature-rich local media player built with:

- Kotlin
- Jetpack Compose + Material 3
- AndroidX Media3 (ExoPlayer)
- MediaSession / Background playback
- Storage Access Framework
- DataStore preferences
- Full diagnostic logging

---

## Features

- Play local audio (MP3, AAC, M4A, WAV, FLAC, OGG, OPUS, AMR) and video (MP4, MKV, WEBM, 3GP, AVI)
- Folder browser with SAF (no unnecessary broad storage permissions)
- MediaStore fallback
- Bottom control bar (exact order): Search · Previous · Rewind · Play/Pause · Forward · Next · Settings
- Background audio playback + notification + Bluetooth / headset controls
- Custom rewind / forward interval
- Search inside current folder
- Six sort modes: A–Z, Z–A, Largest, Smallest, Oldest, Newest
- Repeat modes (Off / One / All) and A-B loop
- Playback speed 0.5x – 3.0x
- Audio effects (Equalizer presets, Bass Boost, Virtualizer, Reverb)
- Open With / Share integration (WhatsApp, Telegram, file managers, browsers)
- Diagnostic logs (view, start/stop, share, clear)
- Designed for TalkBack and screen readers (English content descriptions, proper semantics)
- Light / Dark / Dynamic color themes

---

## Requirements

- Android 8.0 (API 26) or higher
- Android Studio Ladybug / Hedgehog or newer recommended
- JDK 17

---

## How to open the project

1. Download and extract `My-Audio-Video-Player.zip`
2. Open Android Studio → **Open** → select the `My-Audio-Video-Player` folder
3. Let Gradle sync
4. Run on emulator or device

---

## GitHub upload (including from phone)

1. Create a new repository on GitHub (e.g. `My-Audio-Video-Player`)
2. Upload the contents of the extracted folder (or push via Git)
3. On GitHub mobile site you can upload files via the web interface

---

## GitHub Actions – Build APK automatically

The workflow file is already present:

`.github/workflows/build.yml`

### Steps

1. Push the project to the `main` (or `master`) branch
2. Go to the repository → **Actions** tab
3. Select **Build APK** → **Run workflow** (or wait for automatic run on push)
4. When finished, open the run → **Artifacts**
5. Download `app-debug` (and `app-release` if available)

### Release signing (optional)

To produce a signed release APK:

1. Generate a keystore on a computer:
   ```
   keytool -genkey -v -keystore my-release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias my-key-alias
   ```
2. Store the keystore securely (never commit it)
3. In GitHub repository → **Settings** → **Secrets and variables** → **Actions** add:
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
   - Optionally upload the keystore as a secret file and adapt the workflow
4. Re-run the workflow

Without secrets the workflow still produces a debug APK.

---

## Project structure (high level)

```
My-Audio-Video-Player/
├── .github/workflows/build.yml
├── app/
│   ├── build.gradle.kts
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/com/mirnasir/myaudiovideoplayer/
│   │   │   ├── MainActivity.kt
│   │   │   ├── MyApplication.kt
│   │   │   ├── data/          # MediaItem, Preferences, Logger, MediaRepository
│   │   │   ├── services/      # PlaybackService (MediaSessionService)
│   │   │   ├── ui/
│   │   │   │   ├── player/    # Main screen + ViewModel
│   │   │   │   ├── browser/
│   │   │   │   ├── settings/
│   │   │   │   ├── effects/
│   │   │   │   ├── logging/
│   │   │   │   ├── navigation/
│   │   │   │   └── theme/
│   │   └── res/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
└── README.md
```

---

## Known platform limitations

- Video background playback is intentionally limited (Android policy + battery)
- Some audio effects depend on device DSP support
- Deleting files from SAF tree may require user confirmation on newer Android versions
- Very large folders are scanned efficiently but first load may take a moment

---

## License

Created by Mir Nasir. You may use and modify this project for personal or educational purposes.

---

**My Audio Video Player** – Accessible, stable, offline-first media playback.
