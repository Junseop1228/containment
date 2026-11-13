# Agent Log – Week 1 (11/02 – 11/13)

- Name / Student ID: JUNU / 22101995
- Model(s) used: Gemini 3.1 Pro (Android Studio Agent Mode)
- My changes to the team's Agent Tools this week: UI Implementation based on Jetpack Compose and Lottie

---

## Project Structure and Common Theme (TASK-B1-01)

**Goal**

I used the agent to set up the Compose project packages and shared theme.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | Project setup | Initialize project structure and package hierarchy under `com.example.containment`. | The prompt specified the package path and scope. |
| 2 | Theme setup | Set up Material 3 dark color scheme, SF typography, and theme scaffolding. | The prompt named the color scheme, typography, and theme components. |

**Changes and verification**

- Set up the package structure, `ContainmentTheme`, and color and typography files.
- Recorded at the time: basic build and emulator launch verified.

---

## Intro, Messages, Home, and Navigation (TASK-B1-02 / B1-03)

**Goal**

I used the agent to implement and refine the screen flow from the introduction to the P1 record, based on the Figma design and One UI guidelines.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | Screens and navigation | Implement Jetpack Compose UI and Navigation for Tutorial and P1 scope based on Figma design `QgVwfYfpJXl6p36a8mmlnw`. | The prompt specified the design reference and Tutorial/P1 scope. |
| 2 | Button contrast | Fix button text contrast on Cyan background (Dark text with bold weight). | The prompt explicitly requested dark, bold text on bright cyan backgrounds. |
| 3 | Home notifications and chat navigation | Overlay notification banner on actual Game Home, cleanup conversation list, fix UNKNOWN row click error, and apply First Screen vs Sub Screen Home Button rules. | Follow-up requests addressed layout and navigation problems in the initial output. |

**Changes and verification**

- Implemented Intro, Reset Error, Tutorial, Messages, Home, P1, Record Detail, and navigation.
- Recorded at the time: 11 unit tests passed; debug and release builds succeeded. Layouts were checked in Android Studio Preview and the emulator.

**Errors and corrections**

- Corrected the Compose compiler plugin configuration.
- Replaced white text on cyan buttons with dark text and moved message timestamps outside speech bubbles to prevent wrapping.
- Corrected callbacks and the back stack when opening the UNKNOWN conversation.

---

## Debug Progression Restrictions and Test APK (TASK-B1-03)

**Goal**

I used the agent to prevent debug taps from bypassing puzzles in release builds and to prepare an APK for device testing.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | Debug-only progression | Restrict TutorialScreen Next/Continue button and click progression to BuildConfig.DEBUG, and show an English notice in release builds. | The prompt distinguished behavior allowed in debug and release builds. |
| 2 | Test APK generation | Build release APK and sign with debug keystore as app-release-test.apk for real-device testing. | The prompt specified the test purpose and output file. |

**Changes and verification**

- Restricted manual Tutorial progression to `BuildConfig.DEBUG` and removed the fake status bar from PuzzleFrame.
- Recorded at the time: 11 unit tests, debug/release builds, and APK signature verification (v3) passed.
- Existing device record: I ran the app on my Galaxy S22 Ultra and recorded the result in the related PR.

---

## P1 Sensor and Save Integration with Visual Effects (TASK-B1-04 / B2-05)

**Goal**

I used the agent to connect Group C sensor judgments and Group A progression and persistence to Group B screens, and to apply existing Lottie assets.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | Sensor judgment integration | Integrate `SensorSampleEffect`, `TutorialShakeJudge`, and `P1TiltJudge` into Tutorial and P1 screens, mapping judge states/progress to Lottie composition parameters. | The prompt identified the existing classes and states to connect to the UI. |
| 2 | Success events and persistence | A group progression events (`ProgressEvent.TutorialCompleted`, `ProgressEvent.PuzzleSucceeded`) with save status confirmation. | The prompt distinguished sensor success from progression events and required save confirmation. |
| 3 | Visual integration | Replace Canvas-based visuals with Lottie compositions (`TutorialLottieView`, `P1WaveView`) | The prompt specified the screen components and animation behavior. |

**Changes and verification**

- Connected Tutorial/P1 state displays, success events, save retries, and record access conditions.
- Applied existing Lottie assets and adjusted the “Save Me” restoration and five-second success sequence.
- Recorded at the time: 77 unit tests passed; debug and release builds succeeded.
- Existing device record: I checked sensor integration and animation performance.

**Errors and corrections**

- Corrected the Lottie dependency and import namespace.
- Fixed character index mapping that displayed “Save ·e”.
- Refined the restoration completion latch and active elapsed-time calculation for the P1 success sequence.

---

## P2 Morse Code Puzzle and Completion Messages (TASK-B2-03 / B2-05)

**Goal**

