<div align="center">

# AIRPLAY

**Your Music. Your Movement. Zero Touch.**

Control the music on your Android phone by moving your hand above it.

[![CI](https://github.com/SaubhagyaSri07/airplay-gesture-controller/actions/workflows/ci.yml/badge.svg)](https://github.com/SaubhagyaSri07/airplay-gesture-controller/actions/workflows/ci.yml)
![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
[![Download](https://img.shields.io/github/v/release/SaubhagyaSri07/airplay-gesture-controller?label=Download&color=F0A860)](https://github.com/SaubhagyaSri07/airplay-gesture-controller/releases/latest)
[![MIT licence](https://img.shields.io/badge/Licence-MIT-blue)](LICENSE)

<img src="docs/screenshots/home.png" width="19%" alt="Home screen with the current song and gesture status"> <img src="docs/screenshots/library.png" width="19%" alt="Library of songs on the phone"> <img src="docs/screenshots/player.png" width="19%" alt="Player with queue"> <img src="docs/screenshots/gestures.png" width="19%" alt="Gesture settings"> <img src="docs/screenshots/library-light.png" width="19%" alt="Library in the light theme">

</div>

## What it does

- **Cover gestures.** Pass your hand over the top of the phone once, twice or three times. Uses very little battery and works with the screen off.
- **Hand gestures.** The front camera recognises swipes, an open palm, a fist, and your hand moving up or down.
- **Works with your music app.** Controls Spotify, Apple Music and any other app with an Android media session.
- **Built-in player.** Plays the music stored on your phone, with playlists, favourites and a queue you can rearrange.
- **Private by design.** AIRPLAY has no internet permission. Camera pictures are checked on the phone and never saved.

> **Status:** beta. Used by hand on a OnePlus Nord 5 (Android 16) and a Redmi Note 10 (Android 12). See the [test report](docs/TESTING.md) for what has and has not been tested.

## Gestures

Every gesture can be given another action, or switched off.

| Cover the top of the phone | Default action |
|---|---|
| Once | Play or pause |
| Twice, quickly | Next track |
| Three times, quickly | Previous track |

| Hand above the camera | Default action |
|---|---|
| Open palm, held still | Play or pause |
| Closed fist, held still | Mute or unmute |
| Swipe right or left | Next or previous track |
| Move up or down | Volume up or down, further while you keep moving |

**Covers** use the proximity sensor. On some phones that sensor only notices a head during a call, so AIRPLAY can use the
light sensor instead. **Gestures > Calibrate** tries both with your hand and picks the one that works.

**Hand gestures** need a lit room. Hold your hand 20 to 40 cm above the phone, pause briefly before you swipe, and take
your hand away between gestures. The camera runs only while the screen is on.

To avoid accidents, gestures are ignored while the phone is in a pocket, being moved, or being touched inside AIRPLAY.

## Install

1. Download the APK from the [latest release](https://github.com/SaubhagyaSri07/airplay-gesture-controller/releases/latest) on your phone, open it and allow the installation.
2. Open AIRPLAY and tap **Turn on detection**.
3. In **Gestures**, run **Calibrate** in a lit room.
4. On Xiaomi, Redmi and Poco phones, open AIRPLAY's **Settings**, turn **Autostart** on and set **Battery saver** to **No restrictions**. Otherwise the phone may stop detection in the background.

### Choose which app to control

Open **Apps** and allow notification access. Android shares what is playing only with apps that have it. AIRPLAY then
shows the current song and lets you follow whatever is playing, or pick one app.

If Android 13 or later says **Restricted setting**, try the switch once, then open AIRPLAY's app info, tap the three dots
at the top right and choose **Allow restricted settings**.

## Permissions

AIRPLAY works without any of the optional ones. Each is asked for only when its feature needs it.

| Permission | Why | |
|---|---|---|
| Notification access | See the current song and choose the app to control. On Android 12 and later, AIRPLAY asks to receive no notifications. | Optional |
| Music and audio | Play the music on the phone | Optional |
| Camera | Recognise hand gestures | Optional |
| Notifications | Show that detection is on, with an off button | Optional |
| Foreground services, wake lock, vibrate | Keep detection and music running, and confirm gestures | Automatic |

## Build

You need Android Studio and SDK platform 37.0.

```bash
git clone https://github.com/SaubhagyaSri07/airplay-gesture-controller.git
cd airplay-gesture-controller
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew testDebugUnitTest :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. The `JAVA_HOME` line is for macOS; elsewhere, use JDK 21 or later.

<details>
<summary><b>Release build</b></summary>

A release is about a third smaller and must be signed with your own key. Create one once, outside the project:

```bash
"$JAVA_HOME/bin/keytool" -genkeypair -v -keystore ~/airplay-release.jks -alias airplay -keyalg RSA -keysize 4096 -validity 10000
```

Back up the key and its password. Without them, installed copies can never be updated. Then, on macOS:

```bash
scripts/release.sh ~/airplay-release.jks
```

The script asks for the password and writes the signed APK to `release/`. A release cannot be installed over a debug
build, because the two are signed differently.

</details>

## How it is built

Kotlin, Jetpack Compose and Material 3, with Media3, CameraX, MediaPipe, Room and DataStore.

```mermaid
flowchart LR
    S[Proximity or light sensor] --> G[gesture-engine]
    C[Front camera] --> H[camera-engine]
    G --> A[app: GestureService]
    H --> A
    A --> M[media-controller]
    M --> X[Spotify and other apps]
    M --> P[music-engine]
```

| Module | Responsibility |
|---|---|
| `app` | Screens and the background service that connects gestures to music |
| `gesture-engine` | Counts covers, calibrates the sensors and checks how the phone lies |
| `camera-engine` | Tracks the hand and turns its movement into gestures |
| `media-controller` | Finds media sessions, sends commands and checks that the app reacted |
| `music-engine` | Scans the music library and plays it in the background |
| `data` | Settings, playlists and favourites |
| `core-ui` | Theme and shared components |

The rules that recognise gestures are plain Kotlin without Android code. They are tested with recordings from real phones.

## Known limitations

- One cover acts after a short delay (0.8 s by default), because a second cover might follow.
- The light sensor does not work in the dark, and someone's shadow can trigger it.
- The camera uses noticeably more battery than covers. It is off until you turn it on.
- AIRPLAY cannot see touches in other apps. If you use the screen of a phone lying flat, your hand can trigger a gesture.
- Apps without a media session cannot be controlled, and an app can refuse a command, for example during an advert.
- Detection does not start by itself after the phone restarts. Open AIRPLAY once.
- The queue is lost when Android stops the player. Playlists and favourites are kept.
- Deleting songs needs Android 11 or later. Only 64-bit ARM phones are supported.

## Licence

AIRPLAY is available under the [MIT licence](LICENSE). The hand tracking model is Google's and keeps its own licence, see below.

## Credits

Hand tracking uses Google's [MediaPipe Gesture Recognizer](https://ai.google.dev/edge/mediapipe/solutions/vision/gesture_recognizer) model, under the Apache 2.0 licence.

AIRPLAY is an independent project. It is not affiliated with, or endorsed by, Apple Inc. or its AirPlay technology, nor any of the music services named here.
