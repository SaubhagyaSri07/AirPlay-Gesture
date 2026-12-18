# AIRPLAY: gesture music controller

Control music by passing a hand over the top of an Android phone.
Milestones M1 and M2 are done: proximity gestures, and control of any app that has an Android media session, such as Spotify or YouTube Music.

| Gesture | Default action |
|---|---|
| One cover | Play or pause |
| Two quick covers | Next track |
| Three quick covers | Previous track |

Each gesture can be changed to volume, mute or nothing. A proximity sensor cannot tell which way a hand moved.

## Install on the Poco M4 Pro

1. Copy `app/build/outputs/apk/debug/app-debug.apk` to the phone, open it and allow installs from that app.
   Over USB instead: enable USB debugging and **Install via USB** in Developer options, then run
   `~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk`.
2. Open AIRPLAY and tap **Turn on detection**.
3. In AIRPLAY's Settings tab, turn **Autostart** on and set **Battery saver** to **No restrictions**.
   Without these, MIUI is likely to stop detection in the background.
4. Start a song in Spotify or YouTube Music, lay the phone face up and cover the area next to the earpiece.
5. If covers are missed, run **Gestures > Calibrate**, then try the **Relaxed** pace.

## Choose the app to control

Open the **Apps** tab and tap **Open notification access**. AIRPLAY then shows the song that is playing and lets you
pick **Whatever is playing** or one app. If you pick one app, gestures never go to another.

Android 13 and later may show "Restricted setting" because the app was installed from a file:

1. Try the switch once, so Android shows the message.
2. Open AIRPLAY's app info, tap the three dots at the top right and choose **Allow restricted settings**.
3. Try the switch again.

Without access, gestures still work, and Android sends them to the app that played last.

## Permissions

| Permission | Why |
|---|---|
| Notifications | Shows that detection is on, with an off button. Optional. |
| Foreground service (special use) | Keeps detection running while other apps are open |
| Wake lock | Keeps the processor awake for at most 3 s after a cover, so gestures finish with the screen off |
| Notification access | Shows the current song and lets you choose the app. Optional. On Android 12 and later, AIRPLAY asks Android to send it no notifications; on older versions it ignores them. |
| Vibrate | Confirms a gesture |

There is no internet, camera or storage permission in this version.

## Build

Needs Android Studio and SDK platform 37.0.

    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    ./gradlew testDebugUnitTest :app:assembleDebug

Compose is pinned to BOM 2026.09.00 because BOM 2026.12.00 needs SDK 37.1.

## Modules

- `gesture-engine`: cover counting, calibration, posture guard, sensors. No UI.
- `media-controller`: finds media sessions, chooses the app, sends commands and volume changes.
- `data`: saved settings.
- `core-ui`: theme and shared components.
- `music-engine`: empty until the built-in player in M3.
- `app`: screens and the background service.

## Known limitations

- One cover acts after a delay (0.8 s by default), because a second cover might follow.
- With notification access, AIRPLAY checks that the app reacted and says so if it did not. Without access it cannot check.
- Apps without a media session cannot be controlled, and an app can refuse a command, for example during an advert.
- Some apps share artwork only as a link. AIRPLAY then shows a placeholder.
- Detection does not start by itself after a reboot. Open AIRPLAY once.
- If no music app has been used since a reboot, there may be nothing to receive a command.
- The release APK needs a signing key, which has not been created.
