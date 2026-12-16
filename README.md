# HandSync — a robotic hand driven by hand movement

**Summary:** HandSync is a robotic hand that mirrors the movement of a human hand captured by a phone camera. The Android app tracks 21 hand landmarks on the device, converts them into five finger angles, and streams them over Bluetooth LE to an ESP32 that drives five servos through a PCA9685 board. The app is organised as six sections: live hand control, gesture recognition, Arabic finger spelling, team recognition, learning mode, and history with statistics. There is also a browser version of the same six sections. Everything runs on the phone; no image is uploaded. The team tested the live hand control on the physical build: a user makes a hand movement in front of the camera, and the robotic hand mirrors it.

---

## Overview

The project is a robotic hand that mimics the user's hand from a phone camera, with no laptop involved while it runs. All processing happens on the phone itself, and no image or data is uploaded anywhere.

- Published web version: <https://seif665.github.io/HandSync/>
- The original version, before the rebuild: <https://github.com/seif665/HandSync-original>

## Architecture

```
Phone camera (CameraX)
        │  video frames
        ▼
MediaPipe on the device
(Hand Landmarker / Gesture Recognizer)
        │  21 hand landmarks  →  a bend angle per finger (0–180)
        ▼
Control layer in the app
(manual arming + sending at 20 Hz + STOP when the hand is lost)
        │  Bluetooth LE: service FFE0 / characteristic FFE1
        ▼
ESP32  (firmware/handsync_esp32.ino)
        │  I2C
        ▼
PCA9685  →  5 servos: thumb, index, middle, ring, pinky
```

The original version relied on a laptop and an external camera; the current one runs on the phone alone.

## The six sections

| Section | What it does | Status |
|---|---|---|
| Live hand control | Reads the hand and sends the five angles to the ESP32, with manual arming and STOP on hand loss | Working and tested on the physical build: the user makes a hand movement in front of the camera, and the robotic hand mirrors it |
| Gesture recognition | Open palm, fist, victory, thumbs up, with a confidence score | Present in the app; not verified |
| Sign language assistant | Collects finger-spelled letters into a word and speaks it | Present in the app; not verified |
| Team recognition | Each member has a finger pattern; their name, number and photo appear | Present in the app; not verified |
| Learning mode | Shows a target gesture, judges the user's attempt, keeps the score | Present in the app; not verified |
| History and statistics | Every recognised gesture is saved on the phone with counts | Present in the app; not verified |

## Folder structure

```
.
├── android-native/          Android app (Kotlin)
│   ├── app/src/main/java/com/handsync/nativeapp/
│   │   ├── MainMenuActivity.kt      home screen with the six sections
│   │   ├── MainActivity.kt          live hand control + BLE
│   │   ├── GestureActivity.kt       gesture recognition
│   │   ├── SignActivity.kt          sign language assistant
│   │   ├── TeamActivity.kt          team recognition
│   │   ├── LearningActivity.kt      learning mode
│   │   ├── HistoryActivity.kt       history and statistics
│   │   ├── Esp32BleClient.kt        ESP32 connection
│   │   ├── HandAngles.kt            finger bend calculation
│   │   ├── FingerPattern.kt         finger patterns and stabilisation
│   │   ├── TeamRoster.kt            reads the team list
│   │   ├── SignAlphabet.kt          letters and word building
│   │   ├── HistoryStore.kt          saves the log
│   │   └── GestureLabels.kt         gesture display names
│   ├── app/src/main/assets/         models + team.json + signs.json
│   └── app/src/test/                unit tests
├── src/                     web version (React + Vite)
├── public/mediapipe/        wasm and model files, local to the site
├── firmware/                ESP32 sketch + wiring guide
├── docs/                    the built web app, published on GitHub Pages
├── prepare-assets.sh        copies the MediaPipe files into public/
└── CHANGES-android.md, CHANGES-web.md   change logs
```

## Building the Android app

Requirements: Android Studio (or the command line) + Android SDK 35 + JDK 17.

```bash
cd android-native
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleDebug          # output: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # unit tests
```

The current build targets the arm64 architecture only, to keep the file small. For a build that also runs on older devices, remove the `abiFilters` line from `app/build.gradle.kts`.

## Running the web app

```bash
npm install
./prepare-assets.sh     # copies the wasm and downloads the two models into public/mediapipe
npm run build           # output in dist/
npm run dev             # development on port 3000
```

The web version needs a camera and HTTPS (or localhost). Chrome on Android also supports Web Bluetooth, which is what the browser version of the hand control section needs.

## Hardware and wiring

| Part | Quantity |
|---|---|
| ESP32 DevKit | 1 |
| PCA9685 (16 channel, I2C) | 1 |
| MG996R or MG995 servo | 5 |
| 5–6 V supply with enough current for the servos (for example an LM2596 fed from 12 V) | 1 |
| Common ground between the supply, the PCA9685 and the ESP32 | — |

Wiring: `GPIO21 → SDA`, `GPIO22 → SCL`, `3V3 → VCC`, `GND → GND`, and the servos on channels 0 to 4 in this order: thumb, index, middle, ring, pinky.
Full details and safe calibration are in `firmware/README.md`. Do not run the servos while they are attached to the mechanism before the limits are calibrated.

## What has been tested

The team's test on the physical build:
- The team tested the live hand-control section on the physical build. When the user moves a hand in front of the camera, the robotic hand mirrors it. This is the team's hardware test, not a measurement we made.

What we verified ourselves:
- Android app: the build succeeds (`assembleDebug`), and 22 unit tests pass (gesture labels, finger patterns, the history log, letters and word building).
- Web version: the build succeeds, it was tried in Chrome, the model and wasm are served from the site itself with no CDN, and the README links to the published version.

## Honest notes

- The Arabic letter mapping in `android-native/app/src/main/assets/signs.json` is this project's own convention: one finger pattern per letter. It is not the official Arabic sign language chart, and it should be replaced with the official chart if one is available.
- Speaking the word depends on an Arabic voice being installed on the phone; without one the word still appears on screen and the app says so.
- The team list in `team.json` holds 18 real names with no numbers and no photos, plus four placeholder slots.
- The models used are from MediaPipe under the Apache-2.0 licence; their sources are listed in `android-native/README.md`.

## Team

@seif665  
@ahmedzaky74  
@cvzvt9whfc-png  
@ahmedhi853-dev  
@Ahmedelboghdadyy  
@Haneen-saad  
@raghadyousry137  
@Medo_Elsayed  
@mai-3ssam7  
@shadwaesam112-ctrl  
@me8553972_cmyk  
@HaneenRamadan01  
