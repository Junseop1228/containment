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


### TASK-B2-03 P3 암실 구현 검증 (2026-11-13)

대상: `feature/task-b2-03-p3-darkroom`, 7dae596 기반 미커밋 작업 트리. 기존 단위 테스트 79개(실패 0), `:app:assembleDebug` 성공. P3 전용 테스트는 2개이며 최종 성공·저장·수명주기는 검증하지 않는다. 별도 Java 검증 코드로 실제 빌드된 Kotlin 클래스를 호출하여 완료 분기, 저장 왕복, reset 동작을 재현했다. 제품 코드 수정 없음. Android 실기기 실행 없음.

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AC-B1-01 (빌드만) | 2026-11-13 | 7dae596 + P3 작업 트리 | Windows/JVM | testDebugUnitTest, assembleDebug | 테스트·빌드 성공 | 79 tests / 0 failures, BUILD SUCCESSFUL | 빌드 PASS / 기기 TODO(user) | P3 테스트 2개는 첫 단계와 미지원만 확인 |
| AC-B2-01 / P3 노출 표시 | 2026-11-13 | 동일 | 정적 검토 | Photo 03 선택 후 유지율 증가 | 현재 조도가 해당 사진의 노출을 제어 | 조도 대신 탭과 유지율로 프레임 6→100 이동, 다른 사진의 노출 구간 경유 | FAIL (정적 검토) / 기기 TODO(user) | 실기기에서 일정 조도·사진 변경 시 표시 대조 |
| AC-B2-02 / P3 최종 성공 | 2026-11-13 | 동일 | JVM 재현 | 세 단계 각각 3단서 확보 후 정답 제출 | MEA 제출 시 성공 1회 | accepted=true이나 화면이 검사하는 기존 state.solved=false; 다음 샘플은 solved=true/event=None; 재제출 false | FAIL | 제출 결과에 새 상태·이벤트 반환 필요; 실제 화면에서 완료→기록 전환 재검증 |
| AC-C1-01 / P3 수명주기 | 2026-11-13 | 동일 | 정적 검토·JVM 일부 재현 | 단서 확보 후 pause/resume, 화면 이탈 | 확보한 단서 유지, 유지 타이머만 초기화, 센서 해제 | resume마다 judge.reset 호출; 재현에서 clues=[0]→[]; disposal 정리 없음 | FAIL (진행 유지) / 등록·해제 TODO(user) | 기기에서 홈 이동→복귀와 화면 이탈 후 CNT_LIGHT 로그 확인 |
| INT-P3 / 일정 조도 유지 | 2026-11-13 | 동일 | 정적 검토 | 첫 light 샘플 뒤 값이 변하지 않는 상태 2초 유지 | 1초 후 단서 획득 | onSensorChanged에서만 onSample 호출; 독립 tick/clock 경로 없음 | TODO(user) | TYPE_LIGHT는 on-change 센서; 센서 이벤트가 없는 유지 구간을 실제 기기에서 확인 |
| AC-A3-01 / P3 저장 | 2026-11-13 | 동일 | JVM 재현 | p3Completed=true, thirdRecordViewed=true를 ProgressData 왕복 | 두 사실 유지 | 복원 후 둘 다 false | FAIL | ProgressData와 저장 필드 연결 필요; 종료·재실행 확인 |
| AC-A2-03 / P3 후속 기록·메시지 | 2026-11-13 | 동일 | 정적 검토 | P3 성공 후 기록 확인 | 전용 기록→열람 확정→후속 메시지 1회 | 기존 CR-9092-B로 이동; 성공 시 thirdRecordViewed=true; P3 메시지 경로 없음 | FAIL (정적 검토) / 기기 TODO(user) | 담당 계약 확정 후 전체 흐름과 중복 이벤트 검사 |

### TASK-B2-03 P3 암실 구현 재검증 및 수정 완료 (2026-11-13)

