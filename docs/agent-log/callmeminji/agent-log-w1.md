# Agent Log — Week 1

- Member: 홍민지 (callmeminji)
- Period: 2026-11-09 ~ 2026-11-13
- Agent: Codex
- Model displayed: 6.1 Sol
- Reasoning level: Low
- 확인 근거: 사용자가 현재 화면의 `6.1 Sol · Low` 표시와 작업 중 모델을 변경하지 않았음을 확인함.

## TASK-A2-01 WIP progress state and access rules

### Purpose of agent use
WIP 진행 상태·이벤트·접근 조건을 분리하고, 초보자도 검토할 수 있도록 설계와 검증 결과를 설명받기 위해 사용했다.

### Key prompts
1. 문서와 현재 코드를 읽고 WIP 상태·이벤트 설계를 한국어로 설명. 파일 수정·Git 실행 없이 문서 차이 확인.
2. WIP 모델과 접근 조건만 구현. 첫 기록은 작업실 사진·메모 묶음, [확인 완료] 기준은 임시 연결안으로 문서화. 기존 변경 보존, UI·센서·빌드 설정 수정 및 commit·push·merge 금지.
3. 테스트는 초기 상태와 진행 사실별 접근 계산에 집중하고 이벤트 중복·순서 검증은 A2-02로 남길 것.

### What the agent changed and verified
- Files: story/StoryIds.kt, ProgressState.kt, ProgressEvent.kt, WipAccessRules.kt 및 WipAccessRulesTest.kt 추가. docs/spec/contracts.md 2절 연결 제안과 docs/tasks/A.md WIP 완료 기준 추가. 기존 후반부 요구사항 유지.
- Tests: `.\gradlew.bat :app:testDebugUnitTest --tests com.example.containment.story.WipAccessRulesTest` 실행, 5 tests completed / BUILD SUCCESSFUL (exit 0). 초기 상태·정상 단계·전체 8개 사실 조합의 접근 조건 확인. `git diff --check` 통과.
- Device check: 실행하지 않음. 실제 센서 전달·상세 화면 확인 버튼·메시지 화면 연결은 후속 통합 시 검증 필요.
- Scope: 이벤트 처리 객체·StateFlow·대기열·로컬 저장·후반부 퍼즐·실제 알림·엔딩 미구현. B·C군 리뷰 전 제안 상태.
- Existing work: feature/TASK-A2-01-progress-state에서 시작, 기존 미추적 gradle/gradle-daemon-jvm.properties는 수정하지 않음.

### Errors and manual fixes
- README.md는 프로젝트 코드를 Android Studio Agent Mode(Gemini)로만 작성하고 다른 코딩 에이전트는 사용하지 않도록 규정한다. 이번 TASK-A2-01은 실제로 Codex(화면 표시 모델: 6.1 Sol, Reasoning level: Low)를 사용했으므로 해당 규칙과 실제 사용 도구가 달랐다. README 규칙 자체는 수정하지 않았다.
- 현재 코드의 minSdk 24와 AGENTS.md의 minSdk 30 차이를 발견하고 보고함. 빌드 설정은 변경하지 않음.
- 테스트 실패 없음. 사용자 수동 수정은 이 대화에서 보고되지 않음.

## TASK-A2-02 WIP progress events and message presentation queue

### Purpose of agent use
A2-01 모델을 재사용해 진행 이벤트의 순서·중복 방지, 관찰 가능한 상태와 메시지 표시 대기열을 구현하고 검증 계획·실행 결과를 기록하기 위해 사용했다.

### Key prompts
1. [Codex] A2-01 HEAD에서 A2-02 브랜치를 준비하고, 이벤트 진입점·StateFlow·대기열·의존성·테스트 계획만 설명.
2. [Codex] ProgressStore와 최소 상태·결과 타입 구현. 동시 중복 방지, 읽기 전용 StateFlow와 외부 수정 불가능한 컬렉션 제공.
3. [Codex] coroutines 직접 의존성·DESIGN 반영 허용. Gradle 원인을 확인하고 문제 지속 시 반복 실행 금지. 정상·중복·오순서·표시 완료·동시 입력·관찰 테스트와 기존 테스트 실행, 실제 결과만 기록.
4. [Built-in Agent / Gemini 3.6 Flash] TASK-A2-02 후속 검증: JBR 25.0.4 환경 확인 후 ProgressStoreTest 11개 및 WipAccessRulesTest 5개 실행, 실제 JVM 사용 및 테스트 결과 기록.

### What the agent changed and verified
- Agents & Models used:
  - Initial implementation: Codex (6.1 Sol / Low)
  - Follow-up verification: Built-in Agent / Gemini 3.6 Flash
