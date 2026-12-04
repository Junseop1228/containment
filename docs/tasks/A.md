# A군 Task — 진행 관련 세부 기능 (담당: 홍민지)

- 계정별 게임 저장 귀속, 로컬 저장 선택, 서버 백업, 실패 재시도와 중복 방지는 A군 홍민지(callmeminji) 담당이다. PR #34의 기존 로그인과 `users/{uid}` 프로필 저장을 재사용한다. 비필수 과제 수신·저장 연결은 contracts.md 11절의 후속 요구사항이다.

11/05 미팅: 민지는 진행 관련 세부 기능을 맡는다. phase 순서, 퍼즐 성공 후 기록 열람 조건, UNKNOWN 메시지 발생 조건과 순서(가상 Messages 앱의 내용), 저장·복구가 포함된다.
아래는 Notion Task 문서에서 옮긴 요약이다. 담당자가 구체화하며 갱신한다.

## A1 기록 탐색
- TASK-A1-01 콘텐츠 ID 목록 / A1-02 홈·앱 화면 콘텐츠 / A1-03 목록·상세·잠금·손상 상태 / A1-04 열람 이벤트를 A2로 / A1-05 콘텐츠·화면 검증
- AC-A1-01 진입 → 뒤로 → 재진입 시 화면 중복 없음
- AC-A1-02 중복 ID·없는 자산·없는 조건 참조 0건
- AC-A1-03 잠금 시 본문 차단, 해제 후 열람하면 읽음 상태 유지

## A2 이야기·메시지·접근 조건
- TASK-A2-01 진행 규칙·상태 모델 / A2-02 이벤트 처리·1회 발생·메시지 대기열 / A2-03 P1·P2 연결 / A2-04 P3 권한 변화·후속 알림 / A2-05 최종 선택 진입 조건 / A2-06 진행 순서 검증
- (신규 제안) 실제 Android 알림 발송, 권한 거부 시 앱 내 메시지로만 전달
- AC-A2-01 같은 이벤트 반복에도 메시지 1회
- AC-A2-02 사진 열람·P2 완료 둘 다 충족 시에만 다음 사건
- AC-A2-03 P3 성공만 권한 해제, 후속 알림 1회
  - 2026-11-22 PR #28 기준 통합: P3 성공은 완료 사실만 저장하고 CR-9093-C의 명시적 확인에서 세 번째 기록 열람과 후속 큐를 함께 저장한다. B 호출부도 동일 회차·사건의 저장 확인 후 이동하도록 연결한다. 상세는 contracts.md 10절의 main 통합 연결 및 verification.md를 따른다. 실기기 검증과 구버전 조기 P3 메시지 변환 문제는 미완료다.
- AC-A2-04 관리 기록 3종 열람 시에만 최종 선택 진입

### TASK-A2-01 WIP 상태 모델 완료 기준
아래는 이번 WIP 범위의 기준이며 위 후반부 요구사항을 대체하거나 삭제하지 않는다.
연결안은 `docs/spec/contracts.md` 2절에 기록하며 B·C군 리뷰 전 제안 상태다.
- AC-A2-01-WIP-01: `story/`에 최소 ID 타입, 불변 `ProgressState`, `ProgressEvent`, 순수 접근 조건 계산을 정의한다. 초기 진행 사실은 모두 미완료다.
- AC-A2-01-WIP-02: 튜토리얼 완료 시 P1 접근, 튜토리얼 완료·P1 성공 시 첫 기록 접근, 세 사실(튜토리얼·P1·기록 열람) 충족 시 첫 UNKNOWN 메시지 접근을 허용한다.
- AC-A2-01-WIP-03: 첫 기록은 작업실 사진·짧은 메모를 묶은 하나로 취급한다. 콘텐츠 ID와 상세 화면 [확인 완료] 시점의 열람 완료 기준은 임시 연결안임을 명시한다.
- AC-A2-01-WIP-04: 초기 상태, 정상 진행 사실별 접근, 선행 사실이 빠진 조합의 접근 차단을 단위 테스트한다.
- 제외: 실제 이벤트 처리 객체, StateFlow 제공, 메시지 대기열, 로컬 저장, P2 이후 퍼즐, 실제 Android 알림, 엔딩.
- A2-02에서 이벤트 중복 처리·순서 검증·상태 갱신과 해당 테스트를 구현한다. 기존 AC-A2-01의 메시지 1회 보장은 이번 타입 정의만으로 완료된 것이 아니다.

