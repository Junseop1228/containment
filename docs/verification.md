# Verification Records

Sensor behavior is checked on real devices. One row = one check.

| AC/INT ID | Date | Commit/build | Device · Android | Precondition · input | Expected | Actual | Pass | Defects · recheck |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AC-B1-01 (build only) | 2026-11-09 | 0a75a40 + local debug-fallback change | Windows / not checked on a real device | Ran testDebugUnitTest, assembleDebug, assembleRelease | Tests and both builds succeed | All three Gradle tasks succeeded | Build PASS / run TODO(user) | Install and run on other members' environments not checked |
| AC-B1-02 | 2026-11-09 | 0a75a40 + local debug-fallback change | Not checked on a real device | New game → intro → tutorial → messages → home → enter P1, then real tilt input | Complete the WIP route | Not run | TODO(user) | Sensor judgment is currently a placeholder; recheck after Group C takes it over |
| AC-B1-03 | 2026-11-09 | 0a75a40 + local debug-fallback change | Not checked on a real device | Repeated taps and back navigation on the message list, detail and home; check that debug allows P1 progress by tap and release ignores taps and hides the notice | No lock bypass or duplicate screens; only debug progresses by tap | First-message state unit tests passed; UI behavior not run | TODO(user) | Existing unit tests do not cover real navigation or debug/release touch behavior |
| AC-C1-01 | TODO(user) | TODO(user) | TODO(user) | Enter and leave P1 three times; during P1, send the app to the background with the home button and return | `CNT_SENSOR` logging stops when off screen or in the background and resumes only once on return; no progress or success while stopped | TODO(user) | TODO(user) | Unit tests do not check the number of listener registrations |
| AC-C1-03 | TODO(user) | TODO(user) | TODO(user) | Send the app to the background during a P1 hold and return | No success; the current stage hold time starts again from zero (DEC-06) | TODO(user) | TODO(user) | The unsupported-device path cannot be checked on a real device; covered by unit tests |
| AC-C2-01 | TODO(user) | TODO(user) | TODO(user) | In P1, leave before 1.5 s, hold for 1.5 s, leave in stage 2 | Too short stays in the same stage, a full hold advances, leaving keeps completed stages | TODO(user) | TODO(user) | P1TiltJudgeTest unit tests pass |
| AC-C2-03 | TODO(user) | TODO(user) | TODO(user) | Complete all three P1 stages without tapping the screen | Moves to the next screen exactly once | TODO(user) | TODO(user) | Debug builds pass on a tap, so do not tap during this check |

## Sensor experiment log (TASK-C1-01)

| Date | Device · Android | Sensor | Posture · action | Measured range · noise | Value decided |
| --- | --- | --- | --- | --- | --- |
| TODO(user) | TODO(user) | Gravity | Flat on a table, still for 10 s | Tilt jitter: TODO(user) | Keep the 500 ms moving average? |
| TODO(user) | TODO(user) | Gravity | Held in hand, right edge lowered | Tilt sign and value: TODO(user) | `TILT_SIGN_FACTOR` (currently +1.0, provisional; −1.0 if the value is negative) |
| TODO(user) | TODO(user) | Gravity | Held in hand, left edge lowered | Tilt value: TODO(user) | — |
| TODO(user) | TODO(user) | Gravity | Screen facing the floor | gz value: TODO(user) | `FACE_DOWN_THRESHOLD_MS2` (currently −5.0, provisional) |
| TODO(user) | TODO(user) | Linear acceleration | Light shaking | Max `linAccel`: TODO(user) | Check the shake thresholds (DEC-02) |
