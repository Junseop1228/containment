# Agent Log — Week 1

- Member: Junseop1228
- Period: 2026-11-08
- Model(s) used: Gemini 3.6 Flash (Android Studio Agent Mode)

## TASK-C1-04 공통 유지 판정기 (MovingAverage, HoldJudge)

### Purpose of agent use
센서 레이어에서 전달받는 가공 데이터를 바탕으로 순수 Kotlin 기반의 공통 유지 시간 판정기(`HoldJudge`) 및 이동평균 계산기(`MovingAverage`)를 구현하고 단위 테스트로 임계값 및 경계 조건 검증.

### Key prompts
1. Read AGENTS.md, SKILL.md, spec and contracts. Create package `com.example.containment.judge` with `JudgeConfig.kt`, `SensorSample.kt`, and `JudgeState.kt`.
2. Add generic components `MovingAverage.kt` and `HoldJudge.kt` without hardcoded P1 references, with explicit state machines in KDoc. Add unit tests in `MovingAverageTest.kt` and `HoldJudgeTest.kt` covering boundary conditions and `TASK-C1-04`.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/judge/JudgeConfig.kt`
  - `app/src/main/java/com/example/containment/judge/SensorSample.kt`
  - `app/src/main/java/com/example/containment/judge/JudgeState.kt`
  - `app/src/main/java/com/example/containment/judge/MovingAverage.kt`
  - `app/src/main/java/com/example/containment/judge/HoldJudge.kt`
  - `app/src/test/java/com/example/containment/judge/MovingAverageTest.kt`
  - `app/src/test/java/com/example/containment/judge/HoldJudgeTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest` (9 passed). Covered `TASK-C1-04`, `TASK-C1-03`, `TASK-C1-05`, `AC-C1-02`.
- Device check: 실기기 검증 예정 (`docs/verification.md`).

### Errors and manual fixes
- (검토 → 지시) KDoc의 스펙 줄번호 참조가 실제보다 3줄씩 어긋나 있음 → 줄번호 대신 절 이름(`c-sensor-judge.md DEC-01`, `contracts.md section 3 & 4`)으로 교체
- (검토 → 지시) `docs/tasks/C.md`에 없는 `AC-C1-04`를 테스트 이름·KDoc에 붙임 → `TASK-C1-04`로 정정

## TASK-C2-01 P1 기울기 판정기 (P1TiltJudge)

### Purpose of agent use
3구간 기울기 퍼즐(P1) 판정 로직(`P1TiltJudge`)을 `c-sensor-judge.md DEC-01, DEC-06` 명세에 맞춰 구현하고 구간 전이, 재시작, 무진전 힌트, 단일 성공 이벤트 발행에 대한 단위 테스트 작성.

### Key prompts
1. Implement `P1TiltJudge.kt` in `judge/` using `MovingAverage` and `HoldJudge`. Remove `P1_TOTAL_STAGES` from `JudgeConfig`. Write unit tests in `P1TiltJudgeTest.kt` covering `AC-C2-01`, `AC-C2-03`, `AC-C1-03`, `AC-C1-02`.
2. Refine `P1TiltJudge` and tests: return last emitted state unchanged for ignored/stale samples, reset hold timer on `UNSUPPORTED`, preserve timestamp floor on `RESTARTED`, update test task label from `TASK-C2-03` to `TASK-C2-05`, and add realistic 20ms alternating edge tests in Stage 1.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/judge/JudgeConfig.kt`
  - `app/src/main/java/com/example/containment/judge/P1TiltJudge.kt`
  - `app/src/test/java/com/example/containment/judge/P1TiltJudgeTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest` (21 passed). Covered `TASK-C2-01`, `TASK-C2-05`, `TASK-C1-03`, `TASK-C1-05`, `AC-C2-01`, `AC-C2-03`, `AC-C1-03`, `AC-C1-02`.
- Device check: 실기기 검증 예정 (`docs/verification.md`).

### Errors and manual fixes
- (에이전트 자체 수정, Gradle 데몬 로그로 확인) `JudgeConfig`의 `init` 블록을 리스트 선언보다 앞에 둬서 컴파일 실패("Variable 'P1_STAGE_TARGET_ANGLES_DEG' must be initialized") → `init`을 선언 뒤로 이동
- (에이전트 자체 수정, Gradle 데몬 로그로 확인) 3구간 전체 진행 테스트와 성공 후 재입력 테스트 2건 실패 → 직전 구간 샘플이 500ms 이동평균 창에 남아 다음 구간 진입이 늦어진 것이 원인, 구간 사이 샘플 간격을 600ms로 벌림
- (에이전트 자체 수정, 보고 누락) 수정 지시 반영 중 `restartedSample_neverLowersTimestampFloor`, `realisticEdgeTest_alternating20And23` 2건이 실패했다가 에이전트가 고쳐 통과. 최종 보고에는 중간 실패가 언급되지 않아 Gradle 데몬 로그로 확인
- (검토 → 지시) AC-C2-03 테스트에 흔들기 task인 `TASK-C2-03`을 붙임 → `TASK-C2-05`로 정정
- (검토 → 지시) 경계 노이즈 테스트가 중앙값에 스파이크 하나를 넣는 형태라 경계를 검증하지 않음 → 20ms 교대 입력(18/21°, 20/23°) 테스트로 교체
- (검토 → 지시) 무시한 샘플에 새 OUT_OF_TARGET 상태를 만들어 반환 → `lastEmittedState` 반환
- (검토 → 지시) UNSUPPORTED가 유지 타이머를 초기화하지 않음 → 초기화 추가
- (검토 → 지시) RESTARTED 시각이 기준 시각을 뒤로 밀 수 있음 → `maxOf` 적용
- (보고 오류) 테스트 보고에 MovingAverageTest를 5개로 두 번 기재(실제 4개, 총 21개)
- (검토, 후속 보완 필요) `restartedSample_neverLowersTimestampFloor`는 기준 시각이 올라가는 경우(2000 → 5000ms)만 검증함. 이름과 달리, 기준보다 이른 시각의 RESTARTED가 기준을 낮추지 못하는지는 검증하지 않음
