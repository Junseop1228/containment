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

## 회차 저장 통합 검증 (2026-11-12, 공식 Task ID 미정)
아래 INT는 이번 검증 항목이며 공식 AC를 새로 배정한 것이 아니다. 기준 HEAD 94498fd + 보존한 미커밋 변경. story 전체 테스트와 assembleDebug 성공(exit 0, 52s), 추가 실제 복원 테스트 후 RunStorageIntegrationTest 성공(exit 0, 9s). XML별 수치 미집계.

| AC/INT ID | 입력·검증 방법 | 실제 결과 | 남은 확인 |
| --- | --- | --- | --- |
| AC-A3-WIP-01 / INT-RUN-RESTORE | ProgressRepositoryTest의 실제 WIP 파일 복원, RunStorageIntegrationTest의 v1/v2 변환 및 완료·선택·receipt 새 인스턴스 복원 | 테스트 작업 성공 | 실기기 TODO(user) |
| AC-A3-WIP-02 / INT-RUN-FAILURE | RunIntegrationTest의 선택/특별/조건/완료/새 회차 실패·공개 상태 유지·후보 차단·동일 재시도 | 테스트 작업 성공 | UI 신규 명령 미연결 |
| AC-A3-WIP-03 / INT-RUN-PRESERVE | 실제 DataStore 미지원/혼합/내외 버전 불일치/타입/모순, 마이그레이션 commit 전 실패 주입 | 오류·원본 보존 테스트 작업 성공 | 물리 디스크 고장 주입은 미실행; 손상 자동 복구 없음 |
| AC-A3-WIP-04 / INT-RUN-START | Start 실패·응답 유실 중복·다음 회차 이후 과거 요청·이력/큐 초기화 | 테스트 작업 성공 | runId 없는 호환 함수의 프로세스 간 식별 한계 |
| AC-A3-WIP-05 / INT-RUN-ORDER | WIP 중복 재저장, 동시 요청, 호출자 취소, 저장 후 CancellationException 및 readCurrent 재확인 | 테스트 작업 성공 | 프로세스 강제 종료 시점별 기기 시험 TODO(user) |
| INT-RUN-TERMINAL | 완료 실패 시 Active 유지, 성공 시 이력과 참조 동시 확정, 같은 완료/상충 완료/완료 후 변경/이전 회차 거절 | 테스트 작업 성공 | 최종 조작 UI·센서 미연결 |
| INT-RUN-COMPILE | :app:assembleDebug | 성공 | release 빌드 미실행 |
| INT-RUN-DEVICE | 튜토리얼→P1→기록 확인→강제 종료→재실행; 메시지 표시 확인→재실행; 새 게임 실패→재시도 | 미실행 | TODO(user): 사실/큐 복원·큐 제거 유지·실패 전 회차 유지 확인 |

## 핵심 대화 해금 검증 (2026-11-12, 공식 Task ID 미정)
PR #21 기준 1c07ed98 + feature/dialogue-access-rules 로컬 변경. 아래 INT는 이번 검증 매핑이며 공식 AC를 배정한 것이 아니다.
story 전체 테스트와 assembleDebug exit 0 / 49s. 추가 저장·코덱 검사 후 RunProgressCodecTest + RunStorageIntegrationTest exit 0 / 13s. XML별 실행·실패·skipped 수치는 미집계.

