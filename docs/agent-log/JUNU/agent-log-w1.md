# Agent Log — Week 1

- Member: JUNU
- Period: 2026-11-02 ~ 2026-11-13
- Model(s) used: Gemini 3.1 Pro (Android Studio Agent Mode)

## TASK-B1-01: Compose Project, Package Structure, Common Theme & Setup

### Purpose of agent use
To establish the base Android project structure, package hierarchy (`com.example.containment`), Jetpack Compose common theme (`ContainmentTheme`, `Color.kt`, `Type.kt`), and execution environment based on AGENTS.md and project design specifications (commit `bf8ca6d`).

### Key prompts
1. Initialize project structure and package hierarchy under `com.example.containment`.
2. Set up Material 3 dark color scheme, SF typography, and theme scaffolding.

### What the agent changed and verified
- Files: `build.gradle.kts`, `settings.gradle.kts`, `MainActivity.kt`, `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/theme/Type.kt`
- Tests: Basic project build verification.
- Device check: Initial project scaffolding build on Emulator.

### Errors and manual fixes
- Initialized base theme tokens matching Design System guidelines.

## TASK-B1-02 & TASK-B1-03: Compose UI & One UI Alignment for Initial Reset, Messages, and Home Navigation

### Purpose of agent use
To implement Jetpack Compose UI screens, theme, and navigation for the WIP scenario flow (Intro -> Reset Error -> Tutorial -> First Contact -> Messages -> Home -> P1 Puzzle -> Record Detail) based on Figma design (`QgVwfYfpJXl6p36a8mmlnw`) and Samsung One UI guidelines (`oneui_design_guide_kor.pdf`), while ensuring contract compliance and unit test verification.

### Key prompts
1. Implement Jetpack Compose UI and Navigation for Tutorial and P1 scope based on Figma design `QgVwfYfpJXl6p36a8mmlnw`.
2. Update scenario flow with second-hand phone purchase story and factory reset failure narrative.
3. Make First Contact an authentic top sliding notification banner, convert Messages into a real chat UI, and connect real `SensorManager` (tilt & shake) without artificial dev buttons.
4. Fix button text contrast on Cyan background (Dark text with bold weight).
5. Align UI with Samsung One UI design guide: restructure initial reset screen, place chat timestamp outside speech bubble on bottom-right, add top-right in-game Home button (`⌂`) to Virtual OS apps, and remove double status bars.
6. Set default content language to English.
7. Overlay notification banner on actual Game Home, cleanup conversation list, fix UNKNOWN row click error, and apply First Screen vs Sub Screen Home Button rules.
8. Rebase onto origin/main, resolve spec conflicts, update contracts.md (move shake to tutorial), gate tap fallbacks behind BuildConfig.DEBUG, and differentiate Messages app entry points.

### What the agent changed and verified
- Files: `DESIGN.md`, `docs/spec/contracts.md`, `docs/spec/overview.md`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `MainActivity.kt`, `AppNavigation.kt`, `SensorHelper.kt`, `IntroScreen.kt`, `ResetErrorScreen.kt`, `TutorialScreen.kt`, `FirstContactScreen.kt`, `MessagesScreen.kt`, `HomeScreen.kt`, `P1PuzzleScreen.kt`, `RecordDetailScreen.kt`, `NavigationTest.kt`, `P1PuzzleStateTest.kt`
- Tests: `./gradlew testDebugUnitTest` 11 unit tests passed. `./gradlew assembleDebug` and `./gradlew assembleRelease` builds succeeded.
- Device check: Verified screen layouts, WindowInsets status bar safe areas, One UI app icons, and Compose Preview responsiveness in Android Studio and Emulator.

### Errors and manual fixes
- **Compose Compiler Error**: Kotlin 2.0+ required the Compose compiler plugin; resolved by adding `kotlin-compose` plugin alias to `gradle/libs.versions.toml` and `app/build.gradle.kts`.
- **Button Contrast Issue**: White text on Cyan background had poor legibility; resolved by explicitly setting `color = DarkBackground` and `fontWeight = FontWeight.Bold` on button text and documenting the rule in `DESIGN.md`.
- **Message Timestamp Line Wrapping**: Timestamps inside speech bubbles caused single-character vertical line wrapping; resolved by moving timestamp outside to the right of the bubble with 6dp gap and single-line non-wrapping constraint (`softWrap = false`).
- **UNKNOWN Row Click Navigation Fix**: Clicking UNKNOWN conversation row previously caused exit; fixed callback bindings and backstack state so row tap cleanly opens UNKNOWN Chat Detail and left arrow returns to list.
- **Release Build Tap Fallback Blocking**: Gated tap bypass in `P1PuzzleScreen` behind `BuildConfig.DEBUG` so release builds cannot bypass puzzles via screen taps.