### TASK-A2-02 WIP 이벤트 처리 완료 기준
B·C군 리뷰 전 연결 제안을 유지하며, 기존 후반부 AC는 이번 WIP 범위와 별개로 남긴다.
- AC-A2-02-WIP-01: 같은 Store에서 튜토리얼 → P1 → 첫 기록 확인 순서로 반영하고 Applied / IgnoredDuplicate / Rejected를 구분한다.
- AC-A2-02-WIP-02: 선행 조건 없는 사건은 상태 변경 없이 거절하고 자동 재생하지 않는다.
- AC-A2-02-WIP-03: 첫 기록 최초 확인 시만 메시지 표시 요청을 등록한다. 표시 완료 확인은 대기열만 제거하고 해금을 유지하며 중복 사건으로 재등록하지 않는다.
- AC-A2-02-WIP-04: 동시 중복 입력도 한 번만 반영하고, 외부에는 읽기 전용 StateFlow와 수정 불가능한 대기열을 제공한다. 상태·대기열은 원자적으로 갱신한다.
- AC-A2-02-WIP-05: 정상 순서·중복·잘못된 순서·표시 완료·동시 입력·외부 변경 차단·StateFlow 관찰 테스트 및 기존 WipAccessRulesTest를 실행하고 실제 결과를 기록한다.
- 구현: `ProgressStore`, `ProgressSnapshot`, `ProgressEventResult`와 Store 단위 테스트 추가. A2-01 모델·ID·접근 규칙 재사용. 테스트 실행 결과는 같은 변경의 `docs/agent-log/callmeminji/agent-log-w1.md` TASK-A2-02 절에 기록한다.
- 현재 검증 결과: Store 테스트 11개 작성. 기존 WipAccessRulesTest 5개와 함께 실행을 시도했으나 JDK 25 자동 다운로드 HEAD 요청이 HTTP 504로 실패하여 컴파일·테스트가 시작되지 않았다. 이번 실행의 16개 테스트는 미실행이며 통과로 처리하지 않는다. 환경 해결 후 재검증 필요.
- 후속 연결: 같은 Store 인스턴스 주입, C 성공 이벤트 전달, B 수명주기 기반 관찰·단일 표시 담당·확인 응답. 앱 종료 후 복구는 A3다.
- 제외: UI·센서·MainActivity·로컬 저장·후반부 퍼즐·실제 Android 알림.

## A3 저장·복구·새 게임
- TASK-A3-01 저장 정책 / A3-02 저장·불러오기 / A3-03 이어하기 분기 / A3-04 새 게임·엔딩 복원 / A3-05 검증
- AC-A3-01 종료·재실행 후 확정 상태 동일
- AC-A3-02 유지 타이머는 복원하지 않음
- AC-A3-03 새 게임은 게임 진행만 초기화, 기기 데이터 무관

### TASK-A3-01 / TASK-A3-02 WIP 로컬 저장 및 복원 완료 기준
- AC-A3-WIP-01: DataStore Preferences 및 Mutex 단일 순차 경로 기반으로 진행 상태(`ProgressState`)와 대기열(`pendingMessages`)을 단일 원자적 스냅샷으로 저장 및 복원한다.
- AC-A3-WIP-02: `InitializationState` (`Loading`, `Ready`, `RecoveredFromCorruption`, `Error`) 및 `SaveStatus` (`Idle`, `Saving`, `Saved`, `SaveFailed`) 상태를 노출하고 준비 전 요청 거절과 실패 시 `retryLastSave()`를 제공한다.
- AC-A3-WIP-03: 데이터 부재 시 기본 초기화, 파일 손상 시 `RecoveredFromCorruption` 복구, 일반 I/O 읽기 실패 및 미지원 스키마 버전 시 덮어쓰기 방지 예외 처리를 수행한다.
- AC-A3-WIP-04: 새 게임 초기화(`resetNewGame()`) 시 디스크 및 메모리를 순차 초기화하며, 실패 시 디스크 실패 결과를 반환하고 기존 메모리 상태를 보존한다.
- AC-A3-WIP-05: 단위 테스트를 통해 복원, 대기열 제거, 최신 상태 순차 저장, 새 게임 덮어쓰기 방지, 손상 복구, 스키마 및 I/O 에러를 검증하고 기존 16개 story 단위 테스트 통과를 유지한다.

