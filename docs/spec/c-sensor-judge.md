# Sensor and Judgment Specification

11/05 meeting: Junseop owns section 0, DEC-01 (P1 tilt), DEC-02 (tutorial shake) and DEC-06. DEC-03, 04, 05 and 08 have no owner yet, and their existing design proposals are kept.

The puzzle design values agreed on 10/17 take precedence. "Initial values" are values before the real-device experiment (TASK-C1-01); if one changes, update the config object and this file in the same change.

## 0. Common
- Sensors: tilt, rotation and face-down use the gravity sensor (low-pass-filtered accelerometer if unsupported); shake and stillness use the linear acceleration sensor. No magnetic field sensor
- Register only while a puzzle screen is active; unregister on abort, exit or background
- A judge's result depends only on the input sequence and its timestamps (AC-C1-02)
- All thresholds live in one config object

## DEC-01 P1 tilt
- Left/right tilt within ±30°, judged on a moving average of the last 0.5 s
- Hold the target for 1.5 s × 3 stages, tolerance ±5° → ±4° → ±3°
- Initial stage target angles: +15° / −20° / +8°
- Leaving the target resets only the current stage timer; completed stages stay; no failure state
- No progress: if the minimum error to the target has not improved in the last 15 s, show a direction hint
- AC: AC-C2-01, AC-C2-03

## DEC-02 Tutorial shake (converted from the former P2 rules)
- As a tutorial, the count and stillness time may be reduced. Still to decide: count only after a start action?
- Former values: complete after 8 valid shakes followed by 2 s of stillness
- Initial intensity values: a linear acceleration peak of 10–25 m/s² is valid, above 25 is excessive, below 10 is ignored
- Excessive input does not advance progress and shows a warning; the count never decreases
- Initial re-count guard: ignore further peaks for 400 ms after a valid shake
- Initial stillness: below 1.0 m/s² held for 2 s. Stillness before 8 shakes does not count
- AC: AC-C2-02, AC-C2-03

## DEC-03 P3 rotation and rings (no owner)
- Rotate the screen plane with the device upright; the angle comes from the gravity vector
- Reference posture: valid only when the screen is within about 40° of vertical; otherwise progress stops and a notice is shown
- Hold three rings in order within ±5° of the target for 1 s each
- Leaving a ring keeps completed rings and resets only the current ring timer
- Target angles are not shown; vibration intensifies when close; a direction hint after leaving the same ring 3 times
- AC: AC-C3-01

## DEC-04 P4 touch sorting (no owner)
- 3 cards → 3 slots (creation record, containment record, handling method); the evidence is timestamps and item names
- Judge all cards at once after all 3 are placed; return only misclassified cards
- After passing, confirm by holding the phone face down for 3 s (proposal). Face-down input comes from C1
- AC: AC-C3-02

## DEC-05 Final choice (no owner)
- Only input after "Start action" counts
- Reset: hold the screen facing the floor (within about 35° of horizontal) for 3 s, vibrate every 1 s, long vibration on completion
- Release: with the device upright, rotate the screen plane 90° ±10° clockwise and hold for 3 s
- Leaving the posture before 3 s cancels, and no ending is triggered. A way back to exploration is always available
- Stop computing the rotation angle while face down. Accept only the first confirmation
- AC: AC-C3-03

## DEC-06 Unsupported sensors and resume
- Check the sensors on puzzle entry; if unsupported, show a notice only
- On app resume, discard the running hold timer and restart the current stage (AC-A3-02)
- If vibration is unsupported, use an on-screen indication instead

## DEC-08 QR record recovery (new proposal, no owner)
- Scan with Google Code Scanner, then validate the result string
- Unlock event only for the game's own format (prefix + record ID); a mismatch or cancel leaves the state unchanged
- Re-scanning an already unlocked record gives no event
- If the camera or Play services are unsupported, show a notice only
