# My Audio Video Player

An accessible, offline audio and video player for Android.

**Developer:** Mir Nasir

## Important honesty note

This project was written and checked by reading the code only. **It has not been compiled or run**, because the environment that created it had no Android SDK and no internet. The first GitHub Actions build is the real test. If it fails, open the failed run, copy the error lines, and fix or ask for help with those lines. Expect to possibly fix a few small compile errors.

## Version 1.1.0 changes

- Loop is now a real A-B loop, fully separate from Repeat Mode (before, loop without points acted like Repeat Current)
- Audio and video screens share the same buttons and long-press actions, including files opened with Open With
- Screen reader focus is steadier: the main screen no longer redraws while time ticks, time labels are hidden from the screen reader (the seek bar reports time), and track-change speech is off by default (Settings, Announce Playback Changes)
- All Files Access support (Settings, All Files Access), so files are never chosen one by one
- New folder browser: choose Audio or Video, folders only, tap a folder name to enter it, tick the check box to use it

## Features

- Folder browser (internal and external storage, Show Root, Parent Folder, Select This Folder) plus the Android system folder picker
- Main list shows only audio files or only video files from the selected folder, with name, type, duration, size, artist, album, video thumbnail and playing status
- Bottom bar, always in this order: Search, Previous, Rewind, Play/Pause, Forward, Next, Settings
- Six sort orders (A to Z, Z to A, Largest, Smallest, Oldest, Newest), saved
- Search inside the selected folder only (can be turned off)
- Background playback (default OFF) with media notification, lock screen, Bluetooth and headset buttons. Video never keeps playing in the background.
- Rewind and forward interval you can set from 1 to 600 seconds
- Repeat Current / Off / All, whole-file loop, A-B loop, speed 0.5x to 3.0x
- Audio effects: Bass Boost, Equalizer with 10 presets, Virtualizer, Echo, Reverb, Treble, Vocal, Stereo Enhancement, Surround, Balance, Loudness, custom presets, Reset and Default
- Delete current file, select all, select multiple, delete selected (always asks first)
- Open With and Share from WhatsApp, Telegram, file managers, browsers and other apps (`content://` and `file://`)
- Full-screen and landscape video
- Diagnostic logs: view, start/stop, share, clear (stored only on the phone, rotated at 512 KB)
- About screen with a complete usage guide

### Long-press actions

| Button | Long press | Other way to do it |
| --- | --- | --- |
| Previous | Cycle repeat mode | Settings, Playback Options |
| Rewind | Set loop start, then loop end, then clear loop (A-B loop, separate from repeat) | Settings, Playback Options |
| Play/Pause | Media management menu | Settings, Media Management |
| Forward | Cycle playback speed | Settings, Playback Options |
| Next | Audio effects | Settings, Audio Effects |

Long press is also exposed to screen readers as a standard action, so TalkBack users never have to rely on it.

## Accessibility

Built for TalkBack, Jieshuo and other screen readers: English labels on every control, 48 dp or larger touch targets, announcements for playback state, repeat mode, speed, sorting, selection, search results and effect changes, no animated screen transitions, font scaling support, and light and dark themes.

## Technical architecture

Kotlin, Jetpack Compose, Material 3, AndroidX Media3 ExoPlayer and MediaSessionService, DataStore, Navigation Compose, Gradle Kotlin DSL.

Package `com.mirnasir.myaudiovideoplayer`:

- `ui/` Compose screens and the shared `MainViewModel`
- `navigation/` navigation graph
- `player/` the single shared `PlayerController` (ExoPlayer, loops, speed, repeat)
- `services/` `PlaybackService` (MediaSession and notification)
- `effects/` equalizer and system audio effects, plus a real-time PCM processor for echo, stereo, surround and balance
- `data/` models, settings (DataStore), media scanning (MediaStore and Storage Access Framework)
- `logging/` local rotating log
- `accessibility/` screen-reader announcements and formatting helpers

## Requirements

- Android 8.0 (API 26) or newer
- To build: JDK 17, Android SDK 34, Gradle 8.9 (GitHub Actions installs all of these for you)

## Upload to GitHub from an Android phone

