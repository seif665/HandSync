# HANDSYNC AI — Android app changes (15 Dec 2026)

Built and verified with `./gradlew assembleDebug` and `./gradlew testDebugUnitTest`
(Android SDK 35, build-tools 35.0.0, JDK 17, Gradle 8.13 from the project wrapper).

## Added
- `MainMenuActivity` — new launcher home screen with six sections:
  Live hand control, Gesture recognition, Sign language assistant,
  Team recognition, Learning mode, History and statistics.
- `GestureActivity` — real gesture recognition with MediaPipe GestureRecognizer
  (bundled `assets/gesture_recognizer.task`, offline) showing the recognised name
  and confidence. Labels: open palm, fist, victory, thumbs up, plus pointing up,
  thumbs down, I love you.
- `GestureLabels.kt` — display names plus `GestureStabilizer`, which needs a label
  to repeat for 5 frames (score >= 0.5) before the screen changes.
- `PlaceholderActivity` — stand-in screen for the four sections not built yet.
- `assets/gesture_recognizer.task` — the gesture model (8.4 MB).
- `app/src/test/.../GestureLabelsTest.kt` — 6 JVM unit tests for the mapping and
  the stabiliser.

## Changed
- `AndroidManifest.xml` — `MainMenuActivity` is now the launcher; `MainActivity`
  (Live hand control) is unchanged but no longer the entry point.
- `app/build.gradle.kts` — added `testImplementation("junit:junit:4.13.2")` and an
  `ndk { abiFilters += "arm64-v8a" }` so the APK is 44 MB instead of 98 MB.
  Remove the abiFilters line to get a universal APK for older 32-bit phones.


## Round 2 (same day): the other four sections
- `TeamActivity` + `TeamRoster` + `assets/team.json` — 22 members, one finger pattern each
  (five letters, thumb to pinky, U/D). Shows name, number and photo if present.
  The 18 names the team gave are filled in; numbers and photos are empty until they arrive.
- `LearningActivity` — shows a target gesture, judges the copy, keeps a score.
- `HistoryActivity` + `HistoryStore` — every recognised gesture logged in shared preferences
  (newest 300), counts per gesture, last twelve events, clear button.
- `SignActivity` + `SignAlphabet` + `assets/signs.json` — finger spelling: hold a pattern to
  add a letter, space/delete/clear, and speak the word with the phone's text to speech.
  The Arabic letter set in signs.json is this project's own pattern mapping, not the official
  Arabic sign-language chart.
- `FingerPattern` — shared pattern maths and stabiliser for team and sign sections.
- Unit tests now 22, all passing.

## Not touched
- `MainActivity.kt`, `Esp32BleClient.kt`, `HandAngles.kt` and the firmware are as
  they were.

## Build
    cd android-native
    echo "sdk.dir=/path/to/Android/Sdk" > local.properties
    ./gradlew assembleDebug testDebugUnitTest

APK: `android-native/app/build/outputs/apk/debug/app-debug.apk`
