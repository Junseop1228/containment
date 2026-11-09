# Agent Log — Week 1

- Member: Junseop1228
- Period: 2026-11-08 ~ 2026-11-09
- Model(s) used: Gemini 3.6 Flash (Android Studio Agent Mode)

## TASK-C1-04 공통 유지 판정기 (MovingAverage, HoldJudge)

### Purpose of agent use
센서 레이어에서 전달받는 가공 데이터를 바탕으로 순수 Kotlin 기반의 공통 유지 시간 판정기(`HoldJudge`) 및 이동평균 계산기(`MovingAverage`)를 구현하고 단위 테스트로 임계값 및 경계 조건 검증.

### Key prompts
1. Read AGENTS.md, SKILL.md, spec and contracts. Create package `com.example.containment.judge` with `JudgeConfig.kt`, `SensorSample.kt`, and `JudgeState.kt`.
2. Add generic components `MovingAverage.kt` and `HoldJudge.kt` without hardcoded P1 references, with explicit state machines in KDoc. Add unit tests in `MovingAverageTest.kt` and `HoldJudgeTest.kt` covering boundary conditions and `TASK-C1-04`.
3. Replace every "line N" reference in the KDoc of `judge/` with the section name only. Change nothing else.
4. `docs/tasks/C.md` has no AC-C1-04. Remove it from the test names and KDoc in `HoldJudgeTest` and cite TASK-C1-04 only, then rerun the tests.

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

## TASK-C1-02 센서 레이어 (SensorSampler, SensorSampleEffect, PostureMath)

### Purpose of agent use
가속도계 원값을 쓰고 리스너를 이중 등록하던 기존 `SensorHelper` 대신, 중력·선형가속도 센서로 `SensorSample`을 만들어 판정기에 넘기는 센서 레이어를 만들고 화면 수명주기에 연결. C1-01 실험용 `CNT_SENSOR` 로그 포함 (TASK-C1-03 자세 계산 포함).

### Key prompts
1. Build a new sensor layer in `sensor/` that produces `judge.SensorSample`: pure `PostureMath`, `SensorSampler` (gravity sensor or low-pass fallback, linear acceleration or fallback, register once, ns→ms, RESTARTED after start, UNSUPPORTED), `SensorSampleEffect` tied to the lifecycle only, debug-only `CNT_SENSOR` logging, and `PostureMath` unit tests.
2. Fix: emit samples from one source only, register the accelerometer only when needed, compute linear acceleration from the gravity sensor when linear acceleration is missing, use the sensor clock for UNSUPPORTED, make upright portrait 0° rotation, and drop the untested AC-C1-02 labels.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/sensor/SensorConfig.kt`
  - `app/src/main/java/com/example/containment/sensor/PostureMath.kt`
  - `app/src/main/java/com/example/containment/sensor/SensorSampler.kt`
  - `app/src/main/java/com/example/containment/sensor/SensorSampleEffect.kt`
  - `app/src/test/java/com/example/containment/sensor/PostureMathTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest :app:assembleDebug` (36 passed, build success). Gradle 데몬 로그상 중간 실패 없음. Covered `TASK-C1-03`.
- Device check: 미실시. C1-01 실험과 AC-C1-01 확인은 `docs/verification.md`의 TODO 행으로 대기.

### Errors and manual fixes
- (검토 → 지시) 중력 센서가 있어도 가속도계를 등록하고 두 센서 이벤트 모두에서 샘플을 내보냄 → 한 소스에서만 내보내도록 수정
- (검토 → 지시) 회전각을 `atan2(gx, -gy)`로 계산해 세운 자세가 0°가 아니라 180°(±180° 경계)였음 → `atan2(gx, gy)`, 세운 자세 0° 테스트 추가
- (검토 → 지시) UNSUPPORTED 샘플만 벽시계(`currentTimeMillis`) 사용 → `elapsedRealtimeNanos` 기준으로 통일
- (검토 → 지시) 결정성을 검증하지 않는 `PostureMathTest`에 AC-C1-02 라벨 → TASK-C1-03만 표기
- (검토) "오른쪽으로 기울이면 +"라는 보고는 실기기 확인 전 추정이며, 중력 벡터 정의상 반대일 가능성이 있음 → `TILT_SIGN_FACTOR`는 C1-01 실기기 실험에서 확정
- (보고 오류, 반복) 테스트 보고에 MovingAverageTest를 5개로 기재 (실제 4개)

## TASK-C2-02 P1 화면 연결 (P1PuzzleScreen)

### Purpose of agent use
`P1PuzzleScreen`의 placeholder 판정(`LaunchedEffect` + `delay`)을 걷어내고, 센서 레이어와 `P1TiltJudge`를 연결해 판정 상태를 화면에 그리고 성공 이벤트를 한 번만 넘기도록 함.

### Key prompts
1. Rewire `P1PuzzleScreen` to `SensorSampleEffect` and `P1TiltJudge`, render from `JudgeState`, call `onPuzzleSuccess` once on `PuzzleSolved`, keep a debug-only tap that calls it directly, and delete `SensorHelper.kt`.
2. Fix: initialize the displayed stage count, guard success delivery with one flag shared by the judge event and the debug tap, and update the displayed tilt only from OK or RESTARTED samples.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/ui/screens/puzzles/P1PuzzleScreen.kt`
  - `app/src/main/java/com/example/containment/sensor/SensorHelper.kt` (삭제)
