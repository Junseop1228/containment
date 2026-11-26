# Agent Log – Week 3 (11/21 – 11/27)

- Name / Student ID: JUNU / 22101995
- Model(s) used: Gemini 3.1 Pro (Android Studio Agent Mode)
- My changes to the team's Agent Tools this week: UI Screen 

## TASK-B1-06 Google Authentication

**Goal**
Connect the lobby's authentication callbacks to Credential Manager and Firebase Authentication while preserving the existing local game save.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Plan Auth Integration | "이제 로비에서 진행하는 구글 로그인을 실제로 구현하려는데 먼저 계획부터 짜자 내가 뭘 미리 해놔야하지" | Clear scope request allowed identifying required Firebase configuration and branch setup before editing code. |
| 2 | Implementation & Branching | "아직 준비 전 — 코드부터 진행", "메인에서 가져와서 브랜치 만들어놔" | Specifying branch creation from main ensured changes stayed isolated on `feature/task-b1-06-google-auth`. |
| 3 | Version Downgrade for Compiler Match | "그럼 firebase 버전을 낮추자" | Directing the agent to lower Firebase BoM to 34.0.0 resolved Kotlin metadata compiler incompatibility. |

## TASK-B1-07 Firestore User Profile and Group A Handoff

**Goal**
Create the authenticated user's profile document (`users/{uid}`) to verify database access and document the remaining account-save handoff for review.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Profile Document Creation | "그럼 일단 로그인만 확인하게 유저테이블만 넣어놓자" | Restricted scope to `users/{uid}` without touching game save structures or adding unauthorized fields. |
| 2 | Identify Save Gate Limitation | "로그인은 되고 유저저장도 되는데 New Game 버튼을 눌러도 다음 전개가 안되네" | Prompted investigation into deliberate account-save gate (`canUseLocalSave`), confirming local save binding is Group A's scope. |
| 3 | Group A Handoff Documentation | "그럼 A군이 해주어야 하는 일을 정리해서 PR에 올려보자 로그인은 확인했어" | Prompted creating `account-save-handoff.md` to specify exact contracts needed for Group A integration. |

## TASK-B3-03 Ending Screens and Navigation Refinement

**Goal**
Fix remaining ending screen bugs, connect entry points from Lobby and Archive, implement narrative paragraph fade-in/tap state machine, isolate debug preview from persistent saves, and guarantee idempotent operation retries and replay flow.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Task Scope & Logging | "CONTAINMENT 엔딩 화면의 남은 문제를 수정하고, 사용한 프롬프트와 실제 작업 결과를 Week 3 agent log에 기록한다." | Comprehensive prompt covering ending screen fixes, entry points, and log updates. |
| 2 | Branch & Preservation | "작업 브랜치: feature/task-b3-03-ending-screens", "기존 미커밋 작업을 보존한다. 브랜치 초기화, 기존 작업 덮어쓰기, 임의 stash 적용을 하지 않는다." | Strict constraints prevented data loss or workspace resets during refactoring. |
| 3 | Planning & Execution | "수정 전에 대상 파일·구현 순서·테스트 계획을 설명한다." | Mandatory planning step ensured clear target files, step-by-step logic, and verification plan before editing. |
| 4 | Fix Entry Points & Retries | "로비에서 엔딩 도감에 진입할 수 있게 하고, 최종 선택 진입점을 연결한다. 완료 저장 재시도 시 최초 runId·방향·시각을 보존한다." | Specifying timestamp preservation and prerequisite checks ensured idempotent saves without pending conflicts. |
| 5 | Debug Separation & Replay | "일반 플레이의 수동 완료 버튼을 제거하고, 별도 debug 전용 확인 경로에서 9개 엔딩을 확인할 수 있게 한다. Replay 시 가짜 CompletedRun을 만들지 않는다." | Clear separation prevented debug actions from polluting persistent repository data or fake run objects. |
| 6 | Paragraph Fade & Tap Machine | "새 문단은 alpha=0에서 시작하고, 페이드 중 첫 탭은 현재 문단 완성, 그다음 탭은 다음 문단으로 이동한다. 회전 시 상태를 유지한다." | Explicit state machine rules ensured precise Compose animation, tap handling, and `rememberSaveable` rotation state. |

## TASK-B1-08 D1–D5 Choice Chat UI