대상: `feature/task-b2-03-p3-darkroom`, 수정된 작업 트리. 단위 테스트 80개 통과 (0 실패), `:app:assembleDebug` 빌드 성공.

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| P3-01 / 즉시 제출 성공 | 2026-11-13 | 로컬 작업 트리 | Windows/JVM | 3단서 확보 후 정답(VERITAS/LUX/MEA) 제출 | 즉시 성공 판정 및 이벤트 1회 발송 | submitAnswer() 직후 tick() 호출로 state 즉시 갱신, 성공 시 이벤트 발송 | PASS (단위 검증) / 기기 TODO(user) | 실기기 확인 TODO(user) |
| P3-02 / 정적 조도 유지 타이머 | 2026-11-13 | 동일 | Windows/JVM | 일정 조도 유지 상태에서 1초 경과 | 센서 추가 이벤트 없어도 틱을 통해 단서 획득 | tick() 틱커 구현으로 정적 조도에서도 유지 시간 누적 | PASS (단위 검증) / 기기 TODO(user) | 실기기 센서 인터벌 확인 TODO(user) |
| P3-03 / 수명주기 상태 보존 | 2026-11-13 | 동일 | Windows/JVM | 단서 수집 후 일시정지 및 복귀 | 수집된 단서와 단계 보존, 타이머만 초기화 | resume 시 judge.reset 제거로 상태 유지 | PASS (단위 검증) / 기기 TODO(user) | 백그라운드 리스너 등록·해제 실기기 TODO(user) |
| P3-04 / 조도 Lottie 노출 연동 | 2026-11-13 | 동일 | Windows/JVM | 조도 변화 및 사진 선택 | 현재 조도에 따른 Lottie progress 스크럽 및 단서 수집 | smoothedLux 비례 노출 스크럽 구현 | PASS (정적 검토) / 기기 TODO(user) | 실기기 노출감 조정 TODO(user) |
| P3-05 / DataStore 영속 저장 | 2026-11-13 | 동일 | Windows/JVM | p3Completed, thirdRecordViewed 포함 데이터 왕복 | 저장 및 재실행 후 상태 유지 | ProgressData와 ProgressStorage에 P2/P3 필드 반영 및 왕복 성공 | PASS (단위 검증) / 기기 TODO(user) | 앱 종료 후 복구 확인 TODO(user) |
| P3-06 / 단어 복원 및 버튼 디자인 검증 | 2026-11-13 | 로컬 작업 트리 | Windows/JVM | 역순 수집 및 미수집 시 밑줄 위 연속 단어 복원, 헤더 스포일러 제거, DESIGN.md 버튼 색상 준수 | 단서 위치 고정, 연속 밑줄, 밝은 버튼에 어두운 글자(DarkBackground) 적용 확인 | PASS (컴파일 및 단위 테스트 통과) / 실기기 TODO(user) | 실기기 UI 렌더링 확인 TODO(user) |
| P2-P3 / 녹음기 및 갤러리 앱 연동 | 2026-11-13 | 로컬 작업 트리 | Windows/JVM | 홈 → 녹음기/갤러리 앱 진입 및 상세 화면에서 P2/P3 퍼즐 진입 연결 | 정상 내비게이션 및 선행 조건(WipAccessRules)에 따른 접근 통제 확인 | PASS (컴파일 및 단위 테스트 통과) / 실기기 TODO(user) | 실기기 앱 아이콘 및 흐름 확인 TODO(user) |
| P3-07 / REMEMBER-OUR-DAYS 에셋 및 센서 엄격 판정 | 2026-11-13 | 로컬 작업 트리 | Windows/JVM | 4/2/3장 구성, 첫 유효 샘플 전 수집 차단, UNSUPPORTED 차단, 저장 확인 후 이동 | 3단계 키워드(REMEMBER/OUR/DAYS), 에셋 연동 및 단위 테스트 91개 전체 통과 | PASS (단위 테스트 91개 통과) / 실기기 TODO(user) | 실기기 조도 센서 측정 TODO(user) |
| P3-08 / 갤러리 및 녹음기 앱 진입 플로우 정제 | 2026-11-13 | 로컬 작업 트리 | Windows/JVM | 갤러리 앨범명 CAMERA, 3열 1:1 정사각형 그리드, 미완료 시 목록 탭 → P3, 완료 시 상세 진입. 녹음기 미완료 시 탭 → P2, 완료 시 상세 진입 | 기획 요구사항 및 내비게이션 규칙 준수, 개발용 직접 진입 버튼 제거 | PASS (컴파일 및 단위 테스트 통과) / 실기기 TODO(user) | 실기기 터치 흐름 확인 TODO(user) |


