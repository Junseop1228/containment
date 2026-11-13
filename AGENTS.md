# AGENTS.md — CONTAINMENT

This file is loaded into every Gemini Agent Mode prompt. Keep it short. Details live in `docs/` and `.agents/skills/` and are read on demand.

## Project
- CONTAINMENT is a sensor-driven SF mystery game for Android (SeoulTech Mobile Programming 2026-2, Team 8).
- The player inspects a second-hand phone that holds the digital remnant of its previous owner (UNKNOWN).
- Flow: tutorial → phases → final choice. Each phase is one cycle: puzzle → record viewing → message from UNKNOWN in the in-game Messages app.
- Kotlin, Jetpack Compose, Material 3, minSdk 30 (Android 11). Verified on real devices.
- Specs in `docs/` are written in Korean. Write code, KDoc, and commit messages in English.

## Team ownership
Edit only the packages that belong to your task's group. If another group's package must change, stop and describe the needed change instead of editing it.
- A — progression details: phase order, record access, message triggers, save/restore: `content/`, `story/`, `save/`
- B — UI: app shell, navigation, every screen including the in-game Messages app and puzzle screens: `ui/`, `navigation/`
- C — sensor logic up to success judgment for the tilt puzzle (P1) and the tutorial shake: `sensor/`, `judge/`
- Unassigned: later puzzles, final choice, haptics/sound, QR (`feedback/`, `qr/`). Do not implement these without an assigned task card.
- Base package: `com.example.containment` (created in PR #3). Packages above are relative to it.

## Architecture rules
1. Flow: sensor (C1) → judge (C2, C3) → judgment state + one-shot events → UI (B) and story (A2).
2. `judge/` is pure Kotlin: no `android.*` imports, time comes from an injected clock, every threshold comes from one config object. Every judge must be unit-testable with fake input and a fake clock.
3. A judge exposes an observable judgment state for UI and emits its success event exactly once. Animations (Lottie) never decide success.
4. Sensors are registered only while a puzzle screen is resumed and are unregistered on pause or exit. Never register twice.
5. Game progress changes only through confirmed events handled by A2. UI never mutates progress directly.
6. Never fake support. If a required sensor or camera is missing, show the unsupported state; do not let the player continue as if it worked.
7. Cross-group formats are defined in `docs/spec/contracts.md`. Changing a contract requires updating that file in the same change.

## Workflow for every task
0. In Android Studio Agent Mode, record each new user task or follow-up instruction before starting task work: use the `agent-log` skill to resolve the current session user's GitHub ID and select their current weekly file, then append an exact key excerpt of the prompt to the relevant feature entry. Preserve the original language, redact secrets, and leave outcomes pending until verified. Read only the logging instructions and identity/week context needed for this step first. If the current account is ambiguous, ask before writing any personal log.
1. Identify the task ID (for example TASK-C2-01) and read its card in `docs/tasks/<group>.md`.
2. Read the linked spec section and its acceptance criteria (AC-*).
3. Before editing, state a short plan: files to touch, tests to add, open questions.
4. Implement inside the owning package only. One task per change; keep diffs small.
5. Add or update unit tests that cover the AC. Run them and report the result.
6. Report what changed, what was verified, and what still needs a real-device check.
7. In Android Studio Agent Mode, complete the same log entry with actual changes, checks, errors, and remaining work. Do not merely remind the user to log it; do not duplicate the entry or claim unperformed verification.

## Coding conventions
- Official Kotlin style. Immutable data classes for state, sealed types for status and events, `StateFlow` for observable state.
- Composables are stateless where possible; state is hoisted to a ViewModel. Add previews for screens.
- Dependencies only through `gradle/libs.versions.toml`. A new library must also be listed in `DESIGN.md` (External libraries).
- No hard-coded thresholds outside the config object. No string literals for event or route names; use the contract types.
- Commit message format: `[TASK-C2-01] short summary`.

## Branches and review
- `main` is for integration only. Work on `feature/<task-id>-<slug>` and merge through a pull request reviewed by another member.
- The user reviews every agent change before accepting it and must be able to explain any submitted code.

## Safety
- Never read, print, or commit secrets (`local.properties`, keystores, API keys, tokens). They are listed in `.aiexclude`.
- Never access real personal data on the device (photos, contacts, messages). In-game apps are simulated. Real Android APIs used: sensors, camera (QR), notifications, vibration, local storage.
- Do not delete or rewrite files outside the task scope.

## Where things are
- `docs/spec/overview.md` — scenario, puzzles, endings, real vs simulated features
- `docs/spec/contracts.md` — routes, game events, sensor and judgment formats
- `docs/spec/c-sensor-judge.md` — sensor and puzzle rules with thresholds
- `docs/tasks/A.md`, `docs/tasks/B.md`, `docs/tasks/C.md` — task cards with AC
- `docs/verification.md` — real-device verification records
- `DESIGN.md` — screen flow, design system, external libraries
- `.agents/skills/` — on-demand workflows: `agent-log`, `puzzle-judge`, `sensor-input`, `verify-ac`