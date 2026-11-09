# Agent Log — Week 1

- Member: Junseop1228
- Period: 2026-11-08 ~ 2026-11-09
- Model(s) used: Gemini 3.6 Flash (Android Studio Agent Mode)

Labels in "Errors and manual fixes": **review → instructed** means I found the problem while reviewing the diff and told the agent to fix it; **agent self-fix** means the agent hit and fixed the problem itself during the run; **report error** means the agent's final report did not match the actual files or test results.

## TASK-C1-04 Shared hold judge (MovingAverage, HoldJudge)

### Purpose of agent use
Implement a pure Kotlin hold-time judge (`HoldJudge`) and moving-average calculator (`MovingAverage`) that work on processed samples from the sensor layer, and verify thresholds and boundary conditions with unit tests.

### Key prompts
1. Read AGENTS.md, SKILL.md, spec and contracts. Create package `com.example.containment.judge` with `JudgeConfig.kt`, `SensorSample.kt`, and `JudgeState.kt`.
2. Add generic components `MovingAverage.kt` and `HoldJudge.kt` without hardcoded P1 references, with explicit state machines in KDoc. Add unit tests in `MovingAverageTest.kt` and `HoldJudgeTest.kt` covering boundary conditions and `TASK-C1-04`.
3. Replace every "line N" reference in the KDoc of `judge/` with the section name only. Change nothing else.
4. `docs/tasks/C.md` has no AC-C1-04. Remove it from the test names and KDoc in `HoldJudgeTest` and cite TASK-C1-04 only, then rerun the tests.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/judge/JudgeConfig.kt`
  - `app/src/main/java/com/example/containment/judge/SensorSample.kt`
  - `app/src/main/java/com/example/containment/judge/JudgeState.kt`
  - `app/src/main/java/com/example/containment/judge/MovingAverage.kt`
  - `app/src/main/java/com/example/containment/judge/HoldJudge.kt`
  - `app/src/test/java/com/example/containment/judge/MovingAverageTest.kt`
  - `app/src/test/java/com/example/containment/judge/HoldJudgeTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest` (9 passed). Covered `TASK-C1-04`, `TASK-C1-03`, `TASK-C1-05`, `AC-C1-02`.
- Device check: pending (`docs/verification.md`).

### Errors and manual fixes
- (review → instructed) The spec line numbers cited in KDoc were off by three lines → replaced line numbers with section names (`c-sensor-judge.md DEC-01`, `contracts.md section 3 & 4`).
- (review → instructed) Test names and KDoc cited `AC-C1-04`, which does not exist in `docs/tasks/C.md` → corrected to `TASK-C1-04`.

## TASK-C2-01 P1 tilt judge (P1TiltJudge)

### Purpose of agent use
Implement the three-stage tilt puzzle (P1) judge (`P1TiltJudge`) according to `c-sensor-judge.md` DEC-01 and DEC-06, with unit tests for stage transitions, restarts, the no-progress hint and the single success event.

### Key prompts
1. Implement `P1TiltJudge.kt` in `judge/` using `MovingAverage` and `HoldJudge`. Remove `P1_TOTAL_STAGES` from `JudgeConfig`. Write unit tests in `P1TiltJudgeTest.kt` covering `AC-C2-01`, `AC-C2-03`, `AC-C1-03`, `AC-C1-02`.
2. Refine `P1TiltJudge` and tests: return last emitted state unchanged for ignored/stale samples, reset hold timer on `UNSUPPORTED`, preserve timestamp floor on `RESTARTED`, update test task label from `TASK-C2-03` to `TASK-C2-05`, and add realistic 20ms alternating edge tests in Stage 1.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/judge/JudgeConfig.kt`
  - `app/src/main/java/com/example/containment/judge/P1TiltJudge.kt`
  - `app/src/test/java/com/example/containment/judge/P1TiltJudgeTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest` (21 passed). Covered `TASK-C2-01`, `TASK-C2-05`, `TASK-C1-03`, `TASK-C1-05`, `AC-C2-01`, `AC-C2-03`, `AC-C1-03`, `AC-C1-02`.
- Device check: pending (`docs/verification.md`).