| 검증 항목 | 대응 테스트 | 실제 결과 | 한계 |
| --- | --- | --- | --- |
| INT-DLG-D1 / P1 호환 | DialogueAccessTest.d1RequiresBothFactsAndDoesNotChangeP1Access | 테스트 작업 성공 | 도입 열람 UI 미연결 |
| INT-DLG-D2 | DialogueAccessTest.d2RequiresEachOfD1P1AndRecord | 8개 사실 조합을 포함한 테스트 작업 성공 | 실제 없는 진행 사실은 생성하지 않음 |
| INT-DLG-LOCK | unassignedDialogueIsLockedButHistoricalChoicesStayConfirmed, directChooseCannotBypassLocksAndDuplicatesRemainStable | 미배정 잠금·직접 요청·같은 선택/변경 검사 성공 | 신규 플레이 엔딩 도달 불가 |
| INT-DLG-INTRO | introFailureBlocksOtherRequestsRetriesRestoresAndResets, introCancellationPropagatesAndReconcilesCommittedResult | 실패 상태 보존·차단·재시도·회차 초기화·취소 재확인 성공 | fake I/O 실패 주입 |
| INT-DLG-HISTORY | historicalMissingPredecessorsAreNotCreatedAndCompletedRunRejectsIntro, 기존 완료/특별 선택 회귀 | 과거 Confirmed 보존·완료 이후 거절 테스트 성공 | 신규 선택 잠금 우회 API 없음 |
| INT-DLG-FILE | introReadAndChoiceRestoreWithoutConsumingPostP1Queue | 실제 파일 재개방 후 열람·선택·큐 복원 성공 | 첫 scope cancelAndJoin 후 다음 생성 |
| INT-DLG-MIGRATE | v2AndV3MigrationPreserveIncompleteChoiceHistoryAndCompletedOutcome, 기존 v1 변환/보존, v4IntroFactsRoundTripAndOldDtoCannotClaimMissingFacts | 기존 사실·불완전 선택·당시 엔딩 보존 및 새 열람 false 검사 성공 | 신규 해금 규칙을 복원 필터로 사용하지 않음 |
| INT-DLG-REGRESSION | story 전체, 기존 ChatEndingModelTest·WipAccessRulesTest 포함 | 테스트 작업 성공, assembleDebug 성공 | release/전체 앱 테스트 미실행 |
| INT-DLG-DEVICE | B 연결 후 도입 본문 표시→확인 요청→D1 선택→재실행; P1/기록 확인→D2; D3 잠금 및 저장 실패 재시도 확인 | 미실행 | TODO(user): B UI 연결 후 실기기 검증 |

## PR #21 compatibilityStart 회귀 검증 (2026-11-16, Task ID 미정)
기준 feature/run-progress-integration / 1c07ed9 + 이번 로컬 수정. 팀원의 기존 실패 보고와 이번 실행을 분리한다.
- 팀원 보고: 1c07ed9에서 두 재현 실패(성공 반환 후 진행 미초기화, 명시적 Start 이후 WRONG_RUN).
- 이번 에이전트 수정 전: 제공 두 테스트만 실행, exit 1 / 37s / 2 tests completed, 2 failed.
- 이번 에이전트 수정 후: 제공 두 테스트와 동일 호환 요청 재시도 검사 한 개 실행, exit 0 / 8s. story 전체(Repository·실제 DataStore 통합 포함) exit 0 / 5s. XML별 수치 미집계.
- 커밋 전 최종 확인: 현재 회귀 클래스(revision/receipt/성공 후 반복 호출 검사 포함) exit 0 / 3s. 운영 코드 변경이 없어 story 전체는 재실행하지 않았다. git diff --check 통과. 앱 패키징 빌드·실기기 미실행이며 전체 테스트 수는 추정하지 않는다.

| AC/검증 항목 | 테스트·방법 | 이번 실제 결과 | 남은 범위 |
| --- | --- | --- | --- |
| AC-A3-WIP-02/04/05: WIP 취소 복구 후 새 게임 | ReviewResetRegressionTest.newGameAfterReconciledWipMustResetProgress | 수정 전 실패, 수정 후 통과 | 저장 취소 fake 주입 |
| AC-A3-WIP-04/05: 명시적 Start 후 새 게임 | ReviewResetRegressionTest.newGameAfterExplicitStartMustNotReuseOldCompatibilityRequest | 수정 전 실패, 수정 후 통과 | PR #22 후속 반영 필요 |
| AC-A3-WIP-02/04: 같은 호환 새 게임 실패·재시도 | ReviewResetRegressionTest.failedCompatibilityResetReusesCandidateAndDoesNotCreateAnotherRun | 같은 후보·ID 생성 수 유지, 성공 후 중복 호출에서 추가 회차·쓰기 없음 검사 통과 | 공개 우회 API 없음 |
| AC-A3-WIP-05: Repository·저장 회귀 | story 전체, ProgressRepositoryTest/RunIntegrationTest/RunStorageIntegrationTest 포함 | 테스트 작업 성공 | 앱 패키징 빌드·전체 앱 테스트 미실행 |
| 실기기 확인 | B군 연결 후 새 게임→튜토리얼 완료→저장 취소/재시도→새 게임의 진행 초기화 및 새 runId 확인; 명시적 Start 후 새 게임도 확인 | 미실행 | TODO(user): 실기기/오류 주입 경로 확인 |