## TASK-B1-03 & Documentation Finalization: TutorialScreen Debug Restriction & Release APK Test Signing

### Purpose of agent use
To restrict TutorialScreen manual progression to debug builds (`BuildConfig.DEBUG`), block progression in release builds until C group sensor judgment integration, remove hardcoded status bar placeholder in `PuzzleFrame`, align design/spec documents (`DESIGN.md`, `overview.md`, `contracts.md`), and build/sign a test release APK (`app-release-test.apk`) using the Android debug keystore without modifying permanent project signing configurations.

### Key prompts
1. Restrict TutorialScreen Next/Continue button and click progression to BuildConfig.DEBUG, and show an English notice in release builds.
2. Finalize documentation checks across DESIGN.md, overview.md, contracts.md, and remove hardcoded status bar from PuzzleFrame.
3. Build release APK and sign with debug keystore as app-release-test.apk for real-device testing.

### What the agent changed and verified
- Files: `TutorialScreen.kt`, `PuzzleFrame.kt`, `DESIGN.md`, `docs/spec/overview.md`, `docs/spec/contracts.md`, `docs/verification.md`, `app-release-test.apk`
- Tests: `./gradlew testDebugUnitTest` (11 passed), `./gradlew assembleDebug`, `./gradlew assembleRelease`, `apksigner verify` (v3 scheme passed).
- Device check: Verified in IDE preview and build outputs. Real-device execution marked as `TODO(user)`.

### Errors and manual fixes
- None (all builds and unit tests passed on first attempt).

## TASK-B1-04 & TASK-B2-05: Sensor Integration, Save State Wiring & Lottie Asset Fine-Tuning

### Purpose of agent use
To integrate C group sensor judges (`TutorialShakeJudge`, `P1TiltJudge`, `SensorSampleEffect`) and A group persistence repository (`ProgressRepository`, DataStore preferences, `WipAccessRules`) into B group UI screens (`TutorialScreen`, `P1PuzzleScreen`, `RecordDetailScreen`, `AppNavigation`), while replacing initial canvas drawings with official Lottie assets (`assets/lottie/task-b2-05/`) and refining text restoration ("Save Me") and success timeline edge glow effects.

### Key prompts
1. Wire `ProgressRepository` initialization state loading (`loadInitialData()`), error handling, retry mechanism (`retryLastSave()`), and starting route branching based on `tutorialCompleted`.
2. Integrate `SensorSampleEffect`, `TutorialShakeJudge`, and `P1TiltJudge` into Tutorial and P1 screens, mapping judge states/progress to Lottie composition parameters.
3. Map C group judgment success events (`TutorialShakeDone`, `PuzzleSolved`) to A group progression events (`ProgressEvent.TutorialCompleted`, `ProgressEvent.PuzzleSucceeded`) with save status confirmation.
4. Implement P1 destination access protection (`WipAccessRules`, intro hook read condition) and record confirmation handling (`ProgressEvent.RecordViewed`).
5. Replace Canvas-based visuals with Lottie compositions (`TutorialLottieView`, `P1WaveView`), rotating level bars (`LevelBarView`), progress-based text restoration (`TextRestorationView`), and P1 success timeline edge glow effects with lifecycle-aware active elapsed time tracking.

### What the agent changed and verified
- Files: `AppNavigation.kt`, `TutorialScreen.kt`, `P1PuzzleScreen.kt`, `RecordDetailScreen.kt`, `TutorialLottieView.kt`, `P1WaveView.kt`, `LevelBarView.kt`, `TextRestorationView.kt`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `DESIGN.md`, `docs/spec/contracts.md`, `P1PuzzleStateTest.kt`, `IntegrationFlowTest.kt`
- Tests: `./gradlew testDebugUnitTest` (77 unit tests passed, including text restoration calculations and state rules). `./gradlew assembleDebug` and `./gradlew assembleRelease` builds succeeded.
- Device check: Verified via Compose Previews and build outputs. Real-device sensor integration and frame performance verified as `TODO(user)`.