- Files: story/ProgressStore.kt, ProgressSnapshot.kt, ProgressEventResult.kt, 테스트 ProgressStoreTest.kt 추가. 기존 ProgressState·ProgressEvent·StoryIds·WipAccessRules 재사용. app/build.gradle.kts·gradle/libs.versions.toml에 coroutines-core 1.10.2 직접 의존성만 추가, DESIGN.md 외부 라이브러리·contracts.md 연결 제안·A.md WIP 기준 갱신.
- Behavior: CAS로 조건 확인·상태·대기열을 원자적으로 확정. 거절 사건은 보관하지 않음. 최초 기록 확인에서만 표시 요청 등록, acknowledgeMessage는 대기열만 변경. 목록 방어적 복사와 수정 불가능한 래퍼 사용. UI 콜백·I/O·Store 잠금 없음.
- Tests & Verification (Built-in Agent / Gemini 3.6 Flash):
  - Environment setup: `C:\Program Files\Android\Android Studio1\jbr` (OpenJDK 25.0.4) 사용하도록 `$env:JAVA_HOME` 설정.
  - Test command: `$env:JAVA_HOME="C:\Program Files\Android\Android Studio1\jbr"; .\gradlew.bat testDebugUnitTest`
  - Verified JVM: `C:\Program Files\Android\Android Studio1\jbr\bin\java.exe` (OpenJDK 25.0.4)
  - Test results: Total 16 story unit tests (11 `ProgressStoreTest` + 5 `WipAccessRulesTest`) executed and 16 passed (0 failed, 0 unexecuted). (Total 17 unit tests including `ExampleUnitTest` passed).
- Other checks: `git status` 확인, 기존 미추적 `gradle/gradle-daemon-jvm.properties` 보존 및 커밋 대상 제외.
- Device check: 미실행. 후속 B·C 연결에서 같은 Store 인스턴스, 수명주기 기반 관찰, 단일 표시 담당·표시 완료 응답을 실기기에서 검증해야 함. 앱 종료 후 복구는 A3.
- Preserved: 기존 미추적 gradle/gradle-daemon-jvm.properties 보존. AGP·Kotlin·SDK 버전과 UI·센서·MainActivity·로컬 저장·후반부 퍼즐은 변경하지 않음. commit·push·pull·merge 미실행. B·C군 리뷰 전 제안 상태 유지.

### Errors and manual fixes
- 이전 JDK 25 자동 다운로드 실패 (HTTP 504 Gateway Time-out): 안드로이드 스튜디오에 설치된 JBR 25.0.4(`C:\Program Files\Android\Android Studio1\jbr`)를 `$env:JAVA_HOME`으로 직접 지정하여 자동 다운로드 오버헤드 및 네트워크 오류 해소.
- 코드/테스트 수정 사항: 기존 작성된 `ProgressStore.kt` 및 `ProgressStoreTest.kt` 코드가 정상 동작함을 확인하였으며, 코드/테스트 수정 없이 16개 테스트 전원 통과함.
- A2-01과 마찬가지로 초기 구현 시 Codex(6.1 Sol / Low) 사용은 README의 Gemini-only 규칙과 달랐으며, 후속 검증 작업은 Built-in Agent (Gemini 3.6 Flash)로 진행함. README는 수정하지 않음.

## TASK-A3-01 & TASK-A3-02 WIP local save policy and DataStore persistence

### Purpose of agent use
진행 상태 및 메시지 대기열의 로컬 저장·복원·새 게임 초기화·오류 처리(DataStore Preferences 기반)를 순차 Mutex 트랜잭션 경로로 안전하게 구현하고 단위 테스트로 검증하기 위해 사용했다.

### Key prompts
1. [Built-in Agent / Gemini 3.6 Flash] TASK-A3-01 로컬 저장 설계 진행: 저장 상태, 제외 항목, DataStore 선정 이유, 순서 보장, 복원 대기(Barrier), 손상 처리, 새 게임 초기화, 에러 전달 설계 및 feature/TASK-A3-01-local-save 브랜치 생성.
2. [Built-in Agent / Gemini 3.6 Flash] TASK-A3-01 & A3-02 구현 및 검증: DataStore Preferences 의존성 추가, `ProgressData`, `ProgressStorage`, `ProgressRepository`, `InitializationState`, `SaveStatus`, `ProgressResetResult` 및 단위 테스트 작성/실행, 문서 계약 및 에이전트 로그 기록.

