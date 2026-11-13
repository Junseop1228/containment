# TASK-B2-05 · Tutorial / P1 Lottie asset handoff

제작일: 2026-11-10. **자산 제작만 완료. 앱 연결 및 Android 검증은 수행하지 않았다.**

### 2026-11-10 tutorial noise revision

### 2026-11-10 P1 ripple revision

`p1_ripple_loop.json` now contains three soft violet bands centered at (240,150), offset by 40 frames each. Broad nested translucent strokes create overlapping light without blur effects, images, or expressions. Violet separates the glow from the cyan waveform. The 480×300 canvas, 30 fps, 0–120 frame loop (4 seconds), and `loop` marker are unchanged. Source and Android copies match. This section supersedes earlier two-ring/CyanAccent descriptions for the ripple asset only.

**Required Compose integration:** render ripple behind the waveform, using the existing common time phase. Add an independent `rippleIntensity` input: suggested alpha 0.30 for searching/out-of-target, animate toward 1.00 during HOLDING over approximately 300 ms, and retain 1.00 for SUCCESS. These are visual values, not judge thresholds. Do not derive intensity from overall restoration `q`: completed stages can remain restored while the current posture is out of target. Stop animation while not RESUMED; hide the glow for unsupported/aborted states. The JSON cannot read judge state, so state-dependent brightness is not implemented by replacing the asset alone.

Rebuild: `python assets/lottie/task-b2-05/generate_ripple.py`. Verify: `node assets/lottie/task-b2-05/verify_ripple.cjs <node_modules-directory>` containing playwright and lottie-web. `ripple-previews/` contains actual SVG renderer captures at frames 0, 20, 40, 119.9 and a verification report. The side-by-side preview simulates external alpha 0.30/1.00 using the same waveform for comparison. Android state binding and real-device rendering/performance remain unverified.

### Tutorial noise details

`tutorial_noise_loop.json` now uses 3,268 square vector pixels (2.5 units each), replacing the sparse triangular shards. The 250×170 canvas, 30 fps, frames 0–90, `loop` marker, and external `1 - restoreProgress` opacity contract remain unchanged. Colors change with hold keyframes every two frames (15 updates/second); the center has 90% opacity, fading in bands toward the circular edge. No bitmap or external dependency is embedded. Both the source JSON and Android asset copy were updated.

- Rebuild this asset only: `python assets/lottie/task-b2-05/generate_noise.py` from the repository root. The deterministic script also updates the Android asset copy.
- Verify: `node assets/lottie/task-b2-05/verify_noise.cjs <node_modules-directory>` where that directory contains `playwright` and `lottie-web`.
- New evidence: `noise-previews/noise-frame-0.png`, `noise-frame-2.png`, and `verification.json`. Actual lottie-web SVG rendering in headless Edge was checked at restoration 0% and 50%; consecutive noise states differ. Android parsing/performance remains unverified for this revision.
- Earlier references below to `generate.py`, `verify.cjs`, `preview.html`, and `previews/` describe historical tooling removed during integration; they are currently unavailable. This revision restores tooling for the noise asset only. Its pixel field layer names supersede the old vector-shard names for this asset.
이 폴더 밖 앱 코드·군 간 계약·Gradle 의존성은 변경하지 않았다. JSON은 Canvas 자동 변환 결과가 아니라 아래 시각 구조를 분석해 새로 작성한 벡터 애니메이션이다.

## 빠른 시작 및 파일 배치

