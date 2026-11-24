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
