# Agent Log — Week 3

- Member: JUNU
- Period: 2026-11-21 ~ 2026-11-27
- Tool used for these changes: Codex desktop coding agent.
- Android Studio reference model: Gemini 3.1 Pro (Android Studio Agent Mode), as recorded in the Week 2 log. This identifies the existing Android Studio setup separately from the tool that authored these changes.

## TASK-B1-06 Google Authentication

### Purpose of agent use
Connect the lobby's existing authentication callbacks to Credential Manager and Firebase Authentication while preserving the existing local game save.

### Key prompts
1. "이제 로비에서 진행하는 구글 로그인을 실제로 구현하려는데 먼저 계획부터 짜자 내가 뭘 미리 해놔야하지"
2. "아직 준비 전 — 코드부터 진행", "메인에서 가져와서 브랜치 ㅁ나들어놔"
3. "그럼 firebase 버전을 낮ㅊ투자"

### What the agent changed and verified
- Added the Google credential picker, Firebase token exchange, sign-out, retained session restoration, retry/cancel/error handling, and development-session separation.
- Preserved the shared local save and blocked real-account New Game/Continue until account-save binding is implemented by Group A and connected by Group B.
- Built from main `85ef16b` on `feature/task-b1-06-google-auth`; preserved the first stage as local commit `d27fd66` and moved the branch to the main workspace as requested.
- Authentication-stage debug build and 201 JVM tests passed. The user later confirmed Google sign-in works. Session restore, sign-out, rotation, and account-switch device checks remain TODO(user).

### Errors and manual fixes
- Firebase BoM 35.2.0 resolved Kotlin 2.4 metadata incompatible with the existing compiler. Lowered BoM to 34.0.0 at the user's request; Google Services remains 4.6.0.
- The configuration was initially in the original checkout rather than the separate worktree. Copied the user-supplied file without inspecting its contents, kept it excluded from Git, and retained the latest file when switching workspaces. The user supplied Firebase configuration and performed the login check.

## TASK-B1-07 Firestore User Profile and Group A Handoff

### Purpose of agent use
Create only the authenticated user's profile document to verify login-related database access and document the remaining account-save work for review.

### Key prompts
1. "그럼 일단 로그인만 확인하게 유저테이블만" / "넣어놓자"
2. "로그인은 되고 유저저장도 되는데 New Game 버튼을 눌러도 다음 전개가 안되네"
3. "그럼 A군이 해주어야ㅕ 하는 일을 정리해서 PR에 올려보자 로그인은 확인했어"

### What the agent changed and verified
- Added merge writes to `users/{uid}` for user_id and optional display_name. Existing permanent_facts are retained; email, tokens, and game progress are not uploaded.
- Added separate profile save status and retry, timeout handling, and late-result protection on logout/account changes.
- Added Firestore security rules and a localhost-only Auth/Firestore emulator test script. Final code validation: 210 JVM tests passed; debug build succeeded; 19 emulator checks passed. The user confirmed login and users-document storage. Other device checks remain TODO(user).
- Added `account-save-handoff.md` with Group A's one-time legacy-save binding, UID-specific storage/repository selection, reset/restore API, and backup requirements, plus Group B's follow-up UI wiring. No Group A package or game-save format was edited.

### Errors and manual fixes
- The user reported that New Game does not proceed after real login. Confirmed the deliberate save-binding gate; documented the A/B follow-up instead of bypassing ownership validation. Firestore console configuration and user device operations were performed by the user; details of the device and deployed rules remain TODO(user).

## TASK-B1-08 Home Weather Card

### Purpose of agent use
Implement the One UI style weather card on the in-game home screen fetching temperature data for Seoul via `WeatherClient`, handle loading/error/refresh states cleanly, fix small screen layout truncation issues, and write comprehensive unit tests.

### Key prompts
1. "CONTAINMENT 앱 내부의 가상 홈 화면에 날씨 카드를 구현해줘. 먼저 AGENTS.md와 관련 작업 문서를 읽고, 변경할 파일과 검증 계획을 설명한 뒤 구현해줘. 현재 브랜치 feature/weather-map-ui에서 진행하고 기존 변경사항은 보존해줘."
2. "현재 feature/weather-map-ui 브랜치의 홈 날씨 카드 구현을 보완해줘. AGENTS.md와 TASK-B1-08, docs/verification.md의 2026-11-27 점검 내용을 먼저 읽고 진행해. 기존 미커밋 변경을 보존하고, 이번에는 날씨 카드와 관련 테스트만 수정해. 아이콘 리소스와 C군 weather/ 패키지는 수정하지 마."

### What the agent changed and verified
- Created `HomeWeatherUiState` (`Initial`, `Loading`, `Success`, `Error`) and `HomeWeatherViewModel` managing state flow, auto-fetch on initial home entry, duplicate request blocking, last success data retention on refresh, refresh error handling, and cancellation safety.
- Created `HomeWeatherCard` with One UI styling, displaying location ("Seoul"), temperature, observation timestamp, and Refresh/Retry buttons.
- Arranged observation time and update failure notice in a vertical `Column` layout to prevent text clipping on narrow screens and large font scales.
- Added Compose Previews for Loading, Success, Error, Refreshing, RefreshError, and a narrow screen with large font scale (`widthDp = 280`, `fontScale = 1.5f`).
- Integrated `HomeWeatherCard` into `HomeScreen` and `FirstContactScreen`, with `verticalScroll` container support to handle small screens and accessibility text scaling.
- Connected `HomeWeatherViewModel` in `AppNavigation` under `Routes.HOME`.
- Added unit tests in `HomeWeatherViewModelTest` using `CompletableDeferred` to verify in-flight refresh state (`isRefreshing = true`, previous values retained, `refreshError` cleared, duplicate calls blocked) and response handling (success and failure).
- Ran `:app:testDebugUnitTest :app:assembleDebug --console=plain` (all 271 unit tests passed, debug build succeeded) and `git diff --check`.
- Updated `docs/tasks/B.md` and `docs/verification.md`. Real-device checks remain `TODO(user)`.

### Errors and manual fixes
- Initial layout placed observation time and update failure notice in a single `Row` without weight, creating potential text truncation on small screens with large font scale. Resolved by switching to a vertical `Column` layout and adding a small-screen preview.
- `FakeNetworkStatusChecker` property name in unit test clashed with Kotlin JVM getter `isConnected()`. Renamed internal property to `connected` to eliminate JVM signature clash.