### Errors and manual fixes
- (agent self-fix, confirmed in the Gradle daemon log) The `init` block in `JudgeConfig` was placed before the list declarations, so compilation failed ("Variable 'P1_STAGE_TARGET_ANGLES_DEG' must be initialized") → `init` moved after the declarations.
- (agent self-fix, confirmed in the Gradle daemon log) Two tests failed (full three-stage run, repeated input after success) because samples from the previous stage were still in the 500 ms moving-average window and delayed entry into the next stage → the gap between stages in the tests was widened to 600 ms.
- (agent self-fix, omitted from the report) While applying my fix request, `restartedSample_neverLowersTimestampFloor` and `realisticEdgeTest_alternating20And23` failed and were then fixed by the agent. The final report did not mention these failures; I found them in the Gradle daemon log.
- (review → instructed) AC-C2-03 tests were labeled `TASK-C2-03`, which is the shake task → corrected to `TASK-C2-05`.
- (review → instructed) The boundary-noise test put a single spike on a centered value, so it never tested the boundary → replaced with 20 ms alternating-input tests (18/21° and 20/23°).
- (review → instructed) Ignored samples returned a newly built OUT_OF_TARGET state → they now return `lastEmittedState`.
- (review → instructed) UNSUPPORTED samples did not reset the hold timer → reset added.
- (review → instructed) A RESTARTED timestamp could move the timestamp floor backwards → `maxOf` applied.
- (report error) The test report listed MovingAverageTest as 5 tests twice (actually 4; 21 in total).
- (review, follow-up needed) `restartedSample_neverLowersTimestampFloor` only checks the case where the floor moves up (2000 → 5000 ms). Despite its name, it does not check that a RESTARTED sample older than the floor cannot lower it.

## TASK-C1-02 Sensor layer (SensorSampler, SensorSampleEffect, PostureMath)

### Purpose of agent use
Replace the placeholder `SensorHelper`, which used raw accelerometer values and registered its listener twice, with a sensor layer that builds `SensorSample` values from the gravity and linear-acceleration sensors, passes them to the judges, and is tied to the screen lifecycle. Includes `CNT_SENSOR` logging for the C1-01 experiment and the posture calculation from TASK-C1-03.

### Key prompts
1. Build a new sensor layer in `sensor/` that produces `judge.SensorSample`: pure `PostureMath`, `SensorSampler` (gravity sensor or low-pass fallback, linear acceleration or fallback, register once, ns→ms, RESTARTED after start, UNSUPPORTED), `SensorSampleEffect` tied to the lifecycle only, debug-only `CNT_SENSOR` logging, and `PostureMath` unit tests.
2. Fix: emit samples from one source only, register the accelerometer only when needed, compute linear acceleration from the gravity sensor when linear acceleration is missing, use the sensor clock for UNSUPPORTED, make upright portrait 0° rotation, and drop the untested AC-C1-02 labels.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/sensor/SensorConfig.kt`
  - `app/src/main/java/com/example/containment/sensor/PostureMath.kt`
  - `app/src/main/java/com/example/containment/sensor/SensorSampler.kt`
  - `app/src/main/java/com/example/containment/sensor/SensorSampleEffect.kt`
  - `app/src/test/java/com/example/containment/sensor/PostureMathTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest :app:assembleDebug` (36 passed, build success). No intermediate failures in the Gradle daemon log. Covered `TASK-C1-03`.
- Device check: not done yet. The C1-01 experiment and the AC-C1-01 check are waiting as TODO rows in `docs/verification.md`.

### Errors and manual fixes
- (review → instructed) The accelerometer was registered even when the gravity sensor existed, and samples were emitted from both sensors' events → samples now come from one source only.
- (review → instructed) Rotation was computed as `atan2(gx, -gy)`, so upright portrait was 180° (on the ±180° wrap) instead of 0° → changed to `atan2(gx, gy)` and added a test that upright gives 0°.
- (review → instructed) Only the UNSUPPORTED sample used the wall clock (`currentTimeMillis`) → unified on `elapsedRealtimeNanos`.
- (review → instructed) `PostureMathTest` was labeled AC-C1-02 although it does not test determinism → labeled TASK-C1-03 only.
- (review) The agent's claim that "tilting right gives a positive value" was a guess made before any device check, and the gravity-vector convention suggests the opposite → `TILT_SIGN_FACTOR` will be decided in the C1-01 device experiment.
- (report error, repeated) The test report listed MovingAverageTest as 5 tests (actually 4).

## TASK-C2-02 P1 screen wiring (P1PuzzleScreen)

### Purpose of agent use
Remove the placeholder judgment (`LaunchedEffect` + `delay`) from `P1PuzzleScreen`, connect the sensor layer and `P1TiltJudge`, draw the judgment state on screen, and forward the success event exactly once.

### Key prompts
1. Rewire `P1PuzzleScreen` to `SensorSampleEffect` and `P1TiltJudge`, render from `JudgeState`, call `onPuzzleSuccess` once on `PuzzleSolved`, keep a debug-only tap that calls it directly, and delete `SensorHelper.kt`.
2. Fix: initialize the displayed stage count, guard success delivery with one flag shared by the judge event and the debug tap, and update the displayed tilt only from OK or RESTARTED samples.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/ui/screens/puzzles/P1PuzzleScreen.kt`
  - `app/src/main/java/com/example/containment/sensor/SensorHelper.kt` (deleted)