## 채팅·엔딩 모델 / Task ID 미정
- 사용자 승인 범위: A군의 순수 이야기 모델만 구현. 공식 Task ID와 UI/센서 최종 조작 담당은 아직 미정이다. 기존 Task ID와 AC를 대체하지 않는다.
- 코드: `story/ChatChoices.kt`, `story/EndingRules.kt`; 테스트: `ChatEndingModelTest`.
- 완료 기준(이 작업 내 항목 번호이며 공식 AC ID가 아님):
  1. D1~D5, A/B/C 최초 선택 확정, 동일 선택 중복, 변경 요청 거절, 방어적 복사.
  2. 승인된 15항목 배점으로 기록에서 점수 계산. 특별 선택은 점수에 미반영. 배점/판정 버전 각각 1.
  3. 특별 선택의 선행 조건 검사 및 외부 복원 기록의 판정 시 재검사.
  4. 핵심 선택 전체·필수 진행·최종 선택·최종 조작 완료 이후 그룹 내 히든 → 조건부 → 기본으로 하나만 판정. 미완료·모순은 명시적 거절.
  5. 243조합, 9엔딩, 우선순위, 조건 누락, 불변성 및 기존 story 회귀 테스트. 실제 실행 결과는 개인 로그에 기록.
- 연결 규약: `docs/spec/contracts.md` 6절. 이미 해금된 대화에만 쓰는 순수 전이 모델이며 최종 UI 진입점이 아니다. 동시 요청 직렬화·해금 권한·현재 회차 소유권 검사는 후속 통합 책임이다.
- 이번 제외: ProgressState/Store/Repository/Storage 및 저장 스키마 변경, UI/Navigation/MainActivity/센서 변경, 외부 API, 라이브러리 추가. 새 Android UI 컴포넌트 구현으로 집계하지 않는다.
- 후속: 앱–ProgressRepository 연결 보완 및 실기기 검증(651b86e에는 WIP 연결 존재), 도입 메시지/D1~D5 해금 순서, 튜토리얼 센서 연결 검증 및 최종 조작 연결, 신규 회차·계정 데이터와 저장 마이그레이션, 도감·공유·로그인·외부 조건 연결.
- 기존 별도 이슈: `RecoveredFromCorruption` 타입은 있지만 Repository에 해당 상태로 전환하는 복구 경로가 없다. 이번에 수정하지 않는다.

## 회차 저장 모델·직렬화·v1 변환 검증 / Task ID 미정
- 선행: PR #19 (https://github.com/Junseop1228/containment/pull/19), 기준 커밋 6913957. 선행 채팅·엔딩 타입에 의존하는 후속 준비 작업이다.
- 구현 범위: `RunProgress.kt` 불변 로컬 회차/완료 이력, `RunProgressData.kt` 저장 DTO·엄격한 매핑·순수 v1 변환, `RunProgressCodec.kt` 바이너리 왕복 변환.
- 검증 기준(공식 AC ID 아님): 왕복·기존 WIP/대기열 보존·점수 재계산·특별 근거·중복 항목·알 수 없는 ID/버전·완료 참조와 당시 결과·불변성·결정적 v1 변환 및 기존 story 회귀. 테스트는 `RunProgressCodecTest`.
- 정책: 진행 중 회차 포기는 완료 이력을 만들지 않음. 새 회차는 새로운 runId, 완료 이력은 보존. 완료 회차는 runId별 원본 이력을 참조. 실제 새 게임 명령·보존 트랜잭션은 미구현이며 이 항목을 동작 검증 완료로 취급하지 않는다.
- 현재 앱은 기존 v1 경로를 계속 사용한다. ProgressRepository/ProgressStorage/ProgressData 및 DataStore 파일/스키마는 변경하지 않는다. 신규 후보 스키마 2는 활성화되지 않았다.
- 상세 저장 형식·복원/소유 범위·후속은 contracts.md 7절. 새 라이브러리·빌드 설정 변경 없음.
- 미구현/미검증: 파일 마이그레이션 실행, 새 게임 저장, 동시성, 응답 유실, 계정 인증/이전/동기화, 실제 API/UI 연결.

