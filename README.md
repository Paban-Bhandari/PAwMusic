<p align="center">
  <img src="docs/images/PAwMusic.png" alt="PAwMusic logo" width="160">
</p>

<h1 align="center">PAwMusic</h1>

<p align="center"><strong>Your local music player</strong></p>

<p align="center">An offline, ad-free Android music player for audio files in a folder you choose.</p>

## Quick links

[Features](#features) · [Screenshots](#screenshots) · [Download](#download) · [Build](#build)

## Badges

[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Material 3](https://img.shields.io/badge/Material%203-Design-6750A4)](https://m3.material.io/)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-26-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

## About

I built PAwMusic because many music players I tried were full of ads. I wanted a simple player for music stored on my device. PAwMusic reads from a folder you select with Android's system picker and is designed to work offline. It includes no ads or analytics.

## Screenshots

<table>
  <tr>
    <td align="center" width="33.33%">
      <img src="docs/images/launching.jpg" alt="PAwMusic launch screen" width="100%">
      <br><strong>Launch screen</strong>
    </td>
    <td align="center" width="33.33%">
      <img src="docs/images/homescreen.png" alt="PAwMusic music library" width="100%">
      <br><strong>Music library</strong>
    </td>
    <td align="center" width="33.33%">
      <img src="docs/images/player.png" alt="PAwMusic expanded player" width="100%">
      <br><strong>Expanded player</strong>
    </td>
  </tr>
</table>

## Features

| Area | What it does |
| --- | --- |
| Library | Select one folder through the Storage Access Framework. PAwMusic remembers read access, lists audio files directly in that folder, and shows title, artist, duration, and embedded album art (or a placeholder). It caches the song list and supports manual refresh and pull-to-refresh. |
| Search and sort | Search by title or artist. Sort by title, artist, duration, or date modified, in either direction. The sort choice is saved. Search filters the visible list without changing the playback queue. |
| Playback | Previous, play/pause, next, seeking with elapsed and total time, shuffle, and repeat-one. Changing the sorted list updates the queue while preserving the current track. |
| Background | Media3 playback service with a media notification and system media controls. Media3 manages audio focus; playback also handles the system's headphone-unplug event. |

## Tech stack

| Technology | Version or configuration |
| --- | --- |
| Kotlin | 2.5.0 |
| Java compile target | 17 |
| Gradle daemon JVM | 25 |
| Android Gradle Plugin | 9.5.3 |
| Gradle wrapper | 9.9.4 |
| Android SDK | Min 26, compile 36, target 36 |
| Jetpack Compose BOM | 2026.06.01 |
| AndroidX Activity Compose | 1.13.1 |
| AndroidX Lifecycle Compose | 2.10.0 |
| AndroidX DataStore Preferences | 1.3.0 |
| Coil Compose | 3.5.0 |
| Media3 ExoPlayer and Session | 1.11.2 |
| Material 3, Compose UI, and icons | Versions managed by the Compose BOM |
| JUnit | 4.13.2 |

## Architecture

The app uses Compose screens backed by ViewModels and `StateFlow`. `PlayerViewModel` sends UI actions through `PAwMusicController`, which connects to the `MediaSessionService`; the service owns ExoPlayer. The library scanner uses the Storage Access Framework and performs scanning on an IO dispatcher. Preferences and the cached song list are stored with DataStore.

```text
app/src/main/java/com/pawmusic/player/
├── data/       # SAF scanner, cache, DataStore, and models
├── player/     # MediaController connection and queue synchronization
├── service/    # MediaSessionService and ExoPlayer
└── ui/
    ├── folder/
    ├── library/
    ├── player/
    ├── components/
    └── theme/
```

```mermaid
flowchart LR
    UI[Compose UI] --> VM[Folder, Library, and Player ViewModels]
    VM --> SAF[SAF folder picker and scanner]
    VM --> DS[Preferences DataStore]
    PVM[PlayerViewModel] --> Controller[PAwMusicController]
    Controller --> MC[MediaController]
    MC <--> Service[MediaSessionService]
    Service --> ExoPlayer
    Service -. notification and system media controls .-> Android[Android system]
```

## Permissions and privacy

The merged debug manifest declares the following permissions. The AndroidX signature permission is app-internal; it is not a user-granted permission.

| Permission | Why it is present |
| --- | --- |
| `android.permission.FOREGROUND_SERVICE` | Allows the playback service to run in the foreground. |
| `android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Declares the foreground service's media-playback type. |
| `android.permission.POST_NOTIFICATIONS` | Allows the playback notification on Android 13 and later; the app requests this permission at runtime on those versions. |
| `android.permission.ACCESS_NETWORK_STATE` | Added by Media3 ExoPlayer. The app does not declare `INTERNET` or use network services. |
| `android.permission.WAKE_LOCK` | Added by Media3 ExoPlayer for background playback. |
| `com.pawmusic.player.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Signature-level permission added by AndroidX Core for internal, non-exported dynamic receivers. |

Folder access is granted by Android's document picker for the folder the user chooses. PAwMusic does not request broad storage or media-library permissions. The project includes no ad or analytics SDK.

## Download

Check [GitHub Releases](https://github.com/Paban-Bhandari/PAwMusic/releases) for installable builds when they are published.

## Build

### Requirements

- Android Studio with Android SDK Platform 36 installed
- Gradle daemon JVM 25 (configured by the project; Java compilation targets 17)
- The included Gradle wrapper (Gradle 9.9.4)

### Clone and open

```bash
git clone https://github.com/Paban-Bhandari/PAwMusic.git
cd PAwMusic
```

Open the project folder in Android Studio and sync the Gradle project.

### Gradle commands

On Windows:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

On macOS or Linux:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Known limitations and roadmap

- The scanner lists audio files directly inside the selected folder; it does not scan subfolders.
- When a cached list exists, it is shown at startup. Use pull-to-refresh or **Refresh** to scan the folder for changes; the app does not automatically rescan on resume.
- Files that cannot provide a usable duration or readable metadata are skipped. Actual playback support depends on the device's available decoders.
- Possible future work (not implemented): automatic rescanning on resume and playlist support.

## License and author

PAwMusic is licensed under the [MIT License](LICENSE).

Author: **Paban**.