- 실제 납품 자산: 이 폴더 루트의 **9개 `.json`**. Android 연결 시 `app/src/main/assets/lottie/`에 이름 그대로 복사하는 것을 권장한다. `res/raw/`도 가능하나 한 방식만 선택한다.
- `generate.py`: Python 표준 라이브러리만 사용하는 결정적 생성기. 색상 상수와 시각 키프레임을 수정한 뒤 다시 실행한다. 판정 임계값은 포함하지 않는다.
- `preview.html`: 자산 전체를 조합하는 오프라인 웹 플레이어. 복원·안정화·경고·파형 안정도·시간을 독립 조작한다. 모든 배경과 텍스트는 HTML이며 JSON에는 없다.
- `verify.cjs`: Playwright로 실제 lottie-web SVG/Canvas 렌더링, 반 프레임 단위 탐색, 캡처 및 픽셀 검증. 앱에 복사하지 않는다.
- `assemble_previews.py`: Pillow로 실제 렌더러 캡처를 상태 시트/GIF로 묶는다. 앱에 복사하지 않는다.
- `previews/contact_sheet.png`: 초기/중간/완료, 경고, 파형 전환 및 반복 경계.
- `previews/p1_fixed_progress_loop.gif`: 복원도 0.35 고정, 파형과 파문은 계속 움직임.
- `previews/p1_restoration_transition.gif`: 4초 동안 복원도 0→1과 시간 위상을 함께 변화시킨 **시각 시연**. 이 4초는 게임 타이머가 아니다. GIF 반복 시 복원도가 0으로 되돌아가는 것은 시연 재시작이다.
- `previews/svg_*.png`, `canvas_*.png`, `motion_*.png`, `transition_*.png`: 렌더러 원본 캡처. PNG/GIF 배경은 미리보기용 `#08080A`; 실제 JSON 배경은 투명하다.
- `previews/verification.json`: 렌더러·브라우저 버전, 실제 파일 크기, 프레임별 검사 결과.
- `previews/vendor/`: 오프라인 검증용 lottie-web 5.13.0과 MIT 라이선스. **Android 의존성 아님.**
- `ANDROID_STUDIO_PROMPT.md`: 후속 앱 연결 작업에 사용할 프롬프트.

저장소 루트에서 `python -m http.server 8765 --bind 127.0.0.1 --directory assets/lottie/task-b2-05`를 실행한 뒤 `http://127.0.0.1:8765/preview.html`을 연다. `?renderer=canvas`로 Canvas 렌더러를 선택한다. 기본은 SVG. CDN이나 외부 이미지·폰트 요청이 없다. 파일 더블클릭은 fetch 보안 정책 때문에 지원하지 않는다.

## 읽은 소스와 시각 해석

`AGENTS.md`, `docs/tasks/B.md`의 TASK-B2-05 / AC-B2-01~03, `docs/spec/contracts.md` 1·3·4절, `docs/spec/c-sensor-judge.md` DEC-01·02·06, `DESIGN.md`, `ui/theme/Color.kt`, `TutorialScreen.kt`, `FragmentedCoreView.kt`, `P1PuzzleScreen.kt`, `SignalRingsView.kt`, `judge/JudgeState.kt`, `JudgeConfig.kt`, `TutorialShakeJudge.kt`, `P1TiltJudge.kt`, `HoldJudge.kt`를 읽었다. judge는 읽기 전용이었다.

- 기존 코어의 네 다각형·연결 이음선·중앙 신호점·가이드 원·완료 광선을 유지했다. 초기 조각은 바깥으로 벌어지고 흐릿하며 복원 입력으로 원위치에 모인다. 비트맵 노이즈 대신 26개 결정적 벡터 파편의 불투명도가 변화한다.
- 기존 P1의 중첩 링·기울기를 따라 움직이는 코어는 **단일 수평 파형**과 은은하게 확산하는 파문으로 대체한다. 파형은 공통 저주파 위상에 고주파 교란이 감소하는 형태다. 숫자·단계 배지·목표 파형은 없다. 파문 원은 시간 장식이며 단계 표시가 아니다.
- 색상은 실제 `Color.kt`의 CyanAccent `#00E5FF`, AlertRed `#FF453A`, TextMuted `#8A8A93`, BorderDark `#2A2A31`를 사용한다. 투명 배경에 맞춰 앱의 DarkBackground `#08080A` 위 표시를 권장한다.
- 파일명, marker, layer 이름은 아래 연결 계약으로 취급한다. 색상 변경은 `generate.py`의 상수 또는 해당 `Signal / Stroke`, `Signal / Halo`, `Signal / Fill` 색 속성으로 처리한다. 후자의 속성명은 실제 JSON과 함께 확인한다.

## 자산 명세

모두 **30fps**, `ip=0`, 정사각 픽셀, 투명 배경이다. 크기는 dp가 아니라 composition 단위이며 종횡비를 유지해 가운데 맞춤한다. 튜토리얼 250:170, P1 480:300. 같은 화면의 모든 레이어를 동일 크기·좌표계로 겹친다.

