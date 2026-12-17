<div align="center">

# 🦾 HandSync

**A standalone robotic hand driven in real time by human hand movement — powered entirely on-device.**

[![Live Web Demo](https://img.shields.io/badge/Live_Demo-GitHub_Pages-2ea44f?style=for-the-badge&logo=githubpages&logoColor=white)](https://seif665.github.io/HandSync/)
[![Android](https://img.shields.io/badge/Android-Kotlin_%7C_SDK_35-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#building-the-android-app)
[![Web](https://img.shields.io/badge/Web-React_%2B_Vite-61DAFB?style=for-the-badge&logo=react&logoColor=black)](#running-the-web-app)
[![Hardware](https://img.shields.io/badge/Hardware-ESP32_%2B_PCA9685-E7352C?style=for-the-badge&logo=espressif&logoColor=white)](#hardware--wiring)
[![AI](https://img.shields.io/badge/Vision-MediaPipe_On--Device-0097A7?style=for-the-badge&logo=google&logoColor=white)](#system-architecture)

[Overview](#overview) • [Architecture](#system-architecture) • [App Modules](#application-modules) • [Setup](#getting-started) • [Hardware](#hardware--wiring) • [Testing](#testing--verification) • [Team](#team)

</div>

---

## Overview

**HandSync** is a robotic hand system that mirrors a user's hand movements captured directly through a smartphone camera — **with no laptop required at runtime**.

The Android application tracks **21 hand landmarks** locally on the device using MediaPipe, converts them into **five finger bend angles (0–180°)**, and streams them over **Bluetooth Low Energy (BLE)** to an **ESP32**, which drives five servo motors through a **PCA9685** PWM driver board.

- **100% On-Device & Private:** All computer vision processing runs locally on the phone; no images or data are uploaded anywhere.
- **Cross-Platform:** Available as a native Kotlin Android app and a self-hosted browser version with the same six modules.
- **Hardware-Validated Core:** Live hand control has been tested on the physical build — moving a hand in front of the camera causes the robotic hand to mirror it in real time.

> [!NOTE]
> **Links & History**
> - **Published Web Version:** [seif665.github.io/HandSync](https://seif665.github.io/HandSync/)

---

## System Architecture

```mermaid
flowchart TD
    A["📱 Phone Camera<br/>(CameraX)"] -->|Video Frames| B["🧠 MediaPipe On-Device<br/>(Hand Landmarker / Gesture Recognizer)"]
    B -->|"21 Landmarks → 5 Finger Bend Angles (0–180°)"| C["⚙️ App Control Layer<br/>(Manual Arming • 20 Hz Streaming • Auto-STOP on Hand Loss)"]
    C -->|"Bluetooth LE<br/>Service: FFE0 / Char: FFE1"| D["🔌 ESP32<br/>(firmware/handsync_esp32.ino)"]
    D -->|I2C Bus| E["🎛️ PCA9685<br/>(16-Channel PWM Driver)"]
    E -->|Channels 0–4| F["🦾 5 Servos<br/>Thumb • Index • Middle • Ring • Pinky"]
```

---

## Application Modules

Both the native Android app and the web version are organized into six functional sections:

| Module | Description | Status |
| :--- | :--- | :--- |
| **Live Hand Control** | Tracks hand landmarks and streams 5 finger angles to the ESP32 at 20 Hz, with manual arming and automatic `STOP` when hand tracking is lost. | ✅ **Tested on physical build** *(robotic hand mirrors user movement)* |
| **Gesture Recognition** | Detects open palm, fist, victory, and thumbs-up gestures with live confidence scores. | 🟡 Present in app; not verified |
| **Sign Language Assistant** | Assembles finger-spelled Arabic letters into words and speaks them aloud. | 🟡 Present in app; not verified |
| **Team Recognition** | Maps unique finger patterns to team members and displays their name, number, and photo. | 🟡 Present in app; not verified |
| **Learning Mode** | Displays a target gesture, evaluates the user's attempt, and tracks the score. | 🟡 Present in app; not verified |
| **History & Statistics** | Logs every recognized gesture locally on the phone with usage counts. | 🟡 Present in app; not verified |

---

## Repository Structure

```text
.
├── android-native/                      # Native Android application (Kotlin)
│   ├── app/src/main/java/com/handsync/nativeapp/
│   │   ├── MainMenuActivity.kt          # Home screen with the six modules
│   │   ├── MainActivity.kt              # Live hand control + BLE streaming
│   │   ├── GestureActivity.kt           # Gesture recognition
│   │   ├── SignActivity.kt              # Sign language assistant
│   │   ├── TeamActivity.kt              # Team recognition
│   │   ├── LearningActivity.kt          # Learning mode
│   │   ├── HistoryActivity.kt           # History and statistics
│   │   ├── Esp32BleClient.kt            # ESP32 BLE communication client
│   │   ├── HandAngles.kt                # Finger bend angle calculation
│   │   ├── FingerPattern.kt             # Finger patterns and stabilization
│   │   ├── TeamRoster.kt                # Team list loader
│   │   ├── SignAlphabet.kt              # Letter mapping and word building
│   │   ├── HistoryStore.kt              # Local gesture log persistence
│   │   └── GestureLabels.kt             # Gesture display names
│   ├── app/src/main/assets/             # MediaPipe models, team.json, signs.json
│   └── app/src/test/                    # Unit tests
├── src/                                 # Web application (React + Vite)
├── public/mediapipe/                    # Self-hosted MediaPipe WASM and model files
├── firmware/                            # ESP32 firmware sketch & wiring guide
├── docs/                                # Production web build (GitHub Pages)
├── prepare-assets.sh                    # Copies WASM & downloads models into public/
├── CHANGES-android.md                   # Android changelog
└── CHANGES-web.md                       # Web changelog
```

---

## Getting Started

### Building the Android App

**Requirements:** Android Studio (or Gradle CLI), **Android SDK 35**, and **JDK 17**.

```bash
cd android-native
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# Build debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug

# Run unit tests
./gradlew testDebugUnitTest
```

> [!TIP]
> The current build targets **`arm64`** only to keep the APK size compact. To support older 32-bit devices, remove the `abiFilters` line in `android-native/app/build.gradle.kts`.

### Running the Web App

```bash
npm install
./prepare-assets.sh     # Copies WASM and downloads the two models into public/mediapipe
npm run build           # Production output in dist/
npm run dev             # Local development server on port 3000
```

> [!NOTE]
> The browser version requires camera access over **HTTPS** (or `localhost`). To use the **Live Hand Control** module from a browser, use **Chrome on Android** (or another browser with Web Bluetooth support).

---

## Hardware & Wiring

### Bill of Materials (BOM)

| Component | Quantity | Notes |
| :--- | :---: | :--- |
| **ESP32 DevKit** | 1 | Runs `firmware/handsync_esp32.ino` |
| **PCA9685 (16-Channel, I2C)** | 1 | Drives the 5 servo channels |
| **MG996R or MG995 Servo** | 5 | One per finger |
| **5–6 V Power Supply** | 1 | High-current supply for servos (e.g., LM2596 buck converter fed from 12 V) |
| **Common Ground** | — | Shared `GND` connecting the power supply, PCA9685, and ESP32 |

### Pinout & Channel Mapping

<table>
<tr>
<th align="left">ESP32 ↔ PCA9685 (I2C)</th>
<th align="left">PCA9685 Servo Channels</th>
</tr>
<tr>
<td>

| ESP32 Pin | PCA9685 Pin |
| :--- | :--- |
| `GPIO21` | `SDA` |
| `GPIO22` | `SCL` |
| `3V3` | `VCC` |
| `GND` | `GND` |

</td>
<td>

| Channel | Finger |
| :---: | :--- |
| `0` | Thumb |
| `1` | Index |
| `2` | Middle |
| `3` | Ring |
| `4` | Pinky |

</td>
</tr>
</table>

> [!CAUTION]
> **Do not power or run the servos while attached to the hand mechanism before calibrating their angle limits.** Refer to [`firmware/README.md`](firmware/README.md) for full wiring instructions and safe calibration steps.

---

## Testing & Verification

### Physical Hardware Test (Team)
- The team verified the **Live Hand Control** module on the physical robotic hand build: hand movements performed in front of the phone camera are mirrored in real time by the robotic hand. *(Reported from the team's hardware test rather than an automated benchmark.)*

### Software Verification
- **Android App:** `assembleDebug` builds cleanly, and **22 unit tests pass** covering gesture labels, finger patterns, local history logging, letter mapping, and word building.
- **Web App:** Production build succeeds, verified in Chrome with all MediaPipe WASM binaries and models served locally (no external CDN dependency), and deployed live to GitHub Pages.

---

## Known Limitations & Honest Notes

- **Custom Arabic Sign Mapping:** The Arabic letter mapping in `android-native/app/src/main/assets/signs.json` uses a project-specific convention (one finger pattern per letter) rather than an official Arabic Sign Language chart. Replace it with an official chart if available.
- **Arabic Text-to-Speech Dependency:** Speaking assembled words requires an Arabic voice pack installed on the Android device. If unavailable, the app still displays the word on screen and notifies the user.
- **Team Roster Data:** `team.json` currently contains 18 real member names (without phone numbers or photos) alongside 4 placeholder slots.
- **Model Licensing:** The bundled MediaPipe models are distributed under the **Apache-2.0 License**. Full model attributions and sources are listed in [`android-native/README.md`](android-native/README.md).

---

## Team

| # | GitHub Username | Profile Link |
| :---: | :--- | :--- |
| 1 | `@seif665` | [github.com/seif665](https://github.com/seif665) |
| 2 | `@ahmedzaky74` | [github.com/ahmedzaky74](https://github.com/ahmedzaky74) |
| 3 | `@cvzvt9whfc-png` | [github.com/cvzvt9whfc-png](https://github.com/cvzvt9whfc-png) |
| 4 | `@ahmedhi853-dev` | [github.com/ahmedhi853-dev](https://github.com/ahmedhi853-dev) |
| 5 | `@Ahmedelboghdadyy` | [github.com/Ahmedelboghdadyy](https://github.com/Ahmedelboghdadyy) |
| 6 | `@Haneen-saad` | [github.com/Haneen-saad](https://github.com/Haneen-saad) |
| 7 | `@raghadyousry137` | [github.com/raghadyousry137](https://github.com/raghadyousry137) |
| 8 | `@mai-3ssam7` | [github.com/mai-3ssam7](https://github.com/mai-3ssam7) |
| 9 | `@shadwaesam112-ctrl` | [github.com/shadwaesam112-ctrl](https://github.com/shadwaesam112-ctrl) |
| 10 | `@HaneenRamadan01` | [github.com/HaneenRamadan01](https://github.com/HaneenRamadan01) |
| 11 | `@Medo_Elsayed` | [github.com/Medo_Elsayed](https://github.com/Medo_Elsayed) |
| 12 | `@me8553972_cmyk` | [github.com/me8553972_cmyk](https://github.com/me8553972_cmyk) |
| 13 | `@samehsalama-ai` | [github.com/samehsalama-ai](https://github.com/samehsalama-ai) |
| 14 | `@i-omar1` | [github.com/i-omar1](https://github.com/i-omar1) |
| 15 | `@engahmedsabry327-lgtm` | [github.com/engahmedsabry327-lgtm](https://github.com/engahmedsabry327-lgtm) |
| 16 | `@mazenshokry877-alt` | [github.com/mazenshokry877-alt](https://github.com/mazenshokry877-alt) |
| 17 | `@elshazily` | [github.com/elshazily](https://github.com/elshazily) |
| 18 | `@AbdelrahmanAli-lgtm` | [github.com/AbdelrahmanAli-lgtm](https://github.com/AbdelrahmanAli-lgtm) |
| 19 | `@adam20070707wael-a11y` | [github.com/adam20070707wael-a11y](https://github.com/adam20070707wael-a11y) |
