# Agent Log — Week 4

- Member: Hong Minji (callmeminji) / Student ID: 22102017
- Project: CONTAINMENT
- Period: 2026-11-28 ~ 2026-12-04
- Model(s) used: OpenAI Codex, Android Studio `studio_*` MCP. 화면 표시 모델명·추론 수준 및 작업별 모델 변경 여부는 TODO(user).
- Team Agent Tools: 이 기록에서 확인한 작업에는 팀 스킬 설정 변경 없음.
- 근거: [검증 기록](../../verification.md), [통합 계약](../../spec/contracts.md), 아래 Git 커밋·PR과 작업 대화. 사용자·팀원 보고, Agent 실행 결과, 미확인 항목을 구분했다.

## TASK-A-HOTFIX-01 / FINAL-22A·23A — 계정별 저장·복원과 자동 백업 통합

### Purpose of agent use
실제 Google 계정에서 비활성화된 New Game의 분기를 추적하고, 기존 계정 저장 구현을 최신 팀 코드에 통합해 별도 저장소를 중복 구현하는 일을 피했다.

### Key prompts
1. “Do not remove the DEBUG-only restriction from the old shared repository path.”
2. “Integrate the existing A-group implementation with the latest main.”
3. “Distinguish implemented, merged, connected and verified features.”

### What the agent changed and verified
- Agent는 `f5f7f44`의 `TitleLobbyUiState.canUseLocalSave`가 개발 세션만 허용하던 원인을 바탕으로 기존 `AccountLocalSaves` 경로를 통합했다. Google UID와 Ready 저장소 일치, 게스트 이전 동의, 새 게임 덮어쓰기 확인, 저장 성공 뒤 화면 전환, Continue 복원, 계정·회차가 바뀐 뒤 늦은 이벤트 차단을 유지했다.
- 자동 백업의 요청 중복 제거·재시도, 본인만 읽고 쓰는 백업, 완료 엔딩 이력을 보존했다. 위치 PR #47·날씨 PR #48의 이벤트는 계정·회차가 일치하는 경로로 연결했다. 변경은 `4332dfd`, PR #50 병합 `f6def67`에서 확인된다.
- 대상 JVM 88개, 전체 JVM 378개 통과 및 Debug APK 성공. 사용자·팀원이 보고한 실제 Google 로그인 후 버튼 비활성화가 출발점이었다. 수정 이후 전체 Google 로그인·Continue 실기기 경로는 별도 검증 항목으로 남겼다.

### Errors and manual fixes
- 기존 통합 검증은 DEBUG 세션 중심이었다. 사용자와 기술 리드가 실제 로그인 분기에서 재현·원인을 확인했고, Agent는 기존 공용 저장소의 DEBUG 제한을 유지하면서 계정별 경로를 통합했다.

## TASK-A-FINAL-24 — 엔딩 통계 피드와 P4·최종 동작 계약 점검

### Purpose of agent use
집계만 읽는 통계 피드를 준비하고, 팀원의 P4 및 물리 동작 PR과 A군 저장 API의 경계를 확인했다.

### Key prompts
1. “Do not claim PR approval without inspecting the actual changes.”
2. “Never allow button clicks, animation completion or biometric authentication alone to fabricate physical operation success.”
3. “Do not embed administrator credentials or expose private user saves.”

### What the agent changed and verified
- Agent는 `EndingStatsFeed`에서 정상·빈·잘못된 집계를 구분하고 읽기 실패, 재시도, 취소를 처리했다. 개인 저장 대신 고유 플레이어 집계를 전달한다. 초기 집계 코드 `666e948`, Android 검증 `f0ce9f6`, 피드 `43e23ef`, PR #54 병합 `2a53699`가 근거다. 대상 JVM 43개 통과.
- PR #52 P4 정답 판정과 PR #53 RESET·RELEASE·SEAL의 3초 유지 판정은 팀원 작업이다. A군은 기존 `FinalOperationRequest`와 `FinalOperationObserver`, `beginFinalOperation`·`confirmFinalOperation`을 접점으로 유지했다. P4의 필수 여부나 D5 순서는 이 단계에서 변경하지 않았다.

