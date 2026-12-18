# AIRPLAY: gesture music controller

Control music by passing a hand over the top of an Android phone.
It controls any app that has an Android media session, such as Spotify or Apple Music, and has its own player for music stored on the phone.

| Gesture | Default action |
|---|---|
| One cover | Play or pause |
| Two quick covers | Next track |
| Three quick covers | Previous track |

Each gesture can be changed to volume, mute or nothing. The sensors used cannot tell which way a hand moved.

Covers are noticed by the proximity sensor or, on phones where that only reacts to a head during a call, by the light
sensor. **Gestures > Calibrate** tests both with your hand and picks the one that works. The light sensor needs a lit room.

## Hand gestures with the camera

Turn on **Gestures > Use the front camera**, then hold your hand 20 to 40 cm above the phone in a lit room.

| Gesture | Default action |
|---|---|
| Open palm, held still | Play or pause |
| Closed fist, held still | Mute or unmute |
| Swipe right / left | Next / previous track |
| Move hand up / down | Volume up / down, and further while you keep moving |

- Pause briefly above the phone before you swipe or change the volume, and take your hand away between gestures.
- "Up" is towards the top of the phone.
- The phone must lie flat and still, unless you turn off **Only when lying face up**.
- Works in any app while the screen is on. The camera stops when the screen goes off.
- Pictures are checked on the phone with Google's MediaPipe, one at a time, and dropped. They are never saved or sent.
- The camera uses much more battery than the cover gestures, so it is off until you turn it on.

## Install on the Poco M4 Pro

1. Copy `app/build/outputs/apk/debug/app-debug.apk` to the phone, open it and allow installs from that app.
   Over USB instead: enable USB debugging and **Install via USB** in Developer options, then run
   `~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk`.
2. Open AIRPLAY and tap **Turn on detection**.
3. In AIRPLAY's Settings tab, turn **Autostart** on and set **Battery saver** to **No restrictions**.
   Without these, MIUI is likely to stop detection in the background.
4. Start a song in Spotify or YouTube Music, lay the phone face up and cover the area next to the earpiece.
5. If the circle never says **Covered**, run **Gestures > Calibrate** in a lit room. If some covers are missed, try the **Relaxed** pace.

## Choose the app to control

Open the **Apps** tab and tap **Open notification access**. AIRPLAY then shows the song that is playing and lets you
pick **Whatever is playing** or one app. If you pick one app, gestures never go to another.

Android 13 and later may show "Restricted setting" because the app was installed from a file:

1. Try the switch once, so Android shows the message.
2. Open AIRPLAY's app info, tap the three dots at the top right and choose **Allow restricted settings**.
3. Try the switch again.

Without access, gestures still work, and Android sends them to the app that played last.

## Play music stored on the phone

Open the **Library** tab and allow access to your music. AIRPLAY shows the songs Android has indexed, with the tags and
artwork inside the files. Copy music to the phone's `Music` folder to add it.

- Browse songs, albums, artists and playlists. Favourites is the first playlist.
- Swipe a song left to add it to a playlist or delete it. Deleting removes the file from the phone for good, and Android
  asks first. Inside a playlist or Favourites, the button only removes the song from that list.
- The menu next to a song also has Play next, Add to queue and Add to favourites.
- Tap the bar at the bottom for the full player: seek, shuffle, repeat, favourite and the queue.
- In the queue, drag the three lines to reorder songs, or swipe left to remove one. It always shows the real play order, also while shuffling.
- Music keeps playing in the background, with controls in the notification, on the lock screen and on Bluetooth devices.
- Gestures control the built-in player like any other app.

The theme can be Dark, Light or Same as phone, under **Settings > Theme**.

## Permissions

| Permission | Why |
|---|---|
| Notifications | Shows that detection is on, with an off button. Optional. |
| Music and audio | Plays the music on the phone. Only the Library tab needs it. |
| Camera | Sees hand gestures. Asked for only when you turn them on. |
| Foreground service (camera) | Keeps hand gestures working while other apps are open |
| Foreground service (media playback) | Keeps music playing in the background |
| Foreground service (special use) | Keeps detection running while other apps are open |
| Wake lock | Keeps the processor awake for at most 3 s after a cover, so gestures finish with the screen off |
| Notification access | Shows the current song and lets you choose the app. Optional. On Android 12 and later, AIRPLAY asks Android to send it no notifications; on older versions it ignores them. |
| Vibrate | Confirms a gesture |

There is no internet permission.

## Build

Needs Android Studio and SDK platform 37.0.

    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    ./gradlew testDebugUnitTest :app:assembleDebug

The hand model in `camera-engine/src/main/assets` is Google's MediaPipe gesture recognizer (Apache 2.0).

Compose is pinned to BOM 2026.09.00 because BOM 2026.12.00 needs SDK 37.1.

## Modules

- `gesture-engine`: cover counting, light-sensor covers, calibration, posture guard, sensors. No UI.
- `camera-engine`: hand tracking with CameraX and MediaPipe, and the rules that turn movement into gestures.
- `media-controller`: finds media sessions, chooses the app, sends commands and volume changes.
- `data`: saved settings, playlists and favourites (Room).
- `core-ui`: theme and shared components.
- `music-engine`: music library scanner, artwork and the Media3 playback service.
- `app`: screens and the background service.

## Known limitations

- One cover acts after a delay (0.8 s by default), because a second cover might follow.
- With notification access, AIRPLAY checks that the app reacted and says so if it did not. Without access it cannot check.
- Apps without a media session cannot be controlled, and an app can refuse a command, for example during an advert.
- Some apps share artwork only as a link. AIRPLAY then shows a placeholder.
- Detection does not start by itself after a reboot. Open AIRPLAY once.
- If no music app has been used since a reboot, there may be nothing to receive a command.
- The queue is not kept when Android stops the player. Playlists and favourites are.
- Deleting songs needs Android 11 or later.
- If a music file is moved or renamed, Android may treat it as a new song, and it drops out of playlists.
- Gestures rest while you touch AIRPLAY's own screen. In other apps AIRPLAY cannot see touches, so a hand using the screen of a phone lying flat can trigger a gesture.
- With the light sensor, gestures do not work in the dark, and someone's shadow can trigger them.
- If Android stops AIRPLAY in the background, hand gestures may pause until you open the app again. Cover gestures resume by themselves.
- AIRPLAY needs Android 9 or later and a 64-bit ARM phone.
- The release APK needs a signing key, which has not been created.
