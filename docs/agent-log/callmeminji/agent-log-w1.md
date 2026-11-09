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