## 실제 Repository·DataStore 회차 저장 통합 / Task ID 미정
- 사용자 승인 범위: PR #20 기준 feature/run-progress-integration의 기존 미커밋 구현을 보존하고 검증·보완. 기존 A3 AC를 대체하는 공식 Task ID는 배정하지 않았다.
- 구현: 같은 ProgressRepository/Preferences 파일에서 RunProgress를 단일 원본으로 사용. WIP 메모리 우선 저장, 신규 명령 디스크 우선 확정, 미해결 후보 차단·동일 재시도, revision/회차 검사, 완료 원자 저장, 완료 이력 보존 새 회차, 마지막 Start receipt 영속화.
- 형식: 운영 v1 타입 키와 PR #20 준비 바이너리 v2를 엄격히 읽고 활성 바이너리 v3로 원자 변환. 타입·논리·marker 불일치/미지원/읽기 오류에서는 원본 보존 및 일반 새 게임 거절. 상세 계약은 contracts.md 8절.
- 검증: ProgressRepositoryTest의 14개 기존 테스트를 새 Storage 인터페이스에 맞춤. 파괴적 오류 복구 기대값은 이번 사용자 원본 보존 정책에 맞춰 거절·보존 검사로 변경했다. RunProgressCodecTest의 미래 버전 입력은 지원 버전 3에서 4로 변경했으며 거절 기대는 유지했다.
- 신규 RunIntegrationTest: 마이그레이션 실패·선택/특별 선택/조건/완료/새 회차 실패·후보 차단·중복·이전 회차·완료 후 변경·WIP 재저장·취소/동시 요청. RunStorageIntegrationTest: 실제 파일 v1/v2 변환·실패 트랜잭션·원본 보존·revision 충돌·새 인스턴스의 완료/선택/Start receipt 복원. 첫 scope cancelAndJoin 후 다음 인스턴스를 생성한다.
- 실제 실행: story 전체 테스트 및 assembleDebug 명령 exit 0 / BUILD SUCCESSFUL in 52s. 이후 추가한 실제 완료 이력/선택/receipt 복원 테스트를 포함한 RunStorageIntegrationTest 명령 exit 0 / BUILD SUCCESSFUL in 9s. 최초 실행 69개 중 2실패는 미래 버전 입력이 활성 v3와 겹친 테스트 문제였으며 위 변경 후 성공했다. XML별 수치는 IDE 검색에서 결과 파일이 노출되지 않아 집계하지 않았다.
- 미완료/미연결: 신규 명령 UI, D1~D5 해금 순서, 최종 센서 조작, 영구 단서 외부 원장·계정 귀속, 외부 API. 실제 기기·전체 앱 테스트·release 빌드는 미실행. Android UI 컴포넌트를 추가한 작업이 아니다.
- 기존 초기화 실패에서 새 게임으로 복구하던 정책은 원본 보존으로 변경했다. runId 없는 기존 콜백 보호 한계와 resetNewGame의 프로세스 간 요청 식별 한계를 contracts.md 8절에 기록했다.