### What the agent changed and verified
- Agent: Built-in Agent / Gemini 3.6 Flash. (기존 TASK-A2-01 및 TASK-A2-02 Codex 이력 보존).
- Files:
  - `gradle/libs.versions.toml`, `app/build.gradle.kts`: `androidx.datastore:datastore-preferences:1.1.2` 의존성 추가.
  - `DESIGN.md`: DataStore Preferences 외부 라이브러리 추가 사유 명시.
  - `docs/spec/contracts.md`: A3-01/A3-02 로컬 저장 연결 규약 (타입 키 저장, 복원 대기 Barrier, Legacy JSON 감지, SaveStatus, 새 게임, 메시지 1회 표시 경계 상황 제한) 작성.
  - `docs/tasks/A.md`: TASK-A3-01 / A3-02 WIP 완료 기준 추가.
  - `app/src/main/java/com/example/containment/story/`:
    - `InitializationState.kt`: `Loading`, `Ready`, `RecoveredFromCorruption`, `Error` 상태 노출.
    - `SaveStatus.kt`: `Idle`, `Saving`, `Saved`, `SaveFailed` 상태 노출.
    - `ProgressResetResult.kt`: `Success`, `DiskFailed`, `NotInitialized` 결과 노출.
    - `ProgressData.kt`: 스키마 버전(`SCHEMA_VERSION = 1`), 타입 키 래핑, 엄격한 진행 모순 검증(`InvalidProgressDataException`), 알 수 없는 메시지 ID 무시.
    - `ProgressStorage.kt`: DataStore Preferences 타입 키(`schema_version`, `tutorial_completed`, `p1_completed`, `first_record_viewed`, `pending_messages`) 및 구형 JSON 키(`progress_data`) 감지(`LegacyDataFormatException`). 단일 `dataStore.edit` 원자적 저장.
    - `ProgressRepository.kt`: Mutex 단일 순차 경로 기반 load/dispatch/acknowledge/resetNewGame/retryLastSave 구현.
    - `ProgressStore.kt`, `ProgressEventResult.kt`: initialSnapshot 및 resetTo 메서드 지원, `NOT_INITIALIZED` 원인 추가.
  - `app/src/test/java/com/example/containment/story/ProgressRepositoryTest.kt`: 로컬 저장소 단위 테스트 14개 신규 추가.
- Behavior:
  - `Mutex` 단일 순차 제어로 dispatch, acknowledge, resetNewGame, retry 간 경쟁 조건 차단.
  - 초기 복원 완료 전 요청 시 `NOT_INITIALIZED` 거절.
  - 모순 데이터, 구형 JSON 감지, I/O 에러 및 미지원 버전 시 덮어쓰기 방지 에러 처리 및 `resetNewGame()` 복구 경로 제공.
- Tests & Verification (Gemini 3.6 Flash):
  - Environment: JBR 25.0.4 (`$env:JAVA_HOME="C:\Program Files\Android\Android Studio1\jbr"`)
  - Test command: `.\gradlew.bat testDebugUnitTest --rerun-tasks`
  - Results (실제 XML 검증 보고서 합산): **총 31개 단위 테스트 전원 통과 (Failures: 0, Errors: 0, Skipped: 0)**
    - `ProgressRepositoryTest`: 14 tests, 0 failures, 0 errors, 0 skipped
    - `ProgressStoreTest`: 11 tests, 0 failures, 0 errors, 0 skipped
    - `WipAccessRulesTest`: 5 tests, 0 failures, 0 errors, 0 skipped
    - `ExampleUnitTest`: 1 test, 0 failures, 0 errors, 0 skipped
    - (이전 보고 시 14+11+5+1=31개의 합산 표기 오류(30개 표기)를 바로잡음)
- Scope & Preserved:
  - UI·센서·MainActivity 미수정.
  - AGP·Kotlin·SDK 버전 및 미추적 `gradle/gradle-daemon-jvm.properties` 보존.
  - commit, push, pull, merge 미실행.

### Errors and manual fixes
- 정규식 기반 JSON 파싱을 제거하고 DataStore Preferences의 타입이 있는 키(`schema_version`, Boolean 키 3종, 콤마 구분 `pending_messages` 키)로 전환하여 파싱 정규식 한계를 극복하고 단일 `dataStore.edit` 블록에서 원자적으로 저장함.
- 미배포 WIP 단계의 구형 JSON 키(`progress_data`)가 존재할 경우 조용히 초기화하지 않고 `LegacyDataFormatException`으로 감지하여 `InitializationState.Error` 처리 후 새 게임 초기화 복구 경로 제공.
- 실제 DataStore 파일 테스트에서 첫 번째 scope를 `cancel()` 후 `job.join()`으로 완전한 종료를 확인한 뒤 두 번째 DataStore/Repository 인스턴스를 생성하여 활성 인스턴스 중복을 방지함.