| JSON 파일 | 크기 | `op` (exclusive) / 유효 표시 프레임 | 명목 길이 | 역할 / 재생 |
| --- | --- | --- | --- | --- |
| `tutorial_restore.json` | 250×170 | 61 / 0~60 | 2.033초 | 외부 복원도 r로 `frame=60*r`; 자동 재생 금지 |
| `tutorial_stabilize.json` | 250×170 | 61 / 0~60 | 2.033초 | 외부 안정화도 h로 `frame=60*h`; 자동 재생 금지 |
| `tutorial_noise_loop.json` | 250×170 | 90 / [0,90) | 3초 | 복원 중 반복, 앱 알파 `1-r` |
| `tutorial_warning_loop.json` | 250×170 | 60 / [0,60) | 2초 | OVERSHAKE 동안 반복, 완만한 적색 경고 |
| `tutorial_success.json` | 250×170 | 31 / 0~30 | 1.033초 | 성공 확정 후 0→30 한 번, 30에서 정지 |
| `p1_wave_unstable.json` | 480×300 | 120 / [0,120) | 4초 | 불안정 신호 반복 |
| `p1_wave_settling.json` | 480×300 | 120 / [0,120) | 4초 | 중간 신호 반복 |
| `p1_wave_stable.json` | 480×300 | 120 / [0,120) | 4초 | 안정 신호 반복, 여전히 움직임 |
| `p1_ripple_loop.json` | 480×300 | 120 / [0,120) | 4초 | 위상차 2초의 두 원형 파문 반복 |

복원·안정화의 60프레임은 **입력값을 표시하는 눈금**이다. 2초 후 복원되거나 성공한다는 뜻이 아니다. 마지막 키프레임을 표시할 수 있도록 scrub 자산의 op는 마지막 프레임+1이다. 루프의 120/90/60 위치 키프레임은 경계 보간용이며 exclusive op 자체를 정상 표시 프레임으로 사용하지 않는다.

Android API가 normalized progress를 요구하면 `p=(desiredFrame-composition.startFrame)/(composition.endFrame-composition.startFrame)`로 변환하고 실제 로드된 범위로 clamp한다. `r`을 그대로 normalized progress에 넣어 엔드 프레임을 추측하지 않는다. 각 루프는 자체 프레임 범위로 시간 위상을 변환한다.

### Marker와 주요 layer

| 자산 | marker (`tm`, `dr`) | 주요 layer 이름 |
| --- | --- | --- |
| restore | `fragmented` (0,0), `half_restored` (30,0), `assembled` (60,0) | `Core / Fragment 1..4 / CyanAccent`, `Core / Seam 1..3 / CyanAccent`, `Core / Signal seed / CyanAccent`, `Guide / Boundary / BorderDark` |
| stabilize | `hold_empty` (0,0), `hold_half` (30,0), `hold_full` (60,0) | `Hold / Stabilization arc / CyanAccent`, `Hold / Track / BorderDark`; shape `Hold / Coverage` |
| noise | `loop` (0,90) | `Noise / Vector shard 01..26 / TextMuted` |
| warning | `loop` (0,60) | `Warning / Overshake / AlertRed` |
| success | `confirm` (0,30), `confirmed_static` (30,0) | `Success / Lock ray 1..4 / CyanAccent`, `Success / Signal center / CyanAccent` |
| P1 waves | `loop` (0,120) | `Wave / Single signal / CyanAccent`; shapes `Wave / Baked path`, `Signal / Halo`, `Signal / Stroke` |
| ripple | `loop` (0,120) | `Ripple / Expanding highlight 1..2 / CyanAccent` |

`1..4` 등은 문서의 축약 표기이며 실제 이름은 각각 `1`, `2`, `3`, `4`이다. duration 0 marker는 탐색 지점이다. marker 도달 콜백은 성공 이벤트가 아니다.

## 튜토리얼 상태 매핑

아래의 r/h는 **화면 표시용 값**으로 0~1 clamp한다. `JudgeState.progress`는 흔들기 누적 단계와 정지 유지 단계에서 의미가 달라진다. 단일 animation progress로 묶지 않는다.

| 판정 상태 | r / h | 자산 조합 |
| --- | --- | --- |
| IDLE | 0 / 0 | restore 0 + noise 반복 |
| IN_PROGRESS, 흔들기 누적 중 | 누적 복원 / 0 | restore 탐색 + noise 알파 `1-r` |
| HOLDING | 1 / `state.progress` | restore 60 + stabilize 탐색; noise 없음 |
| 정지 유지 중 움직임 재개 → IN_PROGRESS | **1 유지** / 0 | restore 60, stabilize 숨김; 복원된 코어를 파편 상태로 되돌리지 않음 |
| SUCCESS | 1 / 1 | restore 60 + stabilize 60 + success 한 번 후 30 정지 |
| OUT_OF_TARGET (현재 TutorialJudge의 일반 경로에는 없음) | 마지막 확인된 복원 / 0 | hold 숨김; 성공 연출 금지 |
| ABORTED (앱 중단 표현) | 숨김 | 모든 재생 중지; 새 게임/실제 judge.reset 때만 표시 누적 초기화 |
| UNSUPPORTED | 숨김 | 모든 재생 중지, Compose 미지원 안내; 자동 통과 금지 |
| warning=OVERSHAKE (위 상태와 직교) | r 감소 없음 | warning을 최상단에 표시. NONE/성공/이탈 시 제거 |

쌓는 순서(뒤→앞): restore → noise → stabilize → success → warning. 복원 문구·안내·진행 바는 이 위나 밖의 Compose이다.

### 현재 소스의 progress 함정과 미연결 요구사항

현재 `TutorialShakeJudge`의 KDoc은 정지 실패 후 `progress=1`이라고 설명하지만 **실제 구현은 `holdProgress.progress=0`을 IN_PROGRESS로 반환**한다. `TutorialScreen.effectiveRestore`를 그대로 쓰면 완성된 코어가 다시 초기 상태로 보인다.

후속 연결 담당자는 표시용 `restorationReady`를 유지해야 한다. HOLDING/SUCCESS를 받으면 true이고, 정지 실패·RESTARTED에는 지우지 않는다. 새 튜토리얼 세션/judge.reset에만 false로 되돌린다. **HOLDING 관찰만으로는 충분하지 않다:** 마지막 유효 흔들기 직후 움직임이 계속되면 HOLDING이 한 번도 나오지 않고 IN_PROGRESS(progress=0)가 먼저 나올 수 있다.

현재 config(`SHAKE_TARGET_COUNT=8`)와 구현에 한정한 표시 어댑터는 다음 경우를 구별할 수 있다:

- 누적 단계: `IN_PROGRESS`, `currentStage < totalStages`이면 `r=progress`.
- 마지막 흔들기 직전: `IN_PROGRESS`, `currentStage==totalStages`, `progress=(totalStages-1)/totalStages`이면 아직 누적 단계다. 현재 7/8=0.875.
- 누적 완료 후 움직이는 중: `IN_PROGRESS`, `currentStage==totalStages`, `progress==0`이면 현재 구현상 누적 완료다. `restorationReady=true`, r=1, h=0.
- 재시작 샘플은 완료 누적이면 `IN_PROGRESS`, `progress=1`을 반환하므로 r=1을 유지한다.

이 분기는 판정이 아니라 **기존 결과의 표시 해석**이며 실수 비교에는 허용 오차를 쓴다. totalStages>1과 현재 의미가 유지되는지 연결 시 테스트한다. 설정/상태 의미가 바뀌거나 상태 복원이 모호하면 임의로 추론하지 말고 C 담당에게 별도 `restoreProgress` / `stabilizeProgress` 또는 `shakeCompleted` 표시 입력을 요청한다. **이 자산 작업은 C 코드와 contracts.md를 변경하지 않았다.**

OVERSHAKE는 현재 판정기가 NONE으로 바꾸기 전까지 남을 수 있으므로 매 센서 샘플마다 경고를 처음부터 재생하지 않는다. false→true에서 시작하고 true 동안 동일 루프를 유지한다. 시각 효과가 경고 자체를 지우거나 흔들기 수를 감소시키면 안 된다.

## P1 상태와 독립 재생 설계

안정화 표시값 `q`는 기존 `P1PuzzleScreen.overallProgress`와 같은 의미다:

```text
q = SUCCESS ? 1 : clamp(((currentStage - 1) + progress) / totalStages, 0, 1)
```

totalStages는 양수인 판정 상태에서 읽으며 3을 애니메이션 코드에 하드코딩하지 않는다. 현재 실제 판정은 **3구간 그대로 유지**한다. q는 목표에 대한 각도 오차가 아니라 **이미 완료된 구간 + 현재 유지 진행**이다. 기울기 근접도를 q로 임의 해석하지 않는다.

| 판정 상태 | 파형 안정도 | 표시/재생 |
| --- | --- | --- |
| IDLE / IN_PROGRESS | 상태에서 계산한 q | 파형과 파문 반복, 성공 처리 없음 |
| HOLDING | 위 q 식 | 현재 구간 진행에 따라 교차 페이드, 시간 루프는 계속 |
| OUT_OF_TARGET / OFF_POSTURE | `(currentStage-1)/totalStages` | 완료 구간 유지, 현재 구간만 되돌림. 반복 위상은 리셋하지 않음 |
| 다음 구간으로 전진 | 새 `currentStage`, progress=0 | 이전 구간 끝과 q가 연속. 숫자/원형 배지를 표시하지 않음 |
| SUCCESS | 1 | stable 반복 또는 마지막 프레임 정지. 화면 전환은 기존 확정 이벤트에만 연결 |
| UNSUPPORTED / ABORTED | 숨김 | 파형·파문 중지, Compose 안내/기존 중단 처리 |
| LEFT / RIGHT / NONE | q와 독립 | 방향 힌트는 Compose; 목표 위치를 Lottie 안에 숨겨 넣지 않음 |

### 파형과 파문은 시간으로, 안정도는 알파로

3개 wave 자산의 period는 모두 4초이며 위상과 좌표가 같다. **하나의 RESUMED 활성 시간 clock**에서 `f=(activeElapsedMs % 4000)*30/1000`을 계산해 세 파형과 ripple에 같은 프레임을 준다. 각 자산별 자동 애니메이터를 다른 시점에 시작하지 않는다.

```text
q <= 0.5: unstableAlpha = 1 - 2q; settlingAlpha = 2q; stableAlpha = 0
q >  0.5: unstableAlpha = 0; settlingAlpha = 2 - 2q; stableAlpha = 2q - 1
rippleAlpha = 1   // 자체 내부 opacity가 이미 은은하게 설정됨
```

레이어 순서: ripple → unstable → settling → stable. 알파는 각 **전체 composition**에 적용한다. 동시에 보이는 파형은 인접 두 변형뿐이며 동일 신호의 전환 잔상이다. 별도의 목표/사용자 파형·두 줄 축·범례·비교 그래프를 추가하지 않는다. 중간 q에서 잔상이 겹치는 것은 교차 페이드 방식의 특성이며, 완전히 한 경로를 유지하는 연속 morph는 이 자산 방식의 지원 범위가 아니다. 혼합 시 밝기는 완전히 일정하지 않을 수 있다.

`LottieAnimation(progress={q})`처럼 판정 진행률을 시간축에 넣으면 움직임이 멈춘다. **그 방식으로 연결하지 않는다.** q가 0.35로 고정돼도 f는 증가해야 한다. 알파 0의 composition을 렌더링에서 생략해도 다시 보일 때 반드시 현재 공통 f로 먼저 맞춘다. composition은 캐시하고 매 센서 샘플마다 재파싱하지 않는다.

## Android 재생·중지·초기화 규칙

1. 화면이 RESUMED일 때만 루프와 one-shot 시간을 진행한다. 앱 pause/백그라운드/중단/화면 이탈 시 모두 중지한다. 보이지 않는 자산도 타이머를 계속 돌리지 않는다.
2. 복귀 시 실제 최신 judge 상태를 먼저 반영한다. 백그라운드 경과 시간을 루프나 유지 시간에 더하지 않는다. 시각 위상은 일시 정지 지점에서 이어도 되고 전체를 0으로 맞춰도 되지만 P1의 세 파형은 동일 위상을 유지한다.
3. 튜토리얼 복원값은 유지하고 안정화 h는 RESTARTED 결과에 따라 0. 판정기의 타이머를 애니메이션 타이머로 재현하지 않는다.
4. P1 **목표 범위 이탈/자세 이탈/동일 judge의 RESTARTED**에서는 완료 구간을 유지하고 현재 구간의 복원만 초기화한다. 예: stage=2, progress=.6 → q=.5333, 이탈 → q=.3333. q=0으로 전부 되돌리지 않는다.
5. **화면 중단 후 새로 진입**은 다른 경우다. contracts.md 1.2는 1구간부터 재시작을 규정하고 현재 화면도 `remember { P1TiltJudge() }`로 새 세션을 만든다. 이 경우 새 상태를 따르며 이전 완료 구간을 UI가 억지 복구하지 않는다. 화면 이탈까지 보존하라는 별도 요구가 생기면 A/B/C에 계약 확인을 요청한다.
6. 성공 시 success one-shot은 판정 SUCCESS의 시각 표현일 뿐이다. 애니메이션 `onEnd`, marker, progress=1에서 `TutorialShakeDone`, `PuzzleSolved`, story dispatch, navigation을 호출하지 않는다. 실제 이벤트/기존 저장·전환 로직만 성공의 근거다.
7. 현재 화면은 성공 이벤트 직후 저장/이동하므로 완료 애니메이션이 끝까지 보이지 않을 수 있다. 이 자산 때문에 저장/이동을 지연하거나 실패 처리를 바꾸지 않는다. 성공 연출의 체류 시간 변경은 별도 UI 결정이다.
8. 앱 재생성/복귀 시 성공 one-shot을 무조건 다시 시작하지 않는다. 성공이 이미 확인된 화면이면 static frame 30을 사용한다. 미지원/중단에서는 숨기고 중지한다.

## Compose에 남는 요소 / 미연결 입력

- 센서 입력, 수평계의 실제 기울기 점/바, 기울기 숫자, 필터링, 타이머, 판정, 진행 저장, 화면 이동은 Kotlin에 남는다. 파형 모양 자체는 실제 순간 기울기의 측정값이 아니다.
- 실제 기울기는 기존 정상/RESTARTED `SensorSample.tiltDeg` 표시 경로를 사용한다. 무효 샘플의 값을 새 정상값처럼 표시하지 않는다. 수평계 범위/축 부호는 기존 config와 센서 계약을 따른다.
- 복원 문구는 Compose Text로 표시한다. q 또는 현재 구간 유지 진행에 따른 문구 노출 정책은 UI에서 결정한다. 스토리 본문·글자·폰트가 JSON에 고정되어 있지 않다.
- 현재 힌트 계약은 `NONE/LEFT/RIGHT`뿐이다. **목표 구간을 언제 표시하는지, 중심각·허용폭을 어디서 공급하는지에 대한 명시적 표시 입력은 없다.** `targetVisible`, `targetCenterDeg`, `targetToleranceDeg`는 미연결 요구사항이며 구현된 필드가 아니다. 힌트 NONE을 목표 숨김/표시 허가로 임의 해석하거나 JSON에 +15/−20/+8을 하드코딩하지 않는다. 필요하면 담당자에게 계약 확정을 요청하고, 그동안 목표 구간 표시를 비활성화한다.
- 단계 숫자는 JSON에 없지만 기존 화면의 `STAGE ...` 문구에는 남아 있다. 후속 B군 연결 작업에서 숫자 표시를 생략할 수 있으며 내부 currentStage/totalStages는 그대로 유지한다.

## 지원 기능과 검증 결과

