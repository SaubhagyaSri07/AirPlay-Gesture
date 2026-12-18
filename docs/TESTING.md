# Test report: 0.6.2

What has been tested, on what, and what has not. Results on real phones are kept apart from results on the emulator.

| Phone | Android | Covers | Camera gestures | Notes |
|---|---|---|---|---|
| OnePlus Nord 5 | 16 | Proximity sensor | Not tested | Spotify, Apple Music and the built-in player work |
| Redmi Note 10 | 12 (MIUI 14) | Light sensor | Work | Its proximity sensor does not notice a hand |
| Poco M4 Pro | 13 | Not tested | Not tested | Target phone, checklist below |

## Automated unit tests: 75 of 75 pass
Cover counting (11), replay of covers recorded by hand (1), settings storage (4), calibration (7), light-sensor covers including a recording from a Redmi Note 10 (7), hand movements (17), posture guard (5), media key mapping (1), app choice and supported commands (10), noticing whether an app reacted (5), album and artist grouping (4), queue order (3). Android lint: 0 errors.

## Emulator, Android 17 (API 37)
The sensors were simulated. All passed.

| Test | Result |
|---|---|
| Media keys reach a real media session that is playing (next, previous, pause) | Received |
| Volume up, down, mute, unmute | Music stream changed |
| One, two and three covers | Play/pause, next, previous sent |
| 2 s cover, as in a pocket | Ignored |
| Cover while the phone is upright | Rejected |
| Another app in front | Gestures work |
| Screen off | Gestures work |
| Wake lock afterwards | Released |
| Notification permission denied | Detection still works |
| Calibration | Correct threshold, no stray command |
| App process killed | Detection back after 3 s |
| Rotation | No problem |
| Off button in the app and in the notification | Detection stops |
| Crashes | None |

The emulator had no Spotify or YouTube Music playback. The media session test used a small test player.

### Media sessions (M2), same emulator
| Test | Result |
|---|---|
| Read song, artist, length and state from a real media session | Correct |
| Next, previous, pause and play in the chosen app | Received |
| Command the app does not allow | Reported, nothing sent |
| Chosen app not active | Reported, nothing sent to another app |
| Song change shows up live | Yes |
| Simulated covers change the song in a test player | Yes |
| App that ignores media keys | Falls back to transport controls |
| App that never reacts | Reported as no response |
| Player open with nothing loaded | Ignored, so it cannot take commands meant for another app |
| Notification access removed while running | No crash, falls back to media keys |

Not tested: volume of music playing on another device, such as a speaker.

### Built-in player (M3), same emulator
Five generated songs with tags and artwork were copied to the emulator's Music folder.

| Test | Result |
|---|---|
| Title, artist, album, track number and artwork read from the files | Correct |
| Play, pause, next, previous, seek, shuffle, repeat modes | Correct |
| Play next, remove from queue, jump in queue | Correct |
| Reorder the queue, with shuffle on and off | Plays in the new order |
| Drag through a queue of 34 songs | Scrolls at both edges |
| Swipe a song left: add to playlist, delete | Correct |
| Delete refused in Android's dialog | Song stays |
| Delete allowed | File, queue entry, playlists and favourites updated |
| Remove from Favourites by swiping | File is kept |
| Missing file in the queue | Skipped, music continues |
| Playlists: create, rename, delete, order, no duplicates | Correct |
| Favourites: add, remove, newest first | Correct |
| Covers control the built-in player, in the background and with the screen off | Yes |
| The same without notification access | Yes |
| Notification shows song and controls | Yes |
| App swiped away while playing | Music and gestures continue |

Not tested: Bluetooth buttons, pausing for phone calls, unplugging headphones, very large libraries.
The playback tests in `music-engine` need at least three songs of ten seconds or more on the device, and are skipped otherwise.

### Light-sensor mode (0.4.0), same emulator
The proximity sensor was held still, as on the Redmi Note 10.

| Test | Result |
|---|---|
| Calibration when only the light changes | Switches to the light sensor |
| One, two and three covers | Recognised |
| Screen off | Recognised |
| Lamp switched off, then darkness | No gesture, shows "Too dark" |

### Themes (0.6.0), same emulator
Home, Library, player, Gestures and Settings were checked by eye in the light theme. Text contrast is 5.5 to 1 or better. The choice is kept after a restart, and Same as phone follows the system in both directions.
0.6.0 went black for a moment on every change on a Redmi Note 10, because Android restarted the screen. In 0.6.1 the screen is not restarted.

### Release build (0.6.2), same emulator
Shrinking the code first broke the camera: MediaPipe's logger looks itself up by class name. With that fixed, the hand model loads, the camera runs, and covers and the built-in player work. Photos of a palm, a fist and swipes in both directions are recognised in a build shrunk the same way. A real hand has not been in front of a release build yet.

### Camera gestures (0.5.0), same emulator
The recogniser was tested with photos of hands moved across camera-sized pictures.