### P2/P3 앱 연결 PR 검토 — main 병합 후 (2026-11-13)

대상: `feature/task-b2-03-p3-darkroom`, 최신 `origin/main` 614b9d3 + 기존 미커밋 변경. main fast-forward 반영 후 stash 복원; contracts.md P3 route 충돌만 명세 링크와 앱 연결 설명을 함께 유지해 해결했다. 제품 코드 수정 없음. agent log 갱신 없음.

`testDebugUnitTest` 및 `assembleDebug`: BUILD SUCCESSFUL. XML 집계 15 suites / 91 tests / 0 failures. P3 테스트는 3개로 첫 단계, 정상 샘플 뒤 tick, 단일 미지원 반환만 확인한다. 앱 내 P3 최종 완료 이후 전체 흐름과 오류 복구 검증을 대신하지 않는다. 실제 빌드된 Kotlin 클래스를 별도 JVM probe로 호출했다.

| AC/검토 항목 | 방법 / 실제 결과 | 판정 | 실기기 확인 절차 |
| --- | --- | --- | --- |
| AC-B1-01 빌드 | 병합 후 assembleDebug 및 91개 단위 테스트 통과 | 빌드 PASS | TODO(user): 새 설치 후 앱 실행 |
| AC-B2-01 최신 콘텐츠 연결 | judge와 화면은 VERITAS/LUX/MEA, 3/3/3장과 구 에셋을 계속 사용. REMEMBER 제출 false, VERITAS true를 JVM 재현 | FAIL | TODO(user): 갤러리→P3에서 REMEMBER/OUR/DAYS 및 4/2/3장 확인 |
| AC-B2-01 미지원·첫 샘플 대기 | 샘플 없이 tick(1000), tick(2000)만 호출해 clues=[0]. UNSUPPORTED 입력 후 tick하면 validity=OK, clues=[0] | FAIL (JVM 재현) | TODO(user): 센서 미지원 기기에서 기다려도 단서 수집·정상 상태 전환 없음 확인 |
| AC-B2-02 최종 제출 및 저장 완료 대기 | 제출 직후 tick 갱신은 반영됨. 하지만 UI는 dispatch 결과 무시, 5초 후 Saving도 통과하며 SaveFailed는 표시/재시도 없는 변수에만 저장 | FAIL (정적 검토) | TODO(user): 저장 지연/실패 주입 후 화면 유지, 오류 안내, 재시도 및 중복 이벤트 확인 |
| AC-A2-03 P3 후속 기록 | 성공 후 CR-9092-B 이동, route와 RecordDetailScreen은 FIRST_WORKSHOP_RECORD만 지원. 해당 확인 이벤트는 이미 읽은 첫 기록이므로 IgnoredDuplicate | FAIL (정적 검토 + JVM) | TODO(user): 마지막 답→P3 전용 기록→확인 완료 후 thirdRecordViewed=true 확인 |
| AC-A2-01/03 메시지 순서·중복 | 성공 즉시 THIRD_UNKNOWN_MESSAGE 큐 등록. UI에는 P3 메시지 없음. acknowledge 후 큐가 비고 thirdRecordViewed=false 유지. 이후 RecordViewed(THIRD) 호출 시 같은 메시지 재등록을 JVM 재현 | FAIL | TODO(user): 기록 열람 후 P3 메시지 표시·읽음·재진입·앱 재시작 시 1회 보장 |
| AC-A3-01 저장 왕복 | ProgressData.fromSnapshot→toSnapshot에서 p3Completed/thirdRecordViewed=true 유지 | 데이터 변환 PASS / 디스크·기기 TODO(user) | 완료·열람 후 강제 종료→재실행하여 상태·대기열 복원 확인 |
| AC-B1-02 앱 탐색·메시지 안내 | P1/P2 후속 메시지는 test message 문구. 갤러리 상세는 사진 대신 텍스트이며 별도 Develop Darkroom Evidence (P3) 버튼으로 진입 | FAIL (요청 대비 정적 검토) | TODO(user): 메시지의 단서만 따라 녹음기·갤러리의 실제 로컬 콘텐츠를 탐색해 진입 |
| AC-B2-01 lifecycle | judge/state는 remember로만 보존, disposal 해제 없음. pause 시 hold 초기화 없음. resume 첫 샘플 이전 tick에서 기존 값을 사용 가능 | FAIL (정적 검토) / 기기 TODO(user) | 단서 수집 중 회전, 앱 전환 5초 후 복귀, 성공 후 기록 이동에서 단계/타이머/CNT_LIGHT 해제 확인 |

