# 검증 기록

센서 동작은 실기기에서 확인한다. 한 줄 = 한 번의 확인.

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AC-B1-01 (빌드만) | 2026-11-09 | 0a75a40 + debug 폴백 로컬 변경 | Windows / 실기기 미확인 | testDebugUnitTest, assembleDebug, assembleRelease 실행 | 테스트 및 두 빌드 성공 | 세 Gradle 태스크 성공 | 빌드 PASS / 실행 TODO(user) | 다른 팀원 환경 설치·실행은 미확인 |
| AC-B1-02 | 2026-11-09 | 0a75a40 + debug 폴백 로컬 변경 | 실기기 미확인 | 새 게임 → 도입 → 튜토리얼 → 메시지 → 홈 → P1 진입 후 실제 기울기 입력 | WIP 경로 완주 | 실행하지 않음 | TODO(user) | 현재 센서 판정은 placeholder; C 이관 후 재검증 필요 |
| AC-B1-03 | 2026-11-09 | 0a75a40 + debug 폴백 로컬 변경 | 실기기 미확인 | 메시지 목록·상세·홈에서 연속 탭/뒤로가기; debug P1 탭 진행과 release 탭 무반응·안내 숨김 확인 | 잠금 우회·중복 화면 없음, debug만 탭 진행 | 첫 메시지 상태 단위 테스트 통과; UI 동작은 미실행 | TODO(user) | 기존 단위 테스트는 실제 내비게이션 및 debug/release 터치 동작을 검증하지 않음 |
| AC-C1-01 | TODO(user) | TODO(user) | TODO(user) | P1 진입·이탈 3회 반복, P1 중 홈 버튼으로 백그라운드 전환 후 복귀 | 화면을 벗어나거나 백그라운드일 때 `CNT_SENSOR` 로그 정지, 복귀 시 한 번만 재개, 정지 중 진행·성공 없음 | TODO(user) | TODO(user) | 단위 테스트는 리스너 등록 횟수를 검증하지 않음 |
| AC-C1-03 | TODO(user) | TODO(user) | TODO(user) | P1 유지 중 백그라운드 전환 후 복귀 | 성공 없음, 현재 구간 유지 시간이 처음부터 다시 시작 (DEC-06) | TODO(user) | TODO(user) | 미지원 기기 경로는 실기기로 확인 불가, 단위 테스트로 대체 |
| AC-C2-01 | TODO(user) | TODO(user) | TODO(user) | P1에서 1.5초 전에 이탈, 1.5초 유지, 2구간에서 이탈 | 미달이면 같은 구간, 충족하면 다음 구간, 이탈해도 완료 구간 유지 | TODO(user) | TODO(user) | P1TiltJudgeTest 단위 테스트는 통과 |
| AC-C2-03 | TODO(user) | TODO(user) | TODO(user) | 화면 탭 없이 P1 3구간 완료 | 다음 화면으로 한 번만 이동 | TODO(user) | TODO(user) | debug 빌드는 탭하면 바로 통과하므로 확인 중 탭 금지 |

## 센서 실험 기록 (TASK-C1-01)

| 날짜 | 기기·Android | 센서 | 자세·동작 | 측정 범위·노이즈 | 결정한 값 |
| --- | --- | --- | --- | --- | --- |
| TODO(user) | TODO(user) | 중력 | 탁자 위 평평하게 10초 정지 | 기울기 흔들림 폭: TODO(user) | 이동평균 500ms 유지 여부 |
| TODO(user) | TODO(user) | 중력 | 손에 들고 오른쪽 가장자리를 내림 | 기울기 부호와 값: TODO(user) | `TILT_SIGN_FACTOR` (현재 +1.0 잠정, 음수가 나오면 −1.0) |
| TODO(user) | TODO(user) | 중력 | 손에 들고 왼쪽 가장자리를 내림 | 기울기 값: TODO(user) | — |
| TODO(user) | TODO(user) | 중력 | 화면을 바닥으로 엎음 | gz 값: TODO(user) | `FACE_DOWN_THRESHOLD_MS2` (현재 −5.0 잠정) |
| TODO(user) | TODO(user) | 선형가속도 | 가볍게 흔들기 | `linAccel` 최대값: TODO(user) | 흔들기 임계값(DEC-02) 확인 |