### Errors and manual fixes
- 확인 가능한 작업 기록에 별도 Agent 오류나 사용자 수동 수정 내역이 없다.

## TASK-A-FINAL-25 — 계정 영구 단서와 히든 엔딩

### Purpose of agent use
회차와 계정의 근거 수명을 분리하고 저장·백업·엔딩 조건에 동일한 정책을 적용했다.

### Key prompts
1. “Verified task success and evidence persistence use the same atomic save transaction.”
2. “Do not infer account ownership or invent evidence for legacy saves.”
3. “Do not accept arbitrary QR strings as verified evidence.”

### What the agent changed and verified
- Agent는 `RunProgress`, `ProgressRepository`, `AccountLocalSaves`의 v7 저장 경로에서 검증된 날씨·외부 기록을 계정에, 위치를 현재 회차에 보존했다. New Game은 회차 근거만 초기화한다. 완료 이력과 영구 단서를 보존하며, 저장 실패·중복·계정 전환을 처리한다. `cddc0cc`, PR #55 병합 `7e62ad0`.
- 기존 세 히든 엔딩 조건을 보존했다. Residual Signal은 이번 회차 전 Clean Slate와 영구 날씨, Mutual Agreement는 Trust·Control과 이번 회차 위치, Broken Protocol은 Trust·Control과 검증된 영구 외부 기록에 각 전용 선택지가 필요하다. `specialChoices`·`submitSpecialChoice`와 검증된 외부 기록 수신 경계를 제공했다. QR 검증·스캔 및 선택 화면은 팀원 담당이다.
- 대상 JVM 61개, 전체 JVM 403개, 로컬 Emulator 규칙 검사 31개 통과 및 Debug APK 성공. 기존 저장에 영구 근거를 추정해 추가하지 않았다.

### Errors and manual fixes
- 확인 가능한 작업 기록에 별도 Agent 오류나 사용자 수동 수정 내역이 없다.

## TASK-A-FINAL-26·27·29 — Firestore 글로벌 통계와 출시 통합 확인

### Purpose of agent use
민감 정보 없는 집계만 배포할 수 있도록 A군 공급자와 게시 경로를 완성하고, 출시 전 코드 연결과 운영 작업의 책임을 확인했다.

### Key prompts
1. “Authenticated clients may read only that aggregate document.”
2. “Do not execute production deployment, production data reads or publication without the user's explicit approval of the identified project and operations.”
3. “실행하지 않은 테스트를 통과했다고 보고하지 말 것”

### What the agent changed and verified
- Agent는 `FirestoreEndingStatsProvider`, 검증 피드, `scripts/play-stats-prod.mjs`, Firestore 규칙과 계약을 연결했다. `public_stats/ending_summary`의 스키마 v1 집계만 비익명 인증 사용자에게 읽기 허용한다. 일반 클라이언트는 쓸 수 없다. 관리자 스크립트로 수동 게시하며 정상·빈·미게시·형식 오류·읽기 실패 상태를 구분한다. `706c629`, PR #56 병합 `9debdd8`.
- 대상 JVM 63개, 전체 JVM 427개, Node 11개, 로컬 Emulator 규칙 검사 47개 통과 및 Debug APK 성공. PR #57 위치 진입점 병합은 `317828b`, 이후 B군 통계 화면 연결은 `c5c39f9`에서 확인했다. A군 검증 결과와 팀원 연결 작업을 구분했다.
- **사용자 작업** — 운영 Firestore 규칙 적용과 `public_stats/ending_summary` 최초 게시 완료를 사용자가 보고했다. Agent는 로컬 코드·규칙 검증 및 운영 준비를 맡았다. 이번 기록 작성 중 운영 Firebase에 접속하지 않았다.

### Errors and manual fixes
- 확인 가능한 작업 기록에 별도 Agent 오류나 사용자 수동 수정 내역이 없다.

## TASK-A-FINAL-30 — 검증된 P4 정답의 진행·저장 연동

### Purpose of agent use
C군 Vosk 인식 결과와 정답 판정을 분리하고, 검증된 정답만 현재 계정·회차의 진행으로 원자적으로 확정했다.