**Goal**
Implement a reusable choice-based chat UI for D1–D5 dialogues in the UNKNOWN chat room with an animated sliding choice panel, optimistic right-aligned user speech bubbles, UNKNOWN follow-up responses upon save confirmation, retry mechanisms on save failure, and state restoration via `DialogueAccessRules` and `RunCommand.Choose`.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Choice Chat UI Implementation | "기존 Messages 앱의 UNKNOWN 대화방을 기반으로 D1–D5에서 재사용할 선택형 채팅 UI를 구현해줘.<br><br>화면과 동작<br>- 기존 메시지 화면의 테마, 상단바, UNKNOWN 수신 말풍선 디자인을 재사용한다.<br>- 답변을 선택해야 할 때 화면 하단의 키보드 영역에 해당하는 선택지 패널이 아래에서 올라온다. 실제 시스템 키보드는 사용하지 않는다.<br>- 패널에는 A/B/C 선택지 3개를 세로로 배치한다. 긴 문구는 줄바꿈하며 버튼 전체를 누를 수 있게 한다.<br>- 패널은 메시지 목록 아래에 공간을 차지하도록 배치해 마지막 메시지를 가리지 않는다.<br>- 선택지를 누르면 해당 문구를 UNKNOWN 메시지의 반대편인 오른쪽 사용자 말풍선으로 즉시 표시한다.<br>- 동시에 패널은 아래로 내려가 사라져 메시지 이력이 깔끔하게 보이게 한다. 새 선택이 필요할 때 다시 올라온다.<br>- 확정한 대화에서는 선택지 패널을 다시 표시하지 않는다. 기존 대화방의 뒤로가기·홈 이동 동작을 유지한다.<br>저장과 상태 처리<br>- 선택 직후 표시하는 사용자 말풍선은 저장 중 상태로 취급한다. 저장이 성공하면 전송 완료 상태로 확정한다.<br>- 저장 실패 시 해당 말풍선에 실패 상태와 재시도를 제공한다. 같은 선택을 재시도하고 다른 선택이나 다음 대화로 진행하지 않는다.<br>- 연속 탭으로 중복 전송되지 않게 한다.<br>- 저장된 답변은 화면 재진입·앱 재실행 후에도 오른쪽 말풍선으로 복원한다.<br>- 새 메시지나 선택 패널이 나타날 때 최신 대화를 확인할 수 있게 스크롤을 처리하되, 이전 이력을 읽는 중에는 강제로 이동시키지 않는다.<br>구현 범위<br>- AGENTS.md를 따르고 B군 작업 카드와 새 feature/ 브랜치를 준비한다. 기존 미커밋 변경은 보존한다.<br>- 수정 범위는 ui/, navigation/과 관련 작업 문서로 제한한다.<br>- DialogueId, ChoiceId, DialogueAccessRules, RunCommand.Choose와 기존 저장 계약을 재사용한다.<br>- D1–D5 공통 UI를 만들되 실제 해금은 현재 규칙을 따른다. D3–D5를 임의로 해금하지 않는다.<br>- 대사와 선택지 문구는 교체 가능한 표시 데이터로 분리하고, 미정인 내용은 Preview용 예시로만 사용한다.<br>- 기존 도입 메시지 읽음 처리와 퍼즐 후 메시지 확인 처리를 유지한다.<br>- 구현 전에 변경 파일과 테스트 계획을 설명하고, 완료 후 검증 결과와 실기기 확인 항목을 보고한다." | Detailed prompt providing complete specs for choice panel, user speech bubbles, retry behavior, scroll preservation, and contract constraints. |
| 2 | UNKNOWN Follow-up Responses | "D1–D5의 각 A/B/C 선택지에 짧은 UNKNOWN 후속 답변을 정의한다. 답변은 선택한 말에 자연스럽게 반응하는 1–2문장으로 작성하고, 새로운 사건이나 해금 조건은 추가하지 않는다. 사용자 선택 직후 선택 패널을 내리고 오른쪽 사용자 말풍선을 표시한다. 저장 성공 후 대응하는 UNKNOWN 답변을 왼쪽에 표시하며, 재진입 시 저장된 선택으로 같은 답변을 복원한다. 임시 대사는 추후 시나리오에 맞게 교체할 수 있도록 분리한다." | Explicit requirements for UNKNOWN follow-up responses, UI sequence (saving -> confirmed -> follow-up display), and restoration behavior. |
| 3 | Agent Log Update | "이 대화들을 프롬프트 원본을 포함해서 log-w3에 저장해줘" | Prompted saving all actual prompt texts and verification details into Week 3 agent log. |

**Changes and Verification**
- **Files Modified/Created**:
  - `docs/tasks/B.md` (Added TASK-B1-08 task card & ACs)
  - `docs/verification.md` (Recorded TASK-B1-08 verification results)
  - `app/src/main/java/com/example/containment/ui/screens/ChatChoiceDisplayData.kt` (Separated dialogue & choice prompt/follow-up texts)
  - `app/src/main/java/com/example/containment/ui/screens/ChatChoiceStateHolder.kt` (State holder for optimistic choice submission & retry)
  - `app/src/main/java/com/example/containment/ui/components/ChoicePanel.kt` (Slide-up keyboard area choice panel UI)
  - `app/src/main/java/com/example/containment/ui/components/SentMessageRow.kt` (Right-aligned user speech bubble UI)
  - `app/src/main/java/com/example/containment/ui/screens/MessagesScreen.kt` (Integrated choice panel, prompt/choice/follow-up chat log rendering, scroll handling)
  - `app/src/main/java/com/example/containment/navigation/AppNavigation.kt` (Wired `ChatChoiceStateHolder` to `MessagesScreen`)
  - `app/src/test/java/com/example/containment/ui/ChatChoiceStateHolderTest.kt` (Unit tests for choice saving, double-tap protection, retries, and restoration)
- **Unit Tests**:
  - Ran `:app:testDebugUnitTest` -> 266 tests passed (0 failures).
  - All `com.example.containment.ui.*` tests passed (82 tests).
- **Errors and Manual Fixes**: None.


