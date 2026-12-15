# HANDSYNC AI — Android Native

A native Kotlin app that uses CameraX and the MediaPipe Hand Landmarker to process the hand locally, and talks to the ESP32 hand over BLE. The UUIDs and motor messages match `firmware/handsync_esp32.ino` in the repository root.

## Android Studio setup

1. Install Android Studio and Android SDK Platform 35.
2. The MediaPipe models `hand_landmarker.task` and `gesture_recognizer.task` are bundled in `app/src/main/assets/`.
3. Open the `android-native` folder in Android Studio and wait for the Gradle sync.
4. Connect a real Android phone over USB with Developer options and USB debugging enabled.
5. Run the app and grant the Camera and Nearby devices permissions.
6. Connect to `HANDSYNC-ESP32`, then start the camera. The motor arming button does nothing until BLE is connected and a hand is visible.

## Building a test APK

```bash
cd android-native
./gradlew assembleDebug
```

This produces the test APK at `app/build/outputs/apk/debug/app-debug.apk`. The build needs the Android SDK and a JDK installed. Use **Build > Build APK(s)** in Android Studio if the SDK is not available on the command line.

## BLE protocol

- Service: `0000ffe0-0000-1000-8000-00805f9b34fb`
- Write characteristic: `0000ffe1-0000-1000-8000-00805f9b34fb`
- Movement packet: `thumb,index,middle,ring,pinky`, for example `0,35,90,120,45`
- Stop: `{"command":"STOP"}`

## Safety

Physical output starts disarmed. Losing the hand sends STOP and drops the arming. For the first test, disconnect the servo horns from the fingers and calibrate the servo limits and the power supply before attaching them to the mechanism.

## Models and licences

- `gesture_recognizer.task` and `hand_landmarker.task` come from the MediaPipe models published by Google, under the Apache-2.0 licence.
- The app runs both models on the device; no image or landmark leaves the phone.
