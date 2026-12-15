# Connecting HANDSYNC to the real arm

The current sketch expects an **ESP32 DevKit + PCA9685** board with 16 channels and five servos connected to channels 0 to 4. In the photos the ESP32 board looks clear, and the servo board looks like a PCA9685; check the printing on the board before wiring.

## Signal and power wiring

| ESP32 | PCA9685 |
|---|---|
| GPIO 21 | SDA |
| GPIO 22 | SCL |
| 3V3 | VCC (board logic) |
| GND | GND |
| Servo supply ground | The same GND (common ground) |

Connect the servos in order: channel 0 for the thumb, 1 for the index, 2 for the middle, 3 for the ring, 4 for the pinky. Check the wire direction against the `GND`, `V+` and `PWM` markings printed on the PCA9685 board. Do not connect the servo supply to the ESP32's 3V3 or 5V; use an external supply with a voltage that suits the servos and enough current. MG996R servos can draw a high current when stalled or under load; a weak supply can cause the ESP32 to restart or the servo to jitter. Keep the ground common between the supply, the PCA9685 and the ESP32.

## Firmware and connection

Upload `handsync_esp32.ino` from the Arduino IDE to an ESP32 Dev Module board. Install `ArduinoJson`, `Adafruit PWM Servo Driver Library` and `Adafruit BusIO`, and use the ESP32 Arduino Core from Espressif. The sketch advertises a BLE device named `HANDSYNC-ESP32` with service `FFE0` and write characteristic `FFE1`; on the site press **Connect Bluetooth** and choose the device. The site sends short movement commands such as `0,35,90,120,45` (thumb, index, middle, ring, pinky) so they fit the default BLE MTU; the `STOP` message stays short JSON. This newer version of the sketch must be uploaded to the ESP32, because the older version that only accepted JSON for movement will not understand the CSV packet. The browser's Bluetooth permission is required, so use Chrome or Edge on an HTTPS page.

## Safe first calibration

Disconnect the servo horns or tendons first, then upload the sketch and open the Serial Monitor at 115200. Test each channel's movement and calibrate `MIN_DEG`, `MAX_DEG`, `MIN_US` and `MAX_US` gradually so the joint does not hit its end stop. By default the site maps the bend value to a servo direction from `OPEN_DEG` to `CLOSED_DEG`. If a servo is mounted the other way round, swap its two values in the matching array only, for example thumb: `165` for open and `10` for closed. Tighten the connections after checking movement and limits.

The site sends actual movement after the BLE connection, the camera running and a hand being visible. When the hand is lost it sends `STOP` and holds the last position; tracking has to be resumed from the page button after the system cuts transmission as a safety measure.
