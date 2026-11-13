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

### TASK-B2-05 연결 검토 (2026-11-10)

P1 final-device preflight (2026-11-10): `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` succeeded. Device execution remains TODO(user). Text restoration has a blocking index-contract mismatch: the screen passes original string indices [0,1,2,3,5,6], while TextRestorationView remaps them through the non-space index list. All 720 permutations produce `Save ·e` at progress=1; M is never revealed. The existing test uses ordinal indices and duplicates the computation, so it does not catch the screen integration error. Reveal order uses remember rather than saved state, and success navigates immediately, so complete-text visibility also needs verification after correction.

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AC-B2-01 / text restoration | 2026-11-10 | 로컬 작업 트리 | Windows / 실기기 미실행 | 실제 화면 인덱스의 720개 순열에 완료 진행도 대입 | Save Me 전체 복원 | Save ·e 재현; 기존 단위 테스트는 통과 | FAIL (정적 계산 재현) / 기기 TODO(user) | 원본 인덱스와 공백 제외 순번 계약 통일 후 실제 함수 테스트 |
| AC-B2-02 / final reveal | 2026-11-10 | 로컬 작업 트리 | 실기기 미실행 | 최종 구간 완료 후 글자 표시와 이동 관찰 | 판정 성공 1회, 완성 문구 확인 가능 | 성공 이벤트에서 즉시 이동하는 코드 확인 | TODO(user) | 문구 표시 시간 및 중복 이동 확인 |
| AC-B2-03 / P1 hint | 2026-11-10 | 로컬 작업 트리 | 실기기 미실행 | 목표 오차 개선 없이 유지 | C 힌트 조건 충족 후 방향 안내 | 실기기 미실행 | TODO(user) | 방향 힌트와 목표 구간 표시를 구분 |

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AC-B2-01 | 2026-11-10 | 로컬 작업 트리 | Windows / 실기기 미실행 | testDebugUnitTest 실행, 튜토리얼 누적 완료 후 움직임 재개 및 P1 pause/resume 코드 검토 | 복원 상태 유지, 비활성 애니메이션 중지 | 단위 테스트 성공; 복원 표시 어댑터 누락, P1 isResumed=true 고정 확인 | TODO(user) | 수정 후 기기에서 흔들기 완료→정지→재흔들기, P1 백그라운드→복귀 확인 |
| AC-B2-02 | 2026-11-10 | 로컬 작업 트리 | 실기기 미실행 | 성공 이벤트 경로 정적 검토; 기기에서 센서 성공 없이 애니메이션 반복 관찰 필요 | 애니메이션 종료만으로 진행하지 않음 | 시각 컴포넌트에 성공 발송 없음; 기기 미확인 | TODO(user) | 기존 단위 테스트는 Lottie 재생 및 화면 이동을 검증하지 않음 |
| AC-B2-03 | 2026-11-10 | 로컬 작업 트리 | 실기기 미실행 | P1 무진전 상태에서 C 방향 힌트 표시 확인 필요 | 상태에 따른 힌트 표시 | 방향 텍스트 연결만 정적 확인; 목표 범위 UI 미구현 | TODO(user) | 목표 범위 입력 계약은 별도 협의; 소리·진동은 이번 검토 범위 밖 |

| 날짜 | 기기·Android | 센서 | 자세·동작 | 측정 범위·노이즈 | 결정한 값 |
| --- | --- | --- | --- | --- | --- |
| TODO(user) | TODO(user) | 중력 | 탁자 위 평평하게 10초 정지 | 기울기 흔들림 폭: TODO(user) | 이동평균 500ms 유지 여부 |
| TODO(user) | TODO(user) | 중력 | 손에 들고 오른쪽 가장자리를 내림 | 기울기 부호와 값: TODO(user) | `TILT_SIGN_FACTOR` (현재 +1.0 잠정, 음수가 나오면 −1.0) |
| TODO(user) | TODO(user) | 중력 | 손에 들고 왼쪽 가장자리를 내림 | 기울기 값: TODO(user) | — |
| TODO(user) | TODO(user) | 중력 | 화면을 바닥으로 엎음 | gz 값: TODO(user) | `FACE_DOWN_THRESHOLD_MS2` (현재 −5.0 잠정) |
| TODO(user) | TODO(user) | 선형가속도 | 가볍게 흔들기 | `linAccel` 최대값: TODO(user) | 흔들기 임계값(DEC-02) 확인 |