## 핵심 대화 해금 규칙·Repository 검사 / Task ID 미정
- PR #21에 의존. 기준 1c07ed98ac73029b404c61caa8f682027df1dc87에서 feature/dialogue-access-rules 생성·전환. 원격 머지 상태 미조회.
- 공통 DialogueAccessRules: Locked(reason)/Available/Confirmed(choice). D1=튜토리얼+도입 본문 열람, D2=D1+실제 P1+첫 기록 확인, D3~D5=CONTENT_UNASSIGNED. 기존 P1 접근 조건 유지.
- ConfirmIntroMessageRead(expectedRunId): 본문 실제 표시 뒤 B군이 호출할 저장 성공 후 확정 명령. 선행·회차·완료 검사, 중복·실패·재시도·취소 경로 재사용, 새 회차 false. UI 자동 호출 없음.
- Choose는 동일 직렬화 경로에서 조회와 같은 규칙으로 승인. 잠긴 신규 선택은 DIALOGUE_LOCKED + 세부 사유. 기존 동일 선택 중복·다른 선택 충돌 계약 유지.
- 저장 v4: v3 본문 뒤 도입 열람 확인 회차 ID 목록 추가. v1/v2/v3의 열람은 false, WIP·큐·선택·이력 보존. 현재 해금 규칙을 과거 선택 복원에 소급하지 않는다.
- 검증: DialogueAccessTest의 조건 조합/직접 호출 잠금/중복·변경/열람 실패·재시도·복원·새 회차/완료·이전 회차/큐 분리/취소. 실제 DataStore의 v2/v3→v4 보존 및 열람·선택 재개방, Codec v4 왕복/모순 검사. 기존 순수 ChatEndingModelTest의 배점·9개 엔딩 검사는 변경 없음.
- 기존 완료·특별 선택 통합 테스트는 신규 D3~D5 잠금 때문에 과거 저장 fixture 복원 상황으로 구분했다. 테스트 삭제나 운영 Repository 잠금 우회 API 추가 없음. 미래 버전 거절 입력만 4→5로 이동.
- 실행: story 전체 + assembleDebug exit 0 / BUILD SUCCESSFUL in 49s. 추가 저장·코덱 검사 후 두 클래스 재실행 exit 0 / BUILD SUCCESSFUL in 13s. XML별 수치 미집계. 상세 매핑은 verification.md.
- 제한: D3~D5 미배정으로 현재 신규 플레이는 엔딩까지 도달 불가. 신규 도입 확인·채팅 UI 미연결, 실제 기기/전체 앱 테스트/release 빌드 미실행. UI·Navigation·본문·센서·배점·엔딩·빌드 버전 변경 없음. B군 계약은 contracts.md 9절.

## P2 진행·두 번째 기록·회차 저장 / Task ID 미정
- PR #22 후속. 67d4d129에서 feature/p2-run-progress 생성. main/P3 브랜치 merge 없음, stage/commit/push 없음.
- 팀원 origin/main 614b9d33와 P3 브랜치 7f01a83의 P2_MORSE/SECOND_WORKSHOP_RECORD/SECOND_UNKNOWN_MESSAGE 및 선행 조건을 재사용한다. A군의 단일 RunProgress 경로로 조정하며 P3는 구현하지 않는다.
- 정책: P2 성공은 p2Completed만, rec_01 상세 명시적 확인은 secondRecordViewed와 후속 메시지 후보를 함께 반영. 기록 확인 저장 완료 뒤 갤러리 안내 표시. 음성 재생 완료는 조건이 아니다.
- 구현: ProgressState/Store/접근 조건·ID/거절 사유, v1 DTO·Run DTO/Mapping·Codec v5·실제 DataStore. 기존 회차 ID·실패·취소·완료 보호·새 게임 재시도 경로 재사용. Repository·배점/엔딩·D3~D5 잠금 변경 없음.
- 변환: v1~v4 없는 사실 false, P2-only 팀원 Preferences의 기존 true/큐 보존(실제 버튼 증거로 표현하지 않음), 선택/완료/요청/도입 사실 보존. P3 키(거짓 포함)·타입/모순/혼합/미지원은 원본 보존 후 명시적 오류. 변환으로 큐 생성 없음.
- 검증: P2ProgressTest/P2StorageTest 성공(exit 0, 23s), story 전체 및 assembleDebug 성공(exit 0, 8s). 과거 완료와 PR #21/#22 회귀 포함. 구형 fixture와 버전 기대만 v5에 맞춰 조정했으며 테스트 기대 완화/삭제 없음. 상세는 verification.md.
- 남은 작업: B군 P2→녹음 목록 이동, rec_01 확인 버튼과 runId 전달, 메시지 본문 표시 후 acknowledge, 알림 문구 역할 통일. UI/Navigation/본문/에셋·P3 구현 및 실제 새 흐름 연결은 미완료. contracts.md 10절을 전달한다. 실기기/release/전체 앱 테스트 미실행.