## PR #22에 PR #21 수정 병합 검증 (2026-11-16, Task ID 미정)
- 대상: feature/dialogue-access-rules(740f8de9)에 origin/feature/run-progress-integration(23136e54) 병합. 위 두 검증 절의 동시 추가 충돌은 양쪽 이력을 모두 보존하여 해결했다.
- 이번 실제 실행: :app:testDebugUnitTest --tests 'com.example.containment.story.*' :app:assembleDebug --console=plain, exit 0 / BUILD SUCCESSFUL in 24s. 전체 테스트 수 미집계. 아래 결과는 과거 성공 기록과 별개다.

| 검증 항목 | 방법 | 실제 결과 |
| --- | --- | --- |
| AC-A3-WIP-02/04/05: 호환 새 게임 회귀·같은 요청 재시도 | ReviewResetRegressionTest 제공 2개 + 추가 재시도 1개를 story 전체에 포함 | 테스트 작업 성공 |
| INT-DLG-LOCK/INTRO/MIGRATE | DialogueAccessTest, RunProgressCodecTest, RunStorageIntegrationTest 포함 | 테스트 작업 성공, 해금/복원 검증 완화 없음 |
| 병합 보존 | PR #22 해금·v4·관련 테스트·w1 파일의 HEAD 대비 diff, PR #21 회귀 테스트 원본 대비 diff | 두 비교 exit 0, Repository 두 기능 공존 검토 |
| 앱 호환 | assembleDebug | 성공 |
| 형식 | git diff --check | 통과 |
| 실기기·release·전체 앱 테스트 | 이번 미실행 | TODO(user): B 연결 후 실기기 재확인 |

## P2 진행·기록·회차 저장 (2026-11-16, Task ID 미정)
기준 67d4d129 + feature/p2-run-progress 로컬 변경. 사용자 확정 정책 검증이며 아래 INT는 공식 Task ID/AC를 새로 배정한 것이 아니다.
- 실제 실행 1: :app:testDebugUnitTest --tests 'com.example.containment.story.P2*Test' --console=plain → exit 0 / BUILD SUCCESSFUL in 23s.
- 실제 실행 2: :app:testDebugUnitTest --tests 'com.example.containment.story.*' :app:assembleDebug --console=plain → exit 0 / BUILD SUCCESSFUL in 8s.
- 실제 실행 3 (저장 완료 API 검증): :app:testDebugUnitTest --tests 'com.example.containment.story.P2SaveConfirmationTest' → 4 passed, 0 skipped, 0 failed / BUILD SUCCESSFUL. (isWipEventSaved 단독 검증: 이전 저장/회차 오인 방지, 직렬화 대기, I/O 취소/재진입 복원, 완료 회차 차단)
- 전체 XML별 tests/failures/skipped 수치는 집계하지 않았다. 과거 성공과 이번 실행을 구분한다.