### Key prompts
1. “단순 음성인식 성공만으로 P4 완료 처리하지 말고 검증된 정답 성공 이벤트를 사용한다.”
2. “불명확한 진행 조건 때문에 기존 게임 완주 경로를 차단하지 않음”

### What the agent changed and verified
- Agent는 C군 PR #60의 Vosk·화면·저장 변경(`9519b8a`, `8380eaa`, `d8a31ff`)과 A군 경계를 대조했다. 기록 확인 전·미검증 결과·중복·오래된 화면 또는 계정·회차 결과를 차단하고, 커밋 후 확정하며 실패 시 재시도할 수 있게 했다. 재실행 복원, 새 회차 P4 초기화, 영구 단서·완료 이력 보존을 검증했다. 기존 D1~D5 및 최종 선택 경로를 유지했다.
- 대상 JVM 183개, 전체 JVM 440개, Emulator 규칙 검사 50개 통과 및 Debug APK 성공. 로컬 v1~v8 복원과 v6/v7 백업 호환을 검증했다. 실제 음성 정답·오답 및 앱 재실행 실기기 확인은 TODO(user).
- 커밋 `c2e70ce`는 PR #61(`da89f78`)로 병합됐다. FINAL-33에서 fetch 후 `origin/main` `c43ef66`의 조상으로 확인했다.

### Errors and manual fixes
- 확인 가능한 작업 기록에 별도 Agent 오류나 사용자 수동 수정 내역이 없다.

## TASK-A-FINAL-31 — 재설치 후 이력 복원 및 후속 백업 오류 수정

### Purpose of agent use
팀원이 제보한 재설치 후 엔딩 이력 미복원 및 신규 엔딩 미업로드를 각각 재현하고, 같은 계정에서 기존 서버 이력과 새 이력을 함께 보존하도록 수정했다.

### Key prompts
1. “서버 복원 상태가 확정되기 전 빈 로컬 데이터로 자동 백업하지 않도록 보호”
2. “보안 규칙을 단순 완화하여 문제를 우회하지 않는다.”

### What the agent changed and verified
- Agent는 `AccountLocalSaves.prepare`가 로컬만 읽고, 재설치에서 생성된 새 `local_owner_id`·`source_id`가 서버의 기존 문서와 충돌하는 경로를 재현했다. 운영 오류 응답은 미확인이다.
- `GameBackupRecovery`, `AccountGameBackup`, `FirestoreGameBackupRemote`, `AccountLocalSaves`, `ProgressRepository`에서 세션·UID·스키마·회차·이력 참조를 검증하고, 이력 중복 제거와 영구 단서 병합을 한 번의 로컬 저장으로 확정했다. 이후 서버 식별자·버전 기준으로 이전 이력을 보존하면서 새 이력과 `current`를 함께 백업한다. 복원 전 자동 백업과 전환 후 늦은 결과를 차단하며, 서로 다른 활성 회차는 양쪽을 보존하고 충돌로 표시한다. 운영 규칙 변경 없이 v6/v7 호환을 유지했다.
- JVM 격리 저장소에서 엔딩 1 백업 → 재설치 복원 → 엔딩 2 백업 → 다시 재설치해 두 엔딩 복원을 확인했다. 대상 JVM 87개, 전체 JVM 445개 통과(실패·건너뜀 0개), 로컬 Emulator 규칙 검사 57개 통과 및 Debug APK 성공. Emulator에서는 타 계정 조회 거절·서버 식별자 보호·원자적 쓰기를 확인했다. Android Firebase SDK 실기기 재현은 TODO(user).
- FINAL-31 작업 당시 변경은 미커밋 상태였다. 이후 로컬 `9a64f10`이 원격 복원 브랜치에 게시됐고, `origin/main`에는 PR #65(`0140b18`)의 복원 커밋 `1b1f154`와 로그인 동기화 `7166fce`가 포함됐다. `9a64f10` 자체는 main의 조상이 아니다.

### Errors and manual fixes
- 첫 Emulator 실행에서 Agent가 재현 테스트 블록을 값 선언 앞에 배치해 `ReferenceError`가 발생했다. Agent가 초기 백업 데이터 생성 뒤로 옮겨 재실행했고 57개가 통과했다. 이 오류에 대한 사용자 수동 수정은 확인되지 않았다.