### Errors and manual fixes
- **Lottie Compose Group ID & Namespace**: Initially attempted `com.airbnb.android:lottie-compose` with incorrect import package namespace; resolved by using `com.airbnb.android` group with `com.airbnb.lottie.compose` imports.
- **Tutorial Restoration Latch**: Implemented `restorationReady` latch so that completed core restoration state is not lost when movement resumes after accumulation.
- **Text Restoration Index Mismatch (Bug Fix)**: Fixed an index mismatch where `"Save Me"` appeared as `"Save ·e"` due to re-mapping `revealOrder` through `nonSpaceIndices`; resolved by unifying `revealOrder` to represent original string indices directly and mapping them cleanly in `computeRestoredText`.
- **Screen Return & Lifecycle Handling**: Preserved `revealOrder` across screen recreation using `rememberSaveable(targetText)` and tied P1 wave animations / 5s success display timelines to actual `RESUMED` lifecycle states (`withFrameNanos` active elapsed time tracking that pauses during background pause/leave and resumes without background time accumulation).
- **Success Timeline & Navigation Timing**: Implemented 5s success hold timeline with screen-wide edge glow effect (`P1SuccessConfig`) before triggering screen transition upon successful save.

## TASK-B2-03 & TASK-B2-05: P2 Morse Code Puzzle Screen, P1/P2 Completion Messages & Debug Taps

### Purpose of agent use
To implement the P2 Morse Code Decoder puzzle screen (`P2PuzzleScreen.kt`) with 3 keyword stages, Morse playback vibration/visual synchronization, paper manual overlay (`p2_manual_paper.json`), debug progression (`BuildConfig.DEBUG`), vibration unsupported handling, and P1/P2 completion message placeholders with queue acknowledgement and history preservation in `MessagesScreen`, along with debug tap advance in P1/Tutorial and 5s success display timing.

### Key prompts
1. Implement P2 Morse code puzzle screen with 3 stages, keyword decryption, vibration & visual signal timeline, paper manual help document, and debug tap advance.
2. Implement P1 and P2 completion message placeholders and chat queue acknowledgement with history preservation.
3. Add debug tap progression support to P1, P2, and Tutorial screens so animations can be inspected step by step.
4. Update home notification preview and message conversation list row preview to dynamically reflect the latest received message content.
5. Align P2 success flow with P1 (5-second read time, keyword summary phrase display, and cyan edge glow light effect).

### What the agent changed and verified
- Files: `AndroidManifest.xml`, `AppNavigation.kt`, `ProgressData.kt`, `ProgressState.kt`, `ProgressStore.kt`, `StoryIds.kt`, `WipAccessRules.kt`, `FirstContactScreen.kt`, `MessagesScreen.kt`, `TutorialScreen.kt`, `P1PuzzleScreen.kt`, `P2PuzzleScreen.kt`, `contracts.md`, `lottie/p2_*` assets
- Tests: `./gradlew testDebugUnitTest` (77 unit tests passed). `./gradlew assembleDebug` build succeeded.
- Device check: Verified via build outputs and unit tests. Real-device execution marked as `TODO(user)`.

### Errors and manual fixes
- **P1 Sensor Override Fix**: Fixed an issue where sensor samples immediately overwrote debug taps in P1; introduced `debugStageOverride` to hold debug tap progress stable without sensor interference.
- **Message Queue vs History Separation**: Distinguished between delivery pending queue (`pendingMessages`) and permanent conversation history so acknowledged messages remain visible in UNKNOWN chat.

## Architecture Design: P2 Content Decoupling & Config-Driven Localization

### Purpose of agent use
To design and document an architectural structure (`docs/spec/p2-content-decoupling.md`) that completely decouples narrative content (keywords like VERITAS → LUX → MEA, clues, hints, lore) from P2 puzzle logic and Lottie animations, ensuring zero hardcoding, centralized configuration, dynamic native text rendering, and robust boundary handling for variable word lengths and multi-word sentences.

### Key prompts
1. Propose an architectural structure to decouple story content from P2 puzzle logic and Lottie animations.
2. Define content configuration model items (stage answers, display text, light/dark clues, hints, lore, normalization rules, auto-generated vs author-specified rules).
3. Separate Lottie and text roles (reusable atmospheric effects vs dynamic native UI text rendering).
4. Analyze variable word lengths, multi-word sentences, character sets, length ranges, line wrapping, and minimum/maximum boundaries.

### What the agent changed and verified
- Files: `docs/spec/p2-content-decoupling.md`
- Tests: Architectural specification review and verification.
- Device check: N/A (Documentation artifact).

### Errors and manual fixes
- None.


