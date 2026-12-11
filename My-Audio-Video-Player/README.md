# My Audio Video Player

**Developer:** Mir Nasir  
**Platform:** Android · Kotlin · Jetpack Compose · Material 3 · AndroidX Media3

A local-media player project prepared for GitHub-based Android builds. The current source includes a Compose interface, Media3 ExoPlayer playback, Android Open With / share intent entry points, system folder and file pickers, basic search over the loaded item list, playback controls, repeat mode, playback speed, a diagnostic log screen, and a GitHub Actions debug build workflow.

## Requirements

- Android Studio with JDK 17
- Android SDK Platform 35
- Gradle 8.9 (the included `gradlew` launcher delegates to an installed Gradle executable)
- Android device running Android 6.0 or newer for runtime testing

## Build

Open this folder in Android Studio and allow Gradle sync. From a terminal with Gradle 8.9 installed:

```bash
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

## GitHub mobile workflow

1. Create a repository on GitHub.
2. Upload the *contents* of `My-Audio-Video-Player` to the repository root (keep `.github/workflows/build.yml`).
3. Open the repository's **Actions** tab.
4. Select **Android Build**, then **Run workflow**; a push also triggers a build.
5. Open the completed run and download the `My-Audio-Video-Player-debug` artifact.

## Release signing

This archive intentionally contains no keystore or passwords. To publish updates, create and safely back up a signing keystore and keep the same key for every update. Store signing material in GitHub Secrets, never in source control. This initial workflow builds a debug APK only; release signing is not wired because no signing secrets are supplied. Add a Gradle signing configuration that reads secrets from environment variables before enabling release publication.

## Accessibility

Compose Material controls expose labels and standard semantics. The bottom controls are ordered Search, Previous, Rewind, Play/Pause, Forward, Next, Settings. Test with TalkBack and Jieshuo on a physical device; accessibility behavior can vary by Android/OEM version.

## Important implementation status and limitations

This is a functional starter project, not a verified implementation of every advanced feature in the supplied specification. In particular:

- The SAF folder picker obtains a persistent folder permission, but recursive folder enumeration, Show Root navigation, and a complete media library scanner are not implemented yet.
- Background playback service and MediaSession are present, but the UI currently uses its own in-activity ExoPlayer instance; the service is not yet connected to the UI controller. The Background Playback switch is a preference control only.
- Search filters the currently loaded item list; it is not a full folder index.
- Sort choices are exposed but are not yet applied to a scanned media collection.
- A-B looping, full queue management, file deletion workflows, and long-press action menus are not implemented.
- Audio effects are deliberately not represented as working controls. Device audio-effect APIs require session-bound implementation and device capability testing.
- Logs are currently in-memory and are not persisted, rotated, or automatically populated with full stack traces.
- Release signing is not configured. The workflow produces a debug artifact.
- Common media formats depend on Android/Media3 extractors and device codecs; AVI support is not guaranteed.
- Build compilation and device behavior have not been verified in this environment.

These limitations are stated explicitly rather than presenting placeholder controls as completed functionality. The project is intended as a clean base for iterative implementation and validation.