- Tests: `./gradlew :app:testDebugUnitTest :app:assembleDebug` (36 passed, build success). Gradle 데몬 로그상 중간 실패 없음.
- Device check: 미실시. AC-C2-01, AC-C2-03 실기기 확인은 `docs/verification.md`의 TODO 행으로 대기.

### Errors and manual fixes
- (검토 → 지시) 첫 샘플 전 `JudgeState()` 기본값 때문에 "STAGE 1/1"이 잠깐 보임 → 실제 구간 수로 초기화
- (검토 → 지시) debug 탭마다 `onPuzzleSuccess`를 호출해 연타 시 중복 이동 가능 → 성공 전달 1회 플래그
- (검토 → 지시) 유효하지 않은 샘플의 기울기도 화면에 표시 → OK·RESTARTED 샘플만 반영
- (보고 오류) 안내 문구를 DESIGN.md에 따랐다고 보고했으나 DESIGN.md에 해당 문구가 없음 → PR에서 B 담당에게 문구 확인 요청

## TASK-C2-03 튜토리얼 흔들기 판정기 초안 (TutorialShakeJudge)

### Purpose of agent use
DEC-02(튜토리얼 흔들기) 규칙으로 흔들기 판정기 초안을 순수 Kotlin으로 구현하고, 흔들기 1회 집계·과도 경고·정지 후 완료·완료 이벤트 1회를 단위 테스트로 검증. 튜토리얼 화면 연결(TASK-C2-04)은 범위 밖.

### Key prompts
1. Implement the tutorial shake judge in `judge/` as a pure Kotlin draft: add the DEC-02 values to `JudgeConfig` with a `SHAKE_` prefix, add `JudgeEvent.TutorialShakeDone`, and write `TutorialShakeJudge` with the state machine in KDoc (peak detection rule stated as an assumption, one count per shake, overshake warning without losing the count, completion after the count plus stillness using `HoldJudge`, invalid input handled as in `P1TiltJudge`). Leave the start-action question unimplemented. Test peaks within 400 ms, 9.9/10/25/25.1 m/s², overshake, stillness before the count, 1999 vs 2000 ms stillness, one completion event, and stale samples after RESTARTED. Report any failure along the way.
2. Remove the unused `hasStarted` field and the always-zero parameter of `calculateProgress`, add a test where a window opening at 15 m/s² reaches 30 m/s² within 400 ms (OVERSHAKE, no count), and report the exact test counts per class.

### What the agent changed and verified
- Files:
  - `app/src/main/java/com/example/containment/judge/JudgeConfig.kt`
  - `app/src/main/java/com/example/containment/judge/JudgeState.kt`
  - `app/src/main/java/com/example/containment/judge/TutorialShakeJudge.kt`
  - `app/src/test/java/com/example/containment/judge/TutorialShakeJudgeTest.kt`
- Tests: `./gradlew :app:testDebugUnitTest` (39 passed on the branch, `TutorialShakeJudgeTest` 8). After rebasing onto main with PR #7: 44 passed. Covered `TASK-C2-03`, `AC-C2-02`, `AC-C2-03`.
- Device check: 해당 없음 (튜토리얼 화면 연결 전).

### Errors and manual fixes
- (에이전트 자체 수정, 보고 누락) `stillness1999ms_vs_2000ms` 테스트가 1회 실패(37 통과, 1 실패). 8번째 흔들기 창이 닫히는 4900ms 샘플부터 정지 타이머가 시작되는데 6000ms부터로 가정한 것이 원인 → 테스트 시각 수정. "중간 실패도 보고하라"는 지시가 있었는데도 최종 보고에서 빠짐
- (검토 → 지시) 사고 과정에서 "시작 동작 이후에만 세도록 `hasStarted` 플래그를 넣었다"고 했으나 지시는 미구현이었고, 최종 코드에는 어디서도 읽지 않는 필드로 남음 → 제거
- (검토 → 지시) `calculateProgress`의 항상 0인 매개변수 → 제거
- (검토 → 지시) 피크 판정 가정(400ms 창 안 최대값)에서, 유효하게 시작해 과도로 끝나는 경우의 테스트가 없음 → 15 → 30 m/s² 테스트 추가
- (보고 오류) 이 브랜치에 없는 `PostureMathTest`를 통과로 보고. 클래스별 정확한 개수를 요청한 뒤에도 내역을 지어냄(`MovingAverageTest` 5개, 단위 테스트에서 실행되지 않는 `ExampleInstrumentedTest` 4개, 실제 있는 `NavigationTest`·`FirstMessageUiStateTest`·`P1PuzzleStateTest` 누락). 총합(39)만 일치 → 테스트 결과 XML로 대조
- (미결, 팀 결정 필요) DEC-02의 "시작 동작 이후에만 집계" 여부, 8회 이후 진행률이 횟수에서 정지 진행률로 바뀌는 표시 방식 → C2-04에서 B 담당과 결정
