---
name: puzzle-judge
description: Implement or modify a sensor judge (tilt puzzle P1, tutorial shake) in the judge package, with unit tests. Use for TASK-C1-04, C2-01 to C2-05 and any change to judgment rules or thresholds. Other judges (ring rotation, final choice, QR) only when their task is assigned.
---

# Puzzle judge

## Read first
- Rules and thresholds: `docs/spec/c-sensor-judge.md` (the section for this puzzle)
- Input and output formats: `docs/spec/contracts.md` sections 3 and 4
- Task card and AC: `docs/tasks/C.md`

## Design constraints
- Pure Kotlin in `judge/`. No `android.*` imports.
- Input: a stream of sensor samples in the contract format, each with a monotonic timestamp in milliseconds.
- Time comes only from sample timestamps or an injected clock. Never call system time inside a judge.
- Thresholds come from the shared config object. Add new values there, named after the spec.
- Model the judge as an explicit state machine. List the states and transitions in KDoc before writing the logic.
- Output: the judgment state from the contract (status, stage, progress, hint, warning) and exactly one success event per puzzle run.
- After success, ignore further input. After pause or abort, discard any running hold timer and ignore samples older than the resume time.

## Required tests
For every AC in the task card, write at least one test with a fake sample sequence. Always include:
- Hold time just below and just above the threshold.
- Leaving the target range resets only the current stage timer; completed stages stay.
- The same success condition fed twice produces one success event.
- Stale samples after pause or resume never produce success.
- Noise near the boundary (moving average or debounce) behaves as the spec says.

## Done when
- All tests pass and the report lists which AC each test covers.
- Any threshold change is reflected in `docs/spec/c-sensor-judge.md` in the same change.