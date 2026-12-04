# 센서·판정 명세

11/05 미팅: 준섭 담당은 0절, DEC-01(P1 기울기), DEC-02(튜토리얼 흔들기), DEC-06이다. DEC-03은 담당 미정이며 기존 설계안을 보존한다. DEC-08은 11/21부터 C 담당이다. DEC-04는 PR #52의 판정기 명세를 따른다. DEC-05의 순수 판정기는 TASK-C3-04로 C군이 담당하며 실제 센서/카메라 및 UI 연결은 후속 작업이다.

10/17 퍼즐 설계 확정값을 우선한다. "초기값"은 실기기 실험(TASK-C1-01) 전 값이며, 바꾸면 설정 객체와 이 파일을 같은 변경에서 고친다.

## 0. 공통
- 센서: 기울기·회전·뒤집기는 중력 센서(미지원 시 가속도계 저역 통과), 흔들기·정지는 선형 가속도 센서. 자기장 센서 미사용
- 퍼즐 화면 활성 중에만 등록, 중단·이탈·백그라운드 시 해제
- 판정기는 입력 시퀀스와 시각만으로 결과가 정해진다 (AC-C1-02)
- 모든 임계값은 설정 객체 한 곳에 둔다

## DEC-01 P1 기울기
- 좌우 기울기 ±30° 범위, 최근 0.5초 이동평균으로 판정
- 목표 구간 1.5초 유지 × 3구간, 허용 오차 ±5° → ±4° → ±3°
- 구간 목표각 초기값: +15° / −20° / +8°
- 이탈 시 현재 구간 타이머만 초기화, 완료 구간 유지, 실패 상태 없음
- 무진전: 최근 15초 동안 목표 대비 최소 오차가 갱신되지 않으면 방향 힌트
- AC: AC-C2-01, AC-C2-03