1. In your phone browser open github.com and sign in. Tap **+**, then **New repository**. Name it `My-Audio-Video-Player`, keep it Private if you like, tap **Create repository**.
2. Extract `My-Audio-Video-Player.zip` on your phone with a file manager. You get one folder named `My-Audio-Video-Player`.
3. In the new repository tap **Add file**, then **Upload files**. Choose **all the files and folders from inside** the extracted folder (not the outer folder itself). The folders `.github`, `app` and `gradle` must be uploaded. If your browser cannot upload folders, use a GitHub app for Android that supports folder upload, or a desktop browser.
4. Check that `.github/workflows/build.yml` exists in the repository after upload. Hidden folders such as `.github` are sometimes skipped by file managers, so look for it carefully.
5. Tap **Commit changes**.

## Build the APK with GitHub Actions

The build starts by itself after every push. To start it manually:

1. Open the repository, tap **Actions**.
2. Choose **Build Android APK**, then **Run workflow**, then **Run workflow** again.
3. Wait until the run shows a green check (about 5 to 10 minutes the first time).

### Download the APK

1. Open the finished run.
2. Scroll to **Artifacts**.
3. Tap `My-Audio-Video-Player-debug-apk` to download a ZIP, extract it, and install the `.apk` (allow installs from your browser or file manager when Android asks).

If release secrets are configured you also get `My-Audio-Video-Player-release-apk`.

## Release signing (optional, recommended for updates)

Without secrets only the Debug APK is built. Debug APKs have a different package name (`.debug`) than release APKs.

To get a properly signed Release APK:

1. Create a keystore **once** (on a computer with Java, or any Android keytool app):

   ```
   keytool -genkeypair -v -keystore release.keystore -alias myplayer -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Convert it to text: `base64 -w 0 release.keystore > keystore.b64` (Linux/Mac) or use any Base64 encoder app.
3. In GitHub open **Settings**, **Secrets and variables**, **Actions**, **New repository secret**, and add four secrets:
   - `KEYSTORE_BASE64`: the full Base64 text
   - `KEYSTORE_PASSWORD`: the keystore password
   - `KEY_ALIAS`: the alias (`myplayer` in the example)
   - `KEY_PASSWORD`: the key password
4. Run the workflow again. The signed Release APK appears as an artifact.

### Keep the signing key safe

- Back up `release.keystore` and both passwords in at least two private places (for example a password manager and an offline copy).
- Never put the keystore or passwords in the repository, in chat messages, or in this ZIP. `.gitignore` already blocks `*.keystore` and `*.jks`.
- Android only installs updates signed with the **same key**. If you lose it, you cannot update the installed app and must uninstall it first.

## Troubleshooting

- **Workflow did not start:** check that `.github/workflows/build.yml` was uploaded.
- **Build failed:** open the failed step, read the red lines, and copy them when asking for help. Compile errors name the file and line.
- **No Release APK:** the four secrets are missing or one is empty.
- **App shows no files:** open Settings, Browse Folders and Files, allow media access, pick Audio or Video, open a folder and tap Select This Folder.
- **Folder is missing in the browser:** Android lists only folders that its media database knows about. Use **System Folder Picker** for any other folder.
- **Playback stops when the screen turns off:** turn on Background Playback in Settings. Video always pauses.
- **No notification:** allow notifications for the app in Android settings.

## Known Android platform limitations

- The folder browser is built from Android's media database, so folders without recognized media do not appear. The System Folder Picker covers those.
- Deleting files on Android 11 and newer always shows a system confirmation in addition to the app's own confirmation.
- Folders chosen with the system picker load duration and artist gradually, so those details can appear a moment after the names.
- Equalizer, Bass Boost, Virtualizer, Loudness and Reverb depend on the phone's audio hardware and are marked "not supported" if unavailable. Echo, Stereo, Surround and Balance are done inside the app and work with 16-bit PCM audio.
- AVI and some MKV or 3GP files play only if Android's decoders support their codecs.
- Notification seek buttons use ExoPlayer's default step; the in-app Rewind and Forward use your interval.
- Background playback on Android 14 and newer needs the notification to be allowed to be shown reliably.

## License

MIT, see `LICENSE`.