| 검증 항목 | 대응 검사 | 실제 결과 | 한계 |
| --- | --- | --- | --- |
| INT-P2-ACCESS | P2ProgressTest.accessAndStoreRequireEveryPrerequisite | 선행 조합·성공/기록/큐 분리·접근·중복·소비 후 재등록 없음 검사 성공 | B UI 미연결 |
| INT-P2-FAILURE | failedP2AndRecordWritesRetainWipCandidateAndRetryOnlyOnce | 두 이벤트 각각 메모리 반영·디스크 실패·후보 차단·동일 재시도·revision·새 게임·이전 회차 거절 검사 성공 | fake I/O 실패 주입 |
| INT-P2-COMPLETED | completedHistoryRemainsImmutableAndNewRunResetsOnlyCurrentP2Facts | 완료 회차 거절·새 회차 초기화·이력 보존 성공 | 신규 플레이 엔딩 제한은 유지 |
| INT-P2-CODEC | mappingAndCodecPreserveP2QueueAndRejectContradictions | v5 왕복·큐/선택/도입/receipt·모순·구형 DTO의 가짜 새 사실 거절 성공 | 기존 해금·엔딩 검증 유지 |
| INT-P2-RESTORE | P2StorageTest.puzzleAndExplicitRecordEachRestoreInANewDataStore | P2만 완료/명시적 기록 확인/큐 소비 각각 실제 파일 재개방 성공 | 첫 scope cancelAndJoin 후 다음 생성 |
| INT-P2-LEGACY | teammateV1PreservesTrueAndQueueWithoutGeneratingMessages | 버전 명시/암묵적 v1·과거 true·빈 큐/기존 큐·관계없는 키 보존 성공 | 과거 true는 버튼 조작 증거 아님 |
| INT-P2-BINARY | v2V3V4PreserveChoicesArchiveReceiptAndIntroWithoutInventingP2 | v2~v4 이력·선택·receipt·도입 보존 및 없는 P2 false 검사 성공 | v1 부재 변환은 기존 회귀도 포함 |
| INT-P2-PRESERVE | unsupportedP3ContradictionsWrongTypesAndMixedKeysKeepOriginalPreferences, failedLegacyP2MigrationIsAtomic | P3 true/false·타입·선후 모순·혼합 키·변환 저장 실패 원본 보존 성공 | P3 키 포함 형식은 지원 범위 밖 |
| INT-P2-REGRESSION | story 전체의 ReviewResetRegressionTest, DialogueAccessTest 및 기존 저장/9엔딩 검사 | 테스트 작업 성공, assembleDebug 성공 | 전체 앱 테스트/release 미실행 |
| INT-P2-DEVICE | B 연결 후 P2→녹음 목록→rec_01 확인→갤러리 안내→재실행, 확인 전 이탈·실패 재시도·표시 후 acknowledge 확인 | 미실행 | TODO(user): UI 연결 후 실기기 검증 |

## P2 저장 확인 및 로컬 v6 재검증 (2026-11-21)

`842dbd2` + `feature/p3-storage-compat` 작업 트리. TASK-A2-03 및 TASK-A3-01/A3-02 관련 일부 기준을 검증했다. 위 11월 16일 v5 결과와 별도인 Codex 실행이다. P2 3개 클래스, P3StorageCompatTest, ProgressRepositoryTest, RunProgressCodecTest, RunStorageIntegrationTest, RunIntegrationTest, ReviewResetRegressionTest, DialogueAccessTest를 필터링해 `:app:testDebugUnitTest`와 `:app:assembleDebug`를 실행했다. exit 0 / BUILD SUCCESSFUL in 2m 25s.

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AC-A2-01/02 · INT-P2-ACCESS | 2026-11-21 | 842dbd2 + 로컬 v6 | Windows JVM | P2ProgressTest | P2 완료와 기록 확인 분리, 확인 시 대기열 한 번 등록 | 테스트 성공 | PASS (단위) | UI 정책 연결은 별도 |
| AC-A3-WIP-02/05 · INT-P2-FAILURE | 2026-11-21 | 동일 | Windows JVM | P2SaveConfirmationTest, 저장 후 취소 및 읽기 I/O 실패 주입 | 저장 확인 false, 후보·큐 유지, 읽기 회복 후 추가 쓰기 없이 true | 테스트 성공 | PASS (단위) | UI 재시도·화면 수명주기는 별도 |
| AC-A3-01 · INT-P2-RESTORE | 2026-11-21 | 동일 | Windows JVM, 실제 DataStore 파일 | P2StorageTest, v5의 두 번째 기록과 순서 있는 큐를 v6로 승격 후 재개방 | 기존 회차 사실·큐·순서 복원, 없는 P3는 false | 단계별 재개방 및 v5→v6 테스트 성공 | PASS (저장 파일) | Android 프로세스 재실행은 아래 행 |
| AC-A3-WIP-03/05 · P3 저장 호환 | 2026-11-21 | 동일 | Windows JVM, 실제 DataStore 파일 | P3StorageCompatTest/P2StorageTest/RunStorageIntegrationTest | 정상 타입 false/true 변환, 모순·타입 오류·혼합·저장 실패 원본 보존 | 테스트 성공 | PASS (저장 파일) | 원격 UI와 합친 빌드·기존 설치 전환은 미검증 |
| AC-A3-WIP-04/05 · 회차 회귀 | 2026-11-21 | 동일 | Windows JVM | ProgressRepositoryTest, RunIntegrationTest, ReviewResetRegressionTest, DialogueAccessTest, RunProgressCodecTest | 회차 경계·새 게임·해금·과거 형식 유지 | 테스트 성공 | PASS (단위) | 전체 앱 테스트·release 미실행 |
| INT-P2-DEVICE | 2026-11-21 | 팀 통합 빌드 필요 | 실기기 미실행 | P2 성공 직후 복귀 및 재실행 → 확인 없이 상세 이탈 → rec_01 확인 → 메시지 표시 전/표시 및 acknowledge 저장 후 각각 종료·재실행 | 완료·기록·대기 상태가 단계별로 복원되고 표시 완료 메시지는 재발송하지 않음 | 로컬 UI 연결 지점 확인 | TODO(user) | B군 연동 및 기존 팀 Preferences→v6 실기기 확인 후 재검증 |