## TASK-A-FINAL-31 서버 엔딩 복원 및 로그인 재조회 보완
- 범위: A군 `save/`, `story/`, 관련 단위 테스트와 저장 계약. 기존 서버 복원 커밋 `9a64f10`을 main 기준으로 포함한다. 인증·UI·Navigation 패키지는 변경하지 않는다.
- AC-A-FINAL-31-01: 실제 계정 로그인 및 프로세스 시작의 계정 저장 준비에서 서버 current와 엔딩 이력을 조회한다. 과거 백업 성공 저널만으로 조회를 생략하지 않는다. 동일한 정상 Ready에 대한 중복 `select`는 기존 멱등성을 유지한다.
- AC-A-FINAL-31-02: 재설치 또는 과거 설치 스냅샷에서 검증된 완료 이력을 로컬에 병합하며 중복 로그인으로 완료 이력이나 revision을 중복 증가시키지 않는다. 확인된 동일 서버 계보에서는 마지막 서버 백업보다 앞선 로컬 활성 회차를 보존한다. 동일 계보의 서버 이력에서 이미 완료된 로컬 활성 회차는 선택·진행이 완료 기록의 일부로 확인될 때만 서버의 현재 회차로 진행한다. 다른 계보의 활성 회차 및 같은 ID의 상충하는 완료 이력은 Conflict로 보존한다.
- AC-A-FINAL-31-03: 일시적 조회 실패 시 과거 백업 확인 또는 진행 사실이 있는 정상 로컬 저장은 플레이할 수 있다. 복원 대기 Ready는 자동·직접 백업을 차단하고, 다음 `select`/재로그인/앱 재시작에서 재조회한다. 미확인 신규 설치는 빈 Ready로 통과하지 않는다.
- AC-A-FINAL-31-04: 서버 형식·소유권·참조·엔딩 판정 검증 실패를 오프라인 성공으로 처리하지 않는다. 이전 계정 및 선택 세대의 늦은 결과는 새 계정에 반영하지 않는다.
- 검증: `GameBackupRecoveryTest`, 저장·story 회귀 및 앱 전체 단위 테스트. 실제 계정으로 재설치 → 로그인 → 도감 확인과 네트워크 실패·복구는 실기기 확인이 필요하다.

## TASK-A2-06 후속 — 기록 열람 알림과 D4–P4–D5 연결

- 사용자 승인: story/save 및 ui/navigation 공동 통합. P4 인식·판정 기준, SEAL·stats·QR 복귀 결함은 범위 밖.
- AC-A2-FLOW-01: 신규 P4 요청과 완료 저장은 D4 확정 뒤에만 허용. 신규 D5는 P4 완료 저장 뒤 허용하며 정상 UI는 완료 직후 복원 결과 화면을 먼저 표시. 결과 열람은 추가 저장하지 않음.
- AC-A2-FLOW-02: 실제 표시된 기록 열람은 현재 계정·runId·화면에 귀속하며 중복 사건으로 메시지를 재생성하지 않는다. 실패 시 동일 사건으로 재시도.
- AC-A2-FLOW-03: 후속 배너 표시 이력은 실행 중 메모리에서만 유지하고 계정·회차 전환 시 초기화. 기존 pendingMessages 및 D2/D3/D4 확정 선택으로 표시 대상을 계산하며 읽음 큐는 변경하지 않음. 재실행 후 미읽음 배너 재표시는 허용.
- AC-A2-FLOW-04: v1~v8 및 과거 확정 D5·완료 엔딩 보존. main의 로컬 v8·백업 스키마 1·wire v6/v7·digest 인코딩을 유지하며 표시 관련 영구 필드는 추가하지 않음.
- 검증: RecordMessageFlowTest, DialogueAccessTest, 기존 P4·저장·백업 회귀 및 전체 JVM 테스트. 실제 배너 표시·수명주기는 실기기 항목.

## 주차 목표
- 2주차: 콘텐츠 목록·홈 골격, P1 후 메시지, 저장 모델 / 3주차: P2 조건, 잠금·손상, 이어하기 / 4주차: P3·P4·최종 진입, 엔딩 저장 / 5주차: 검증