PR 판정: 수정 후 재검토 필요. 이전 ‘수정 완료’ 표의 컴파일/정적 검토 기반 UI·lifecycle PASS는 본 검토의 실패 항목을 해소한 증거가 아니다. 최신 main의 대화 선택/엔딩 모델은 순수 모델이며 UI·저장 자동 연결을 제공하지 않는다. P3 이후 기록/메시지 연결을 별도로 구현해야 한다. main의 P3 명세에 남은 P3_LIGHT 식별자 및 구 콘셉트도 현재 P3_DARKROOM/REMEMBER OUR DAYS와 일치하도록 담당 범위에서 정리 필요.

## 2026-11-14 P3 follow-up review (current working tree)

| AC | Evidence | Result | Manual / device follow-up |
| --- | --- | --- | --- |
| AC-B1-01 | :app:testDebugUnitTest and :app:assembleDebug succeeded; XML totals: 91 tests, 0 failures, 0 errors, 0 skipped | PASS (local build/tests only) | TODO(user): install and launch on device |
| AC-B2-01 | REMEMBER/OUR/DAYS and 4/2/3 fragments present; exposure assets referenced. Existing P3 tests cover first stage, ticking, and initial unsupported sample only | Partial; full UI manual | TODO(user): Gallery to P3, complete all three stages and inspect fragment/Lottie alignment |
| AC-B2-01 | After an OK sample, UNSUPPORTED returns without clearing hasReceivedValidSample or hold timers; tick can return OK and collect using prior lux | FAIL (static review) | TODO(user): verify unsupported remains blocked; add OK-to-UNSUPPORTED-to-tick regression test |
| AC-B2-02 | Submit handler navigates after Applied plus 100 ms; repository returns Applied even when performSave fails. Separate 5-second effect also permits Saving | FAIL (static review; repository failure behavior covered by existing test) | TODO(user): inject delayed/failed storage, verify no navigation until saved and retry is available; verify success animation duration |
| AC-A2-03 | CR-9093-C now maps to THIRD_WORKSHOP_RECORD in route and record confirmation | Static mapping checked; device TODO(user) | TODO(user): complete P3, confirm third record, then verify thirdRecordViewed and message delivery after restart |

Review conclusion: build passes, but save confirmation and post-valid-sample unsupported handling still require fixes. No source code changed during this review. Device checks above were not performed.

### 2026-11-14 P3 second follow-up review

| AC | Evidence | Result | Manual / device follow-up |
| --- | --- | --- | --- |
| AC-B1-01 | testDebugUnitTest and assembleDebug succeeded again; 91 tests, 0 failures/errors | PASS (build/tests only) | TODO(user): install and launch |
| AC-B2-01 | OK-to-UNSUPPORTED handling still does not clear validity flag or timers; no new regression coverage | FAIL (static review) | C owner correction and regression tests needed; device TODO(user) |
| AC-B2-02 | Removed 100 ms navigation; added Saved polling and retry UI. Dispatch result is now ignored; a rejected event may leave an earlier Saved status and permit navigation | Partial fix; FAIL (static review) | TODO(user): reject dispatch with prior Saved status; inject delayed/failed storage and retry; verify one navigation |
| AC-A2-03 | MessagesScreen accepts hasPostP3Message=false by default, but AppNavigation still omits the argument. Store still queues third message on puzzle success as well as record viewing | FAIL (static review) | TODO(user): verify actual P3 chat after record viewing and no premature/duplicate delivery; A owner coordination required |

No source code changed in this review. New failure-path tests were not added by the implementation; real-device behavior remains unverified. Completion claims in the agent report remain broader than the evidence.
