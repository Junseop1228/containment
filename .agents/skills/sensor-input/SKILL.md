---
name: sensor-input
description: Implement Android sensor reading, posture calculation, lifecycle registration, unsupported-device handling, or sensor logging for experiments. Use for TASK-C1-01, C1-02, C1-03 and any code that touches SensorManager.
---

# Sensor input

## Read first
- `docs/spec/c-sensor-judge.md` sections 0 and DEC-06
- `docs/spec/contracts.md` section 3 (sensor sample format)

## Sensors
- Tilt, screen-plane rotation, face-down: gravity sensor. If it is missing, low-pass filter the accelerometer.
- Shake and stillness: linear acceleration sensor. If it is missing, subtract the filtered gravity from the accelerometer.
- Do not use the magnetic field sensor.
- Check availability before a puzzle starts and report the unsupported state through the sample validity field.

## Posture values (from the gravity vector, device coordinates)
- Left/right tilt: angle of the x component against the y–z plane.
- Screen-plane rotation: angle of the gravity vector within the x–y plane. Valid only while the screen is within about 40° of vertical.
- Face-down: z component strongly negative (screen toward the floor), threshold in the config.
- Convert sensor event timestamps from nanoseconds to monotonic milliseconds.

## Lifecycle
- Register only while the puzzle screen is resumed; unregister on pause, on leaving the screen, and when the app goes to the background.
- In Compose, tie registration to the lifecycle of the hosting screen so recomposition never adds a second listener.
- On resume, mark the input as restarted so judges discard running hold timers.

## Experiment logging (TASK-C1-01)
- Log raw and computed values with the Logcat tag `CNT_SENSOR` in a debug build only.
- Record device model, Android version, axis behaviour, and noise range in `docs/verification.md`.