사용 기능: 2D shape layers, polygon/Bezier path와 path keyframe 보간, ellipse, solid fill/stroke, 위치·불투명도 keyframes, 개별 trim path, marker. 넓고 흐린 동일 경로 stroke로 halo를 표현하며 blur/filter 효과를 사용하지 않는다. 표현식·외부 이미지·폰트·text layer·3D·mask·matte·merge paths·블렌드 모드 효과는 사용하지 않는다. [Lottie 공식 기능표](https://github.com/airbnb/lottie/blob/master/supported-features.md)의 Android 지원 기본 shape 기능으로 제한했다. 기능표는 기기 렌더링 결과를 대신하지 않는다.

검증 환경: Windows, headless Microsoft Edge **157.0.4341.42**, Playwright **1.56.1**, **lottie-web 5.13.0 SVG 및 Canvas**. 2026-11-10 실행.

- 9개 JSON 실제 로드 성공. 각 렌더러에서 전체 범위를 0.5프레임 간격으로 탐색, 오류 0.
- 모든 자산의 중간 프레임에 실제 비투명 픽셀이 있고 모서리 알파는 0임을 Canvas 픽셀로 검사.
- 파형별 처음/끝 baked path 일치, 81개 vertex topology 일치. 처음/중간 픽셀은 달라 지속 움직임을 확인; 반복 끝→시작 차이는 중간 변화보다 작음.
- 초기/중간/복원 완료/정지 유지/성공/경고, q=0/.25/.5/.75/1 교차 페이드와 frame 119.9→0 경계를 두 렌더러에서 캡처하여 확인.
- 복원값 고정 재생 및 복원값 변화 재생을 실제 Canvas 프레임으로 GIF화. 벡터 노이즈·경고의 경계 값은 동일하고 파문은 알파가 0인 곳에서 크기가 초기화된다.
- **Android Lottie parser, RenderMode.AUTOMATIC/HARDWARE/SOFTWARE, Compose 합성, 실기기 프레임 시간·배터리·센서 연결·pause/resume·판정 성공 경로는 미검증.** 앱 빌드/기존 앱 테스트도 이 자산 전용 작업에서는 실행하지 않았다.
- AC-B2-01은 자산의 상태 표현/입력 분리만 확인했으며 실제 상태 주입과 중단 전달 검증은 후속 연결 작업이다. AC-B2-02는 자산에 이벤트/성공 콜백이 없음을 확인했으나 앱의 이벤트 경로는 후속 검증이다. AC-B2-03 힌트·소리·진동은 자산 범위 밖이다. TASK-B2-05 전체 앱 통합 완료로 간주하지 않는다.

재현 명령(자산 폴더 기준):

```text
python generate.py
node verify.cjs <playwright 패키지의 절대 경로> <Edge/Chrome 실행 파일의 절대 경로>
python assemble_previews.py
```

검증 도구만 별도 임시 디렉터리에 `npm install --prefix <temp-dir> playwright@1.56.1`로 설치할 수 있다. 미리보기의 렌더러는 이미 vendor에 있다. `assemble_previews.py`에는 Pillow가 필요하다. 도구 패키지를 Android Gradle에 추가하지 않는다.

## Android Studio Agent 연결 작업 목록

1. 저장소 현재 상태와 AGENTS.md, 해당 B2 카드, 이 README를 다시 읽고 기존 사용자 변경을 보존한다.
2. 9개 JSON만 Android assets에 복사하고 기존 Lottie 의존성/버전을 확인한다. 신규 라이브러리가 필요하면 저장소 규칙에 따라 version catalog와 DESIGN.md에 기록한다.
3. B군 UI 내부에서 상태→표시값 어댑터와 생명주기에 묶인 공통 시각 clock을 만든다. 튜토리얼 progress 의미 전환과 마지막 흔들기 직후 사례를 테스트한다.
4. 기존 코어 영역을 tutorial 자산 겹침으로, SignalRingsView 영역을 P1 파형/파문으로 연결한다. UI 밖 군의 코드와 판정 임계값은 수정하지 않는다.
5. Compose 수평계·문구·안내를 유지/연결하고 목표 구간 입력의 미연결 상태를 보고한다. 단계 숫자 표시를 제거해도 3구간 판정은 보존한다.
6. 앱 pause/복귀, 타깃 이탈과 화면 중단의 초기화 차이, 미지원, 빠른 상태 전환, 성공 1회 처리 및 저장/이동 경로를 검증한다.
7. Android 실제 renderer로 모든 자산을 로드해 clipping/trim/path 보간/알파/성능을 점검한다. 기기 확인 결과와 미검증 부분을 분리해서 보고한다.

작업 수락 후 `agent-log` skill로 기록한다. 이번 폴더의 결과는 **자산 하위 작업**이며 전체 앱 연결 완료로 기록하지 않는다.
