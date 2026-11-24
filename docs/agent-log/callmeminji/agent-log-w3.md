# Agent Log — Week 3

- Member: 홍민지 (callmeminji)
- Period: 2026-11-21 ~ 2026-11-27
- Model(s) used: Android Studio에서 Codex 사용. 표시 모델명 및 reasoning 설정은 미확인(TODO(user)).

## P2 저장 확인 및 P3 저장 호환 검토 / TASK-A2-03, TASK-A3-01·02 관련 (2026-11-21)

### Purpose of agent use

중단된 P2 작업과 이후 작성된 v6 호환 변경을 보존하고, 11월 23일 미팅의 P2 → 녹음 확인 → 갤러리 안내 → 재실행에 필요한 A/B군 연결을 확인했다.

### Key prompts

1. Git과 현재 파일을 확인하고 기존 변경을 보존. 같은 origin이면 fetch 후 비교. 브랜치 이동, stage, commit, push, 병합 금지.
2. P2 완료와 rec_01 명시적 확인을 분리하고 해당 회차의 저장 확인, 읽기 실패·취소·재시도, P3 키 호환을 확인. UI·Navigation·센서·본문·에셋 수정 금지.
3. Android Studio의 Codex로 계속하고, 확인 가능한 모델과 reasoning 정보만 기록.

### What the agent changed and verified

- 시작 상태는 upstream 없는 `feature/p3-storage-compat`의 `842dbd2`. 같은 HEAD의 P2 커밋은 `origin/feature/p2-run-progress`에도 있었다. 기존 로컬 v6 구현·테스트·w2 이력 및 미추적 Gradle 파일 보존.
- 이번 Codex는 P2SaveConfirmationTest에 취소 후 읽기 실패/회복 검사를, P2StorageTest에 기존 v5 파일의 사실·큐 승격 및 재개방 검사를 추가했다. 운영 코드 변경 없이 contracts.md의 UI·저장 인계와 verification.md의 검증 결과를 갱신했다.
- 현재 v6 작업 트리에서 P2·P3 저장·Repository/Codec·이전 회차/새 게임·대화 해금 관련 10개 클래스와 `:app:assembleDebug` 성공(exit 0 / 2m 25s). 이전 Codex의 v5 결과는 w2와 기존 verification.md에 있다.
- fetch 후 `origin/main` 4b4b394(PR #26)와 팀원 P3 브랜치 c232f88을 비교했다. 원격에 P2·녹음기·갤러리 화면이 있고 로컬에는 B군 연결이 필요하다. v6 저장 파일 테스트를 통과했으며 팀 통합·실기기 시연은 미실행.

### Errors and manual fixes

빌드에서 기존 deprecation 경고가 출력됐다. 빌드 환경 설정 변경이나 사용자 수동 수정은 없었다. 변경과 이 기록은 제출 전 사용자 리뷰 대상이다.

## PR #29 — 저장 계약 복원과 비필수 과제 인계

- Model(s) used: Android Studio의 Codex. IDE 표시 모델명은 TODO(user).

### Purpose

PR #29에서 빠진 v6 저장 계약을 복원하고, 비필수 과제 판정과 계정 저장의 담당·연결 범위를 맞춘다.

### Key prompts

1. 기존 통합 작업을 보존하고 PR #29 최신 헤드의 별도 worktree에서 문서만 수정한다.
2. main의 7~10절을 복원하고 비필수 과제를 11절로 옮긴다. 요청 시점 회차·계정 귀속, 중복 방지, 공개 QR 계약을 명시한다.

### Changes and verification

- `contracts.md`의 저장 계약과 신규 11절, 팀 규칙·태스크·센서 명세의 담당 및 참조를 정리했다.
- 이벤트 식별자와 저장 수신부, 영구 원장, 공개 QR 조회는 후속 연결 요구사항이다. main 원문과 절 참조를 대조하고 `git diff --check`로 공백을 검사했다. Gradle 테스트·빌드 및 실기기 검증은 실행하지 않았다.

### Errors and manual fixes

- 원격 원문 조회 출력이 잘려 범위를 나눠 다시 읽었고, 범위 접합부의 줄바꿈을 보정했다. 사용자 수동 수정은 없었다.
