<p align="center">
  <img src="docs/images/PAwMusic.png" alt="PAwMusic logo" width="160">
</p>

<h1 align="center">PAwMusic</h1>

<p align="center"><strong>Your local music player</strong></p>

<p align="center">
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.5.0"></a>
  <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>
  <a href="https://m3.material.io/"><img src="https://img.shields.io/badge/Material%203-Design-6750A4" alt="Material 3"></a>
  <a href="https://developer.android.com/"><img src="https://img.shields.io/badge/Min%20SDK-26-3DDC84?logo=android&logoColor=white" alt="Min SDK 26"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License"></a>
</p>

<p align="center">An offline, ad-free Android music player for audio files in a folder you choose.</p>

## Quick links

[Features](#features) · [Screenshots](#screenshots) · [Download](#download) · [Build](#build)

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
| Player UI | When a track is selected, a mini-player sits at the bottom with artwork, title, artist, and transport controls. Tap it or swipe up to open an animated, bottom-sheet-style expanded player; swipe down or press Back to collapse it. |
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

The release merged manifest declares these `<uses-permission>` entries. Permissions contributed by libraries are identified below.

| Permission | Why it is present |
| --- | --- |
| `android.permission.FOREGROUND_SERVICE` | Declared by PAwMusic so its playback service can run in the foreground. |
| `android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Declared by PAwMusic for the service's media-playback foreground-service type. |
| `android.permission.POST_NOTIFICATIONS` | Declared by PAwMusic; requested at runtime on Android 13 and later so the playback notification can be shown. |
| `android.permission.ACCESS_NETWORK_STATE` | Added by Media3 ExoPlayer. PAwMusic does not declare `INTERNET` or use network services. |
| `android.permission.WAKE_LOCK` | Added by Media3 ExoPlayer for background playback. |
| `com.pawmusic.player.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by AndroidX Core as a signature-level permission for internal dynamic receivers; it is not a user-granted permission. |

The manifest also sets component-level permission gates: `android.permission.BLUETOOTH_PRIVILEGED` on Media3's Bluetooth validation activity and `android.permission.DUMP` on AndroidX ProfileInstaller's receiver. These are not `<uses-permission>` requests made by PAwMusic.

Folder access is granted by Android's document picker for the folder the user chooses. PAwMusic does not request broad storage or media-library permissions. The project includes no ad or analytics SDK.

## Download
<h2 align="center">Download</h2>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Paban-Bhandari/PAwMusic">
    <img src="https://github.com/ImranR98/Obtainium/blob/main/assets/graphics/badge_obtainium.png" alt="Get PAwMusic on Obtainium" height="60">
  </a>
  <a href="https://github.com/Paban-Bhandari/PAwMusic/releases/latest">
    <img src="https://img.shields.io/badge/Get%20it%20on-GitHub-181717?style=for-the-badge&logo=github" alt="Get PAwMusic on GitHub" height="40">
  </a>
</p>

<p align="center">Requires Android 8.0 (API 26) or later.</p>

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
- Possible future work (not implemented): playlist support.

## License and author

PAwMusic is licensed under the [MIT License](LICENSE).

Author: **Paban**.