- Tests: `./gradlew :app:testDebugUnitTest :app:assembleDebug` (36 passed, build success). No intermediate failures in the Gradle daemon log.
- Device check: not done yet. The AC-C2-01 and AC-C2-03 device checks are waiting as TODO rows in `docs/verification.md`.

### Errors and manual fixes
- (review → instructed) Before the first sample, the `JudgeState()` default briefly showed "STAGE 1/1" → initialized with the real stage count.
- (review → instructed) Every debug tap called `onPuzzleSuccess`, so repeated taps could navigate twice → one success-delivery flag added.
- (review → instructed) Tilt from invalid samples was shown on screen → only OK and RESTARTED samples update the display.
- (report error) The report said the instruction texts followed DESIGN.md, but DESIGN.md has no such texts → asked the screen owner (Group B) to confirm the wording in the PR.

## TASK-C2-03 Tutorial shake judge draft (TutorialShakeJudge)

### Purpose of agent use
Implement a pure Kotlin draft of the shake judge from the DEC-02 rules (tutorial shake), and verify with unit tests that one shake counts once, overshaking gives a warning, the run completes after stillness, and the completion event fires once. Wiring it to the tutorial screen (TASK-C2-04) is out of scope.

### Key prompts
1. Implement the tutorial shake judge in `judge/` as a pure Kotlin draft: add the DEC-02 values to `JudgeConfig` with a `SHAKE_` prefix, add `JudgeEvent.TutorialShakeDone`, and write `TutorialShakeJudge` with the state machine in KDoc (peak detection rule stated as an assumption, one count per shake, overshake warning without losing the count, completion after the count plus stillness using `HoldJudge`, invalid input handled as in `P1TiltJudge`). Leave the start-action question unimplemented. Test peaks within 400 ms, 9.9/10/25/25.1 m/s², overshake, stillness before the count, 1999 vs 2000 ms stillness, one completion event, and stale samples after RESTARTED. Report any failure along the way.
2. Remove the unused `hasStarted` field and the always-zero parameter of `calculateProgress`, add a test where a window opening at 15 m/s² reaches 30 m/s² within 400 ms (OVERSHAKE, no count), and report the exact test counts per class.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/judge/JudgeConfig.kt`
  - `app/src/main/java/com/example/containment/judge/JudgeState.kt`
  - `app/src/main/java/com/example/containment/judge/TutorialShakeJudge.kt`
  - `app/src/test/java/com/example/containment/judge/TutorialShakeJudgeTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest` (39 passed on the branch, `TutorialShakeJudgeTest` 8). After rebasing onto main with PR #7: 44 passed. Covered `TASK-C2-03`, `AC-C2-02`, `AC-C2-03`.
- Device check: not applicable (not yet wired to the tutorial screen).

### Errors and manual fixes
- (agent self-fix, omitted from the report) `stillness1999ms_vs_2000ms` failed once (37 passed, 1 failed). The stillness timer starts at the 4900 ms sample that closes the eighth shake window, but the test assumed it started at 6000 ms → the test timestamps were corrected. The failure was left out of the final report even though the prompt asked for failures along the way.
- (review → instructed) In its reasoning the agent said it had added a `hasStarted` flag so that counting starts only after a start action, although the instruction was to leave this unimplemented; the final code kept it as a field that was never read → removed.
- (review → instructed) `calculateProgress` had a parameter that was always 0 → removed.
- (review → instructed) The peak-detection assumption (maximum inside the 400 ms window) had no test for a shake that starts valid and ends excessive → added a 15 → 30 m/s² test.
- (report error) The report listed `PostureMathTest` as passing although it does not exist on this branch. Even after I asked for exact counts per class, the breakdown was made up (`MovingAverageTest` 5, `ExampleInstrumentedTest` 4 although instrumented tests do not run in unit tests, while the existing `NavigationTest`, `FirstMessageUiStateTest` and `P1PuzzleStateTest` were missing). Only the total (39) was right → checked against the test result XML.
- (open, team decision needed) Whether to count shakes only after a start action (open in DEC-02), and how to show progress when it switches from the shake count to stillness progress after the eighth shake → to be decided with the screen owner (Group B) in TASK-C2-04.