## TASK-A2-05 제안 정책 — 대화 해금 및 최종 진입 (2026-11-21)

`feature/final-progress-rules`, 기준 `0be92d5` + 로컬 변경. `:app:testDebugUnitTest --tests 'com.example.containment.story.*' :app:assembleDebug --console=plain` 실행 결과 exit 0, `BUILD SUCCESSFUL in 1m`.

| AC/INT ID | 날짜 | 커밋/빌드 | 기기·Android | 사전 상태·입력 | 기대 | 실제 | 통과 | 결함·재검증 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TASK-A2-05 · D1~D5 | 2026-11-21 | 0be92d5 + 로컬 변경 | Windows JVM | DialogueAccessTest의 선행 조합·직접 Choose·새 회차·기존 확정 선택 | 누락 잠금, 순차 확정, 동일 선택 중복, P1 조건 유지 | 테스트 통과 | PASS (단위) | 실제 대화 화면은 B군 연결 후 확인 |
| AC-A2-04 · 최종 진입 제안 | 2026-11-21 | 동일 | Windows JVM | 첫 기록만 확인, 세 번째 기록 또는 D5 누락, 과거 저장의 기존 완료 근거·방향, 전체 선행 완료 | 누락 안내 및 명령 거절, 모두 충족 시 진입 허용, 근거 쓰기 실패는 후보로 남고 같은 명령 재시도 | DialogueAccessTest 통과 | PASS (단위) | 기존 기획의 관리 기록 ID와 실제 화면은 팀 검토 대상 |
| AC-A3-WIP-02/04/05 · 저장 회귀 | 2026-11-21 | 동일 | Windows JVM 및 DataStore 파일 | 전체 story 검사, RunIntegrationTest·RunStorageIntegrationTest·ReviewResetRegressionTest·기존 마이그레이션 및 선택 회귀 포함 | 과거 완료 보존, 공식 명령 경로의 완료 재시도·복원, 기존 새 게임 동작 유지 | 테스트 통과 | PASS (단위·저장 파일) | 전체 앱 테스트와 release 빌드는 미실행 |
| AC-C3-03 · 최종 조작 및 결과 화면 연결 | 2026-11-21 | B·C군 통합 필요 | 실기기 미실행 | 신규 회차 D1~D5와 제안된 세 기록 확인 뒤 최종 조작 취소 및 성공, 완료 저장 후 앱 종료·재실행 | 취소 시 결과 없음, 성공 시 한 번 저장, 재실행에서 저장 결과 표시 | A군 명령과 파일 복원만 검증 | TODO(user) | B·C군 이벤트 연결 후 실기기 확인 |
