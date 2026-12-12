# Chilly Board

A standalone VR soundboard for Meta Quest (Quest 2, 3, 3S and later). Kotlin, Jetpack Compose, native Android audio.

## Features

- Import WAV files with the system file picker; every sound gets its own pad.
- Play, stop, per-sound volume, loop, master volume, Stop All, search.
- Many sounds play at once. Volume, loop and stop act immediately.
- Rename, delete, clear library, optional key or controller-button shortcut per sound.
- Library, volumes, loop flags and shortcuts persist across restarts. Imported audio is copied into app-private storage.
- Supported WAV: PCM 8, 16, 24 and 32 bit, 32-bit float, mono or stereo (extra channels are dropped), 4 kHz to 192 kHz. Invalid files are rejected with a message.
- Settings: master and default volume, grid columns, low-latency mode, stop-when-paused, microphone input test, clear library.
- Audio focus is handled; sounds stop on focus loss and when the app is paused (configurable).

## Microphone and voice chat

`RECORD_AUDIO` is requested on first launch. It is used only by the optional input level meter in Settings, which measures samples and discards them. Nothing is recorded, stored or sent. Soundboard playback works without the permission.

Chilly Board does **not** inject sounds into other apps' voice chat. Android gives third-party apps no supported way to replace another app's microphone input, and Quest exposes no public API for it. Playback goes to the headset audio output only. The pad playback path is the only audio output the app implements.

## Build

GitHub Actions (`.github/workflows/build-apk.yml`) builds a debug APK on every push and uploads it as the `ChillyBoard-debug-apk` artifact. On failure, build reports are uploaded as `build-reports`.

Local build (JDK 17, Android SDK 34, Gradle 8.9 or newer):

    gradle assembleDebug

Output: `app/build/outputs/apk/debug/app-debug.apk`. You can also open the folder in Android Studio.

## Install on Quest

Enable developer mode, then:

    adb install -r app-debug.apk

Meta Quest Developer Hub or SideQuest also work. Launch it from Unknown Sources in the app library.

## Layout

    app/src/main/java/com/chillyboard/app
      MainActivity.kt, ChillyViewModel.kt
      audio/  AudioEngine, WavFile, MicMeter
      data/   SoundLibrary, StorageManager, SettingsStore, SoundEntry
      ui/     Theme, Components, SoundboardScreen, SettingsScreen, Dialogs, ChillyApp