I used the agent to implement the P2 decoding stages, vibration and visual signals, manual, and debug progression.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | P2 puzzle implementation | Implement P2 Morse code puzzle screen with 3 stages, keyword decryption, vibration & visual signal timeline, paper manual help document, and debug tap advance. | The prompt specified stages, signals, the manual, and debug functionality together. |
| 2 | Completion messages | Implement P1 and P2 completion message placeholders and chat queue acknowledgement with history preservation. | The prompt distinguished the pending message queue from conversation history. |
| 3 | Consistent success feedback | Align P2 success flow with P1 (5-second read time, keyword summary phrase display, and cyan edge glow light effect). | The prompt requested the same display duration and feedback as P1. |

**Changes and verification**

- Implemented the P2 screen, manual display, vibration and visual signals, and debug tap progression.
- Connected P1/P2 completion messages using placeholder text. Replacing it with story guidance remains a separate task.
- Recorded at the time: 77 unit tests passed and the debug build succeeded. My device execution was also recorded.

**Errors and corrections**

- Fixed sensor input overwriting debug progression state.
- Preserved displayed conversation history after acknowledging queued messages.

---

## Content Decoupling Proposal — Later Withdrawn

**Goal**

I used the agent to review a document proposal for separating keywords from puzzle logic.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | Architecture proposal | Propose an architectural structure to decouple story content from P2 puzzle logic and Lottie animations. | A draft was produced, but it was not adopted as the implementation direction. |
| 2 | Asset and text responsibilities | Separate Lottie and text roles (reusable atmospheric effects vs dynamic native UI text rendering). | The separation was reviewed but added unnecessary scope to the current task. |

**Changes and verification**

- Created a draft of `docs/spec/p2-content-decoupling.md`. This was documentation work, not implementation or device verification.
- Later decided to handle keyword changes through asset edits, withdrew the proposal, and removed the document.

---

## P3 Ambient Light Puzzle and UI Refinement (TASK-B2-03)

**Goal**

I used the agent to implement a puzzle that reveals letter fragments in photographs through ambient light, then refine answer submission, stage transitions, and word restoration.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | P3 implementation | CONTAINMENT의 P3 조도센서 퍼즐을 구현해줘. 콘셉트는 “암실의 증거”이며, 제작된 Lottie 에셋을 사용해 실제 센서 입력부터 정답 확인, 기록 열람까지 연결하는 것이 목표다. | The agent produced an initial implementation connecting the light sensor to existing Lottie assets. |
| 2 | Verification fixes | 현재 P3 ‘암실의 증거’ 구현의 검증 결과를 바탕으로 문제를 수정해줘. | The tick mechanism and persistence fields were improved, but not all issues were resolved. |
| 3 | Word restoration and button contrast | 현재처럼 VER / --- / ---를 독립된 세 칸으로 배치하지 말고, 하나의 연속된 밑줄 위에서 한 단어가 점차 복원되는 UI로 만들어. | Follow-up instructions replaced separate slots with one word display and addressed answer spoilers and button contrast. |
| 4 | Stage transition reset | 현재 P3 UI 개선에 다음 단계 전환과 사진 개수 처리도 추가해. | The prompt specified selecting the first photo in the next stage and deriving the UI from the fragment count. |

**Changes and verification**

- Added `P3DarkroomJudge`, `LightSensorSampler`, `P3PuzzleScreen`, and progression and persistence fields.
- Added ticks so hold timing can advance under constant light, and refreshed state immediately after answer submission.
- Displayed letters above one continuous underline and used dark text on bright buttons. Stage transitions select Photo 01, and photo counts are derived from fragment lists.
- The implementation at this point used VERITAS/LUX/MEA with 3/3/3 photos. Connecting the latest content and the complete post-puzzle flow remains follow-up work.
- Recorded at the time: 80 unit tests passed and the debug build succeeded. Device verification remains incomplete.

**Errors and corrections**

- Fixed missing P3 persistence fields and hold timing that depended solely on sensor callbacks.
- Removed the full judge reset on resume. This alone did not establish state preservation across screen recreation.
- Unsupported sensors, waiting for the first sample, final record/message integration, and save failure handling remain unresolved items.

---

## Recorder and Gallery Screens with Puzzle Entry Points

**Goal**

I used the agent to add simulated apps so players can explore the recorder and gallery from Home and enter P2 and P3 respectively.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn’t) |
|---|---|---|---|
| 1 | Simulated app implementation | CONTAINMENT의 게임 내 OS에 녹음기와 갤러리 앱을 구현해줘. … 최종 연결 방향은 P2 → 녹음기, P3 → 갤러리다. | List/detail screens and puzzle entry routes were added, but a natural transition from app content into the puzzle still needs work. |

**Changes and verification**

- Added recorder/gallery list and detail screens, Home icons, and navigation routes.
- Used existing prerequisites to restrict access to P2/P3.
- Recorded at the time: 80 unit tests passed and the debug build succeeded. Full device flow verification remains incomplete.
- Gallery imagery, the separate puzzle start buttons, UNKNOWN guidance, and P3 follow-up records and messages still need refinement.
