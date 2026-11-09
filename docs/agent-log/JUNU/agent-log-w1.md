# Agent Log — Week 1

- Member: JUNU
- Period: 2026-11-02 ~ 2026-11-13
- Model(s) used: Gemini 3.1 Pro (Android Studio Agent Mode)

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