## DEC-02 튜토리얼 흔들기 (기존 P2 규칙에서 전환)
- 튜토리얼용이라 횟수·정지 시간은 줄일 수 있다. 시작 버튼(Start Diagnostic)을 누른 이후의 샘플만 집계 (issue #13 결정). 센서 미지원 상태는 시작 전에도 표시
- 기존 값: 유효 흔들기 8회 후 2초 정지로 완료
- 강도 초기값: 선형 가속도 피크 10~25 m/s² 유효, 25 초과 과도, 10 미만 무시
- 과도 입력은 진행 미반영 + 경고, 누적 감소 없음
- 재집계 방지 초기값: 유효 1회 후 400ms 동안 추가 피크 무시
- 정지 초기값: 1.0 m/s² 미만 2초 유지. 8회 미달 상태의 정지는 무효
- AC: AC-C2-02, AC-C2-03

## DEC-03 P3 조도센서 기반 글자 발견·조합 (제안, 담당 미정)
- 센서: 주변 밝기(Lux)를 측정하는 조도센서 (`Sensor.TYPE_LIGHT`) 사용
- 작동 방식: 밝을 때(Bright)와 어두울 때(Dark) 서로 다른 글자나 단서가 드러나며, 이를 수집 및 조합하여 키워드 해독 (VERITAS → LUX → MEA, Veritas Lux Mea)
- 경계 깜빡임 방지: 밝기 경계 영역에서 발생하는 플리커링 방지를 위해 히스테리시스 마진 및 디바운싱(200~300ms) 적용 (제안)
- 센서 미지원: 조도센서 미지원 기기 시 미지원 안내 표시 및 디버그 탭 진행 폴백 지원
- 참고: 본 명세의 lux 임계값은 실기기 검증 전 제안 상태이며 추후 설정 객체에서 관리. 타 퍼즐 및 최종 선택의 회전 규칙은 변경되지 않음
- 상세 명세: `docs/spec/p3-light-puzzle.md`

## DEC-04 P4 voice restoration (owner C)
- The player speaks the answer phrase. Recognition is offline STT (Vosk, English small model).
- Judging uses normalization plus normalized Levenshtein similarity (1 − edit distance / longer length) against a configurable phrase, with thresholds Match 0.85 and Close 0.65.
- Normalized Levenshtein is used because Jaro-Winkler's prefix bonus allowed partial phrases (e.g., "remember") to incorrectly pass as a match.
- Every hypothesis in the n-best list is scored, and the best one is used.
- Missing microphone permission, silence, or no recognition result must not count as a wrong answer; the player can simply retry.
- Implementation (TASK-C3-03b/c, TASK-A-FINAL-30 integration): `speech/VoskSpeechRecognizer` loads `assets/model-en-us` once per process and listens with an 8 s timeout and up to 5 alternatives; `P4VoiceStateHolder` passes the judge's Match object to the UI; `P4CompletionStateHolder` binds recognition to the current account/run/entry and saves through `AccountLocalSaves.confirmP4Completion` (run schema v8). The raw `PuzzleSucceeded(P4_VOICE)` event cannot save completion. Entry: "Restore Voice Fragment" on record `CR-9093-C`.
- AC: AC-C3-02

## DEC-05 Final operation (owner C)
- Player selects a final operation (RESET / RELEASE / SEAL) and performs the corresponding gesture, holding it for 3 seconds (3000ms).
- Input validity: Only inputs received after calling `start(startTimeMs)` are valid. Inputs before start or out of timestamp order are ignored.
- Feedback ticks: Every 1 second (1000ms) held, a tick is reported for intermediate vibration feedback by UI. A long completion vibration triggers on 3-second completion.
- Timer reset: Leaving the target gesture before 3 seconds resets the timer and produces no ending.
- One-shot completion: Only the first completion event is accepted. Once completed, subsequent inputs remain completed and generate no duplicate events.
- Completion is checked before stale-input filtering, so pre-start or out-of-order samples arriving after completion never repeat the event. A new `start(startTimeMs)` begins a fresh operation; `reset()` returns to NOT_STARTED.
- RESET: Uses the sensor layer's `faceDown` flag (gz ≤ −5 m/s², about 59° from horizontal). Note: this threshold is looser than the earlier "about 35°" wording and will be checked on device.
- RELEASE: Screen upright and rotated 90° ±10° clockwise in the screen plane (`rotationDeg` in [80°, 100°], `!faceDown`). Note: clockwise sign is provisional and will be confirmed on device.
- SEAL: Both eyes closed (ML Kit face detected, `leftEyeOpenProb` ≤ 0.2 and `rightEyeOpenProb` ≤ 0.2).
- Input/output contract: `docs/spec/contracts.md` sections 3.1 and 4.1. The judge accepts samples; it does not register sensors or cameras. SEAL input (TASK-C3-05): `camera/FrontCameraEyeInput` binds the front camera with CameraX (`ImageAnalysis`, keep-only-latest, ~640x480) and `camera/MlKitEyeAnalyzer` runs ML Kit face detection (classification mode, bundled model); `EyeSampleMapper` uses the largest face. ML Kit is isolated in `MlKitEyeAnalyzer` so another detector can replace it. Frames are processed on-device and never stored. Camera permission is requested on the final choice screen **before** `SEAL` is saved, because the saved direction cannot change; SEAL is offered only on devices with a front camera. The 0.2 eye-open threshold is to be confirmed on device (debug builds show live L/R values).
- AC: AC-C3-03

## DEC-06 미지원·복귀
- 퍼즐 진입 시 센서 확인, 미지원이면 안내만 표시
- 앱 복귀 시 진행 중이던 유지 타이머 폐기, 현재 구간 처음부터 (AC-A3-02)
- 진동 미지원 시 화면 표시로 대체

## DEC-08 QR 기록 연결 (담당 C)
- 페이로드는 게임 전용 접두어 + 계정 uid
- 스캔 유효 조건: 형식이 일치하고 uid가 플레이어 본인의 것이 아닐 때만 유효
- 유효한 스캔 시 contracts.md 11절의 별도 공개 프로필 계약을 사용한다. `ExternalRecordLinked`는 유효한 타인 계정일 때만 발송한다. 조회와 결과 저장 연결은 후속 작업이다.
- 잘못된 형식, 본인 QR, 취소 시 상태 불변 및 이벤트 미발생
- 동일 계정 재스캔 시 중복 보상 없음 (수신측 멱등성 보장)
- 카메라 또는 Play 서비스 미지원 시 안내 문구만 표시
- 구현 (TASK-C6-01~04): `qr/QrPayload`(`CONTAINMENT:v1:<uid>`), `qr/QrCodeMatrix`·`QrBitmap`(ZXing), `qr/GmsQrScanner`(Google code scanner, QR 전용·카메라 권한 불필요), `qr/FirestorePublicProfileLookup`(`public_profiles/{uid}` 서버 조회), `RecordLinkStateHolder`. 조회 결과가 `Found`일 때만 `ExternalRecordLinked`를 전달한다.

## DEC-09 위치 과제 판정 (담당 C)
- 위치 측정 순서 (LocationFetcher): Play 서비스 확인 (PlayServicesUnavailable) → 위치 권한 확인 (Fine 미허용 시 PermissionDenied / Coarse 전용 시 ApproximateOnly) → 위치 설정 확인 (미충족 시 LocationDisabled) → FusedLocation 요청 (15초 타임아웃 / 실패 시 Timeout 또는 Unavailable) → 가짜 위치 검사 (MockLocationRejected) → 성공 (Success)
- 타임아웃 및 가짜 위치: 위치 요청 타임아웃은 15초(LOCATION_FETCH_TIMEOUT_MS = 15000L)이며, 위치 캐시 최대 갱신 시간은 10초(LOCATION_MAX_AGE_MS = 10000L). 모의 위치(Mock Location) 앱을 통한 위변조 입력은 차단(MockLocationRejected)
- 판정 순서: 입력 유효성 검사(NaN/무한대, 위도 [-90, 90] 이외, 경도 [-180, 180] 이외, 음수/NaN/무한대 정확도) → 정확도 초과 검사(오차 > 최대 허용 정확도 반경) → 반경 이내 검사(거리 <= 목표 반경) → 범위 밖
- 경계 조건: 정확도 == 최대 허용 정확도는 수용하며, 거리 == 목표 반경은 범위 내(Inside)로 판정 (이상/이하 경계 포함)
- 거리 계산: 지구 반지름 6,371,008.8m 기준 하버사인(Haversine) 공식 사용 (대척점 근처에서 반올림 오차로 NaN이 생기지 않도록 하버사인 항을 [0, 1] 범위로 제한)
- 성공 이벤트: 최초 1회 범위 내 판정 시 `OptionalTaskEvent.LocationClueCompleted` 이벤트 발송 (회차당 1회, reset 시 재발송 가능)
- 기본 설정값:
  - 목표 위치: 프론티어관 1층 현장 실측 좌표 (위도 37.631549, 경도 127.076039, 11/24 측정)
  - 목표 반경: 60.0m — 임시값, TASK-C4-03 실기기 정확도 확인 후 조정
  - 최대 허용 정확도 반경: 50.0m — 임시값, TASK-C4-03 실기기 정확도 확인 후 조정

## DEC-10 날씨 과제 판정 (담당 C)
- 목표 기온 계산 (DailyTargetCalculator): `Asia/Seoul` 시간대 기준 날짜(`date.toEpochDay()`)와 지역 ID(`regionId.hashCode()`)를 XOR 조합한 시드(seed)에 SplitMix64 해시 알고리즘을 적용한 후 `Math.floorMod`로 `[minC, maxC]` 범위 내 정수로 변환 (결정론적 고정 계산)
- 날짜 기준: 인젝션된 `java.time.Clock`의 Instant를 `Asia/Seoul` 시간대로 변환한 `LocalDate` 사용 (기기 기본 시간대 미사용)
- 반올림 규칙: 현재 기온(Double) 평가 시 `kotlin.math.roundToInt` 사용 (Math.round 의미론: 12.5 → 13, -2.5 → -2, -2.51 → -3)
- 성공 이벤트: 기온 반올림 정수가 당일 목표 기온과 일치할 때 최초 1회 `OptionalTaskEvent.WeatherClueUnlocked` 이벤트 발송 (reset 시 재발송 가능). 기온 불일치 및 NaN/무한대 입력은 이벤트 미발생
- 기본 설정값 (조정 가능한 제안값):
  - 지역 ID: `"SEOUL"`
  - 시간대: `"Asia/Seoul"`
  - 목표 기온 범위: `-2°C` ~ `8°C` (11월~12월용 조정 가능한 제안값)