## TASK-A-FINAL-34 — 최신 main 통합 검증

### Purpose of agent use
최신 main의 실제 호출 경로, 이전 저장 호환성, 테스트를 검증하고 제출 문서를 준비했다.

### Key prompts
1. “기존 저장 복원 브랜치 전체를 병합하거나 제품 코드를 중복 적용하지 않는다.”
2. “구현 완료, main 병합, 실제 연결, 자동화 검증, 실기기 검증을 구분한다.”

### What the agent changed and verified
- `origin/main` `c43ef66`에서 PR #58·59·60·61·63·65 병합을 확인했다. 전용 브랜치에 `528019a`의 W3·W4만 가져왔다. 제품 코드 및 운영 환경을 변경하지 않았다.
- 제출 기능: Google 로그인과 계정별 New Game·Continue, P1~P4 확정 저장, D1~D5와 Trust·Control, 엔딩 도감·읽기 전용 Replay, 위치·날씨·QR 검증 이벤트, 자동 백업·로그인 서버 복원, 글로벌 통계. P4는 세 번째 기록 뒤 선택 과제다. 엔딩 9개 판정은 A군에 구현되어 있으며 실제 경로 제약은 아래와 같다.
- 전체 JVM 527개 통과(실패·건너뜀 0개), Debug APK 성공. 로컬 Emulator 프로필 19개, 백업·통계 57개, QR 9개 통과. Node 단위 11개 및 로컬 Emulator의 기존 집계 시나리오 성공. 실기기와 Android instrumentation은 미실행했다.
- `FinalOperationInteraction`은 RESET·RELEASE의 센서 성공만 전달한다. SEAL은 카메라 입력 연결을 기다리며 운영 선택지에서 제외된다. `specialChoices`·`submitSpecialChoice`는 생산 화면 호출부가 없다. B군 선택 화면과 C/B군 SEAL 입력 연결이 필요하다.

### Errors and manual fixes
- 최초 Node 집계 실행은 기존 로컬 집계 테스트에 Emulator 환경이 없어 실패했다. 제품 소스 변경 없이 격리된 demo 환경에서 별도로 재실행했다.

### 실기기 체크리스트
- [ ] 별도 테스트 계정 A/B로 Google 로그인, 새 게임, 재실행 후 Continue, 계정 전환 시 다른 계정 저장과 이력 미노출.
- [ ] P1~P3와 기록·D1~D5 순서, P4 음성 정답·오답 및 일시정지·이탈 후 늦은 결과 차단, 재실행 후 P4 보존.
- [ ] 위치는 새 회차에서 초기화. 날씨와 상대 계정의 검증된 QR은 같은 계정 새 회차에서 보존. 본인·미등록 QR은 거절.
- [ ] 실제 RESET·RELEASE 성공, 완료 엔딩 도감·Replay 및 게시 통계 표시. SEAL과 히든 선택은 담당군 연결 후 검증.
- [ ] 엔딩 1 백업 → 별도 테스트 설치 재설치·복원 → 엔딩 2 백업 → 재설치·두 엔딩 복원. 오프라인 로컬 진입 뒤 복구하여 재로그인하고 이전 이력과 신규 백업 확인.

## 최종 제출 전 확인

- TODO(user) Android Studio에 실제 표시된 모델명·추론 수준을 확인하고 문구를 검토한다.
- FINAL-33에서 FINAL-30 PR #61과 FINAL-31 PR #65가 최신 main에 병합된 것을 확인했다.
- TODO(user) 분리된 계정·테스트 설치에서 Google 로그인, New Game·Continue, 실제 P4 정답·오답, 엔딩 1 백업 → 재설치·복원 → 엔딩 2 백업 → 재설치·두 엔딩 복원을 확인한다. 두 활성 회차가 충돌할 때의 선택 정책은 필요 시 합의한다.
- W4 기록 작업은 문서만 작성했다. 기존 W3 기록과 QA 저장, 소스, 운영 Firebase를 변경하지 않았다. 제출 파일은 사용자 검토 후 커밋·푸시한다.