| Test | Result |
|---|---|
| Open hand and fist in a photo, recognised by the real model | Correct |
| Photo held still, moved right, left and up | Right gesture each time |
| Empty picture | No hand |
| Camera permission asked for only when switched on | Yes |
| Camera works while another app is open | Stays on |
| Screen off | Stops within 0.2 s, fully closed within 3 s, and starts again with the screen |
| App killed shortly after leaving it | Cover gestures and camera resume, no crash |

The photo tests need `open_hand.jpg` and `fist.jpg` in `camera-engine/src/androidTest/assets`, which are not in the repository. Without them they are skipped.

Not tested: the case where Android refuses to restart the camera in the background. AIRPLAY should then ask to be opened.

## Redmi Note 10, Android 12, MIUI 14
- 0.3.1 installs and runs without crashes.
- Its proximity sensor is virtual (Elliptic Labs, ultrasound). It reported "far" once and never noticed a hand, including during three calibrations.
- Its light sensor fell from about 230 to 0 lux under a hand. Light-sensor mode was built from that recording.
- 0.4.0 by hand, after calibration chose the light sensor: 24 gestures recognised (17 single, 6 double, 1 triple), no crashes. Four of them were made within seconds of the screen going off. Longer screen-off periods were not tested.
- In about two places a further cover seems to have come just after the 0.8 s window. The Relaxed pace allows more time.
- 0.5.0 camera gestures by hand: all six work. The log has 7 palms, 2 fists, 2 swipes right, 1 left, 11 volume-up steps and 37 volume-down steps. No crashes and no camera failures.
- Attempts were not counted, so this is not an accuracy figure. Swipes have had little testing. The many volume-down steps may include hands being lowered or taken away.
- 0.5.0 problem: swiping the player down also covered the light sensor, which paused or resumed the music. The log shows two such covers while the page was swiped. 0.5.1 ignores gestures while AIRPLAY is touched and for 1.5 s after. Confirmed on the emulator, not yet on the phone.
- 0.5.1 problem: after opening and closing the player a few times with the swipe-down gesture, the screen stopped reacting. The player was still covering the screen but was not drawn, so it took every touch. This did not happen on the Android 17 emulator. 0.5.2 removes the swipe-down gesture.
- Processor use with the camera on was 24% of one core in a single reading. Battery use has not been measured.

## OnePlus Nord 5, Android 16: real hand covers, 2026-12-19
Sensor: tcs3720, reports only 0 or 5 cm, can wake the phone.

- The sensor registered 43 covers in about 2 minutes, with the screen on and off. No crashes.
- With the original 0.6 s window, 16 of 19 gestures were recognised. Three were split because the gaps between covers were 629 to 658 ms.
- The window is now 0.8 s. Replaying the same covers gives 19 of 19.
- What was intended is inferred from the rhythm of the covers, not from notes.
- One 2.9 s cover was ignored, as designed.
- The last 7 gestures were made with the screen off. All were recognised.
- Spotify was the app receiving media keys. YouTube Music was not installed.

Second round by hand, with the 0.8 s window:

- 5 double and 7 triple covers in a row, all recognised. Two doubles had gaps of 627 and 629 ms, which the old window would have split.
- Pocket: the cover made while putting the phone away was rejected because the phone was not face up. The sensor then stayed covered for about 72 s with no commands sent. A longer pocket test has not been done.

### M2 on the same phone
- Spotify: gestures work with the app chosen through notification access (0.2.0).
- Apple Music: 0.2.0 did not work. Android delivered the commands, but Apple Music ignored transport controls from AIRPLAY. It did obey a headset key sent from a computer.
- 0.2.1 sends headset keys first, checks for a reaction and falls back. Confirmed by hand: 4 gestures in Apple Music and 11 in Spotify, covering play/pause, next and previous. The app reacted every time, to the first method tried.

### Built-in player (0.3.1) on the same phone
- Swiping songs and dragging the queue work and feel good by hand.
- Not reported yet: Bluetooth buttons, unplugging headphones, scrolling the full library.

## Needs the Poco M4 Pro
- [ ] Installs and opens on Android 13
- [ ] Settings shows the proximity sensor. If its name contains Elliptic, use the light sensor
- [ ] Calibrate picks a sensor that works
- [ ] Hand gestures: each of the six, 10 times, in good light and in a dim room
- [ ] No hand gestures by accident during 10 minutes of normal use
- [ ] 20 single, 20 double and 20 triple covers: note how many are recognised
- [ ] Notification access can be granted, including the Restricted setting steps
- [ ] Spotify: play/pause, next, previous
- [ ] YouTube Music: play/pause, next, previous
- [ ] Library shows the songs on the phone, and they play
- [ ] Bluetooth buttons and lock-screen controls work
- [ ] Still works after 10 minutes with the screen off (tests MIUI's background limits)
- [ ] No false triggers during 10 minutes in a pocket
- [ ] Battery use over an hour with detection on, from the phone's battery screen

## Not tested
- A phone without a proximity sensor or accelerometer. The code handles both, but no such device was tried.
