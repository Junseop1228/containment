# DESIGN.md — CONTAINMENT

Team design document required by the course agent supplement. Sections marked TODO are filled by the owning group.

## 1. Overview
A sensor-driven mystery game. The player explores a simulated phone, solves physical puzzles (tilt, shake, rotate, classify), restores records, and makes a final physical choice between two endings. Detailed scenario: `docs/spec/overview.md`.

## 2. Screen flow and navigation (owner: B1)
Main flow: Intro → Settings → Init error → Tutorial (shake) → phase cycles (puzzle → record viewing → message from UNKNOWN in the Messages app) → Final choice → Ending → New game. Phase 1 uses the tilt puzzle (P1). Later phases are not decided yet.
- Routes, arguments, back-stack and puzzle-abort rules: TODO(B1-02), recorded in `docs/spec/contracts.md` section 1.
- Notification tap opens Messages: TODO(B1).

## 3. Design system (owner: B)
- Material 3 theme: TODO
- Color: TODO (in-game "system" palette vs UNKNOWN palette)
- Typography: TODO
- Components: puzzle frame (guide, stage, progress, abort), record card, message bubble, app icon grid: TODO
- Motion: Lottie for intro error, record restore, ending transition (decided in DEC-07). Real-time waveform and rings are drawn in Compose and follow sensor state.

## 4. Architecture
- Packages by group: A `content/ story/ save/`, B `ui/ navigation/`, C `sensor/ judge/`. Unassigned: `feedback/ qr/`.
- Data flow: sensor → judge → judgment state (UI) and one-shot events (story) → saved progress.
- `judge/` is pure Kotlin and unit-tested with fake input and a fake clock.
- Contracts between groups: `docs/spec/contracts.md`.

## 5. Android features: real vs simulated
- Real: gravity and linear acceleration sensors, camera QR scan, notifications (with runtime permission on Android 13+), vibration, local storage, lifecycle handling.
- Simulated: home screen, in-game apps and their content. No real personal data is read.

## 6. External libraries
- kotlinx-coroutines-core 1.10.2 — StateFlow for observable WIP progress and atomic snapshot updates. The [1.10 line uses Kotlin 2.1](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.10.0); [1.10.2 contains fixes](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.10.2). Selected for the project's previously observed Kotlin 2.2.10 compiler without upgrading AGP/Kotlin/SDK. Current compilation verification is blocked by JDK 25 provisioning (HTTP 504), so compatibility is not yet verified by this build. No Android dispatcher or additional test library is required by the story store.
- androidx.datastore:datastore-preferences 1.1.2 — Local persistence for game progress facts and pending message queue with Kotlin Coroutines/Flow integration, atomic updates, and corruption error handling.
- Jetpack Compose, Material 3
- Lottie (animations)
- ML Kit Google Code Scanner (QR) — proposed
- Storage library or Firebase: TODO(A3)

## 7. Decisions
Decision IDs (DEC-01 to DEC-08) and their values: `docs/spec/c-sensor-judge.md` and the team Notion page.