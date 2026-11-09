# Group C Tasks — Sensor Logic and Success Judgment (owner: Junseop Kim)

11/05 meeting: Junseop owns everything from sensor logic to success judgment, for the P1 tilt puzzle and the tutorial shake. Screens belong to Junu; progression after success belongs to Minji.
Spec: `docs/spec/c-sensor-judge.md` / Contracts: `docs/spec/contracts.md` sections 3 and 4
Related skills: `sensor-input`, `puzzle-judge`, `verify-ac`

## Sensor input (C1)
- TASK-C1-01 Sensor and posture experiment: measure axes, screen orientation, reference posture and noise on a real device and record them in `docs/verification.md`
- TASK-C1-02 Sensor start/stop: registration, unregistration and lifecycle wiring
- TASK-C1-03 Input correction and noise: posture calculation, moving average, validity
- TASK-C1-04 Shared hold judge: entering and leaving the target range, hold time, cancel
- TASK-C1-05 Input verification: tests with fake input and a fake clock for normal, boundary and abort sequences
- AC-C1-01 No duplicate listeners after repeated entry and exit; no progress or success events while stopped
- AC-C1-02 The same input and timestamp sequence gives the same judgment
- AC-C1-03 Unsupported sensors, leaving the reference posture and stale input never succeed and report a notice state

## P1 tilt
- TASK-C2-01 P1 judgment (DEC-01)
- TASK-C2-02 Send the progress state to the UI (Junu) and the success event to progression (Minji)
- TASK-C2-05 Verification: just below and above the hold time, small noise, abort and resume
- AC-C2-01 A hold that is too short fails, a full hold moves to the next stage, and leaving the next stage keeps the earlier completed stage
- AC-C2-03 No extra success when the same input repeats after success; stale input after an abort is ignored

## Tutorial shake
- TASK-C2-03 Shake judgment (DEC-02, adjusted for the tutorial)
- TASK-C2-04 Send the count, warning and stillness state to the UI and the completion event to progression
- AC-C2-02 One shake counts once; not complete if the count or the stillness time falls short
- AC-C2-03 No extra completion event after completion

## Weekly goals
- Before WIP (~11/08): C1-01 to C1-04, P1 judgment working on a real device, shake judgment draft
- Week 3 (~11/15): complete the shake and connect to the main app (tutorial → P1 → record view → messages)
- After that: tuning and verification on real devices

## Dependencies and outputs
- Needs: project skeleton, screen routes (Junu), event names (Minji)
- Provides: judgment state (UI), success events (progression)

## No owner yet (formerly Group C scope)
- P3 ring rotation judgment (C3-02), P4 sorting judgment (C3-03), final choice judgment (C3-04), sound and vibration (C3-05), late-stage verification (C3-06), QR (proposed C2-06)
- Do not implement these until an owner is assigned
