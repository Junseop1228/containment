# 군 간 연결 규약

이 파일의 형식을 바꾸는 변경은 같은 PR에서 이 파일을 함께 고치고, 영향 받는 군 담당자의 리뷰를 받는다.
상태: 1절과 12~15절은 통합 워크트리의 계약과 구현 상태를 기록한다. 2절은 A군의 초기 WIP 연결 제안, 3·4절은 C군 제안, 11절은 비필수 과제의 후속 설계 계약이다.

## 1. 화면 경로 및 이동 규약 (B1-02, 담당 B)

### 1.1 경로 목록 (Route Definitions)
| 경로 이름 (Route) | 화면 설명 | 전달 인수 | 비고 |
| :--- | :--- | :--- | :--- |
| `title_sign_in` | 타이틀·Google 로그인 화면 (`TitleSignInScreen`) | 없음 | 게임 밖 진입 화면, Google Sign-In 및 Firebase 세션 복원 |
| `lobby` | 로그인 후 로비 화면 (`LobbyScreen`) | 없음 | 게임 밖 로비 (New Game / Continue / Sign Out) |
| `intro` | 도입 (중고폰 구매 스토리 & 초기화 진행) | 없음 | 시작 화면 |
| `reset_error` | 초기화 오류 화면 (`S02 Reset Error`) | 없음 | 오류 코드 `07-114-C` 표시 |
| `tutorial` | 센서 진단 튜토리얼 (`S03 Recovery Diagnostic`) | 없음 | C군 흔들기 진단, 완료 저장 후 HOME 이동 |
| `messages` | 메시지 대화 목록 (`MessagesScreen`) | 없음 | 홈 메시지 앱 아이콘 진입 기본 경로 (대화 목록 표출) |
| `messages?conversationId={conversationId}` | 메시지 특정 대화 상세 (`MessagesScreen`) | `conversationId` (선택, 예: `"UNKNOWN"`) | 앱 내 UNKNOWN 배너 탭 시 직접 진입 |
| `home` | 가상 OS 홈 화면 (`FirstContactScreen` → `HomeScreen`) | 없음 | 앱 그리드와 첫 UNKNOWN 배너 |
| `puzzle/p1` | P1 기울기 퍼즐 (`P1PuzzleScreen`) | 없음 | P1 신호 정렬 퍼즐 |
| `puzzle/p2` | P2 모스부호 디코더 퍼즐 (`P2PuzzleScreen`) | 없음 | P2 3단계 키워드 모스부호 해독 퍼즐 (진동/시각 신호, 수신기 복구, 종이 매뉴얼, 디버그/릴리즈 구분) |
| `puzzle/p3` | P3 암실 조도 퍼즐 (`P3PuzzleScreen`, `docs/spec/p3-light-puzzle.md`) | 없음 | P3 갤러리 연동 밝기별 글자 발견 및 조합 퍼즐 |
| `puzzle/p4` | 음성 조각 복원 (`P4PuzzleScreen`) | 없음 | 세 번째 기록 및 D4 선택 확정 후 진입 |
| `puzzle/p4/result` | 복원 결과 (`P4ResultScreen`) | 없음 | P4 완료 저장 후 표시, 본문 열람 저장으로 D5 해금 |
| `recorder` | 녹음기 앱 목록 화면 (`RecorderListScreen`) | 없음 | 가상 OS 녹음기 (P2 연동), 번들 WAV 3개 재생 |
| `recorder_detail/{recordingId}` | 녹음 파일 상세/재생 화면 (`RecorderDetailScreen`) | `recordingId` (String) | 예: `rec_01` |
| `gallery` | 갤러리 앱 목록 화면 (`GalleryListScreen`) | 없음 | P3 연동. 선택적 사진 권한과 허용된 사진 최대 4장·샘플 보충 |
| `gallery_detail/{photoId}` | 사진 상세 화면 (`GalleryDetailScreen`) | `photoId` (String) | 예: `photo_01` |
| `task/location` | 위치 과제 화면 (`LocationTaskScreen`) | 없음 | 진입점은 홈 화면의 Maps 아이콘 (`HomeScreen`). 현재 계정의 저장이 준비·확정된 활성 회차에서 홈 화면이 RESUMED일 때만 진입하며 별도 퍼즐 해금 조건 없음. 아이콘 탭 자체는 위치 권한 요청이나 위치 조회를 시작하지 않음 |
| `task/weather` | 날씨 과제 화면 (`WeatherTaskScreen`) | 없음 | 진입점은 홈 날씨 카드이며, 화면 진입 시 보관한 `runId` 기준으로 판정 결과 전달 |
| `record_detail/{recordId}` | 해금 기록 상세 화면 | `recordId` (String) | 예: `CR-9092-B` |
| `final_choice` | 최종 선택 화면 (`FinalChoiceScreen`) | 없음 | 현재 계정과 활성 회차의 필수 진행이 확정된 경우 RESET / RELEASE / SEAL 선택 제공 |
| `final_operation` | 최종 기기 조작 안내 (`FinalOperationScreen`) | 없음 | 보관한 `FinalOperationRequest` 사용. RESET·RELEASE는 조치 시작 후 실제 센서 판정, SEAL은 전면 카메라 보유 기기에서 CameraX 및 ML Kit 기반 눈 감기(EyeSample) 판정 지원 |
| `ending_result/{runId}` | 엔딩 결과 (`EndingResultScreen`) | `runId` (String) | 현재 결과 회차와 일치하는 확정 `CompletedRun` 표시 |
| `ending_collection` | 엔딩 도감 (`EndingCollectionScreen`) | 없음 | 로비 또는 결과 화면에서 진입. 방향별 목록, 발견 수, `???` 잠금 카드 |
| `ending_detail/{endingId}` | 엔딩 상세 (`EndingDetailScreen`) | `endingId` (String, 예: `"CLEAN_SLATE"`) | 발견한 엔딩의 아트·서사와 읽기 전용 Replay Ending |
| `special_choice/leave_trace` | 흔적 남기기 특수 선택 전용 연출 화면 (`LeaveTraceScreen`) | 없음 | UNKNOWN 대화 내 날씨 신호 메시지 탭 시 진입 |
| `special_choice/agree_mutual_terms` | 상호 조건 합의 특수 선택 전용 연출 화면 (`AgreeMutualTermsScreen`) | 없음 | UNKNOWN 대화 내 위치/합의 메시지 탭 시 진입 |
| `special_choice/leave_external_evidence` | 외부 증거 남기기 특수 선택 전용 연출 화면 (`LeaveExternalEvidenceScreen`) | 없음 | UNKNOWN 대화 내 증거 메시지 탭 시 진입 |

- 세 `special_choice/*` 화면은 현재 계정의 활성 회차에서만 행동을 제출한다. 진입점은 UNKNOWN 대화의 선택별 강조색 메시지이며 메시지 탭·연출 완료·돌아가기는 `RunCommand.Special`을 실행하지 않는다.
- 각 화면은 7초 Lottie를 처음 한 번 재생하고, 계정 로컬 owner ID·run ID·SpecialChoice로 구분한 UI 방문 기록에 따라 재진입 시 생략한다. 방문 기록은 게임 저장·서버 백업·선행 조건으로 사용하지 않는다.
- 행동 확정은 기존 `AccountLocalSaves.submitSpecialChoice`의 일치하는 `Committed` 결과 또는 확정 저장 복원으로만 표시한다. 화면 회전에도 ViewModel이 원래 요청과 실패 재시도 상태를 유지하며, 저장 진행 중 화면·시스템 뒤로가기를 차단한다. 확정 취소 API는 추가하지 않는다.
- 정상 Lottie 로딩 중에는 행동 버튼을 표시하지 않는다. 연출 실패 또는 시스템 애니메이션 비활성 상태는 정적 최종 화면으로 대체하고 플레이어의 별도 행동 선택을 기다린다.

- 경로 생성 헬퍼는 `Routes.messagesDetail(conversationId)`, `recorderDetail(recordingId)`, `galleryDetail(photoId)`, `recordDetail(recordId)`, `endingResult(runId)`, `endingDetail(endingId)`다. 결과 헬퍼는 run ID를 URI 인코딩한다. 작전의 방향은 요청 객체에 있다.
- QR 스캔 경로는 현재 Navigation에 등록되지 않았다. P4는 `Routes.PUZZLE_P4`(`puzzle/p4`)로 등록되었고, `CR-9093-C` 기록 상세의 "Restore Voice Fragment" 버튼으로 진입한다. 접근 조건은 `WipAccessRules.canAccessP4(facts)`(세 번째 기록 열람 저장 및 D4 선택 확정)다. UNKNOWN 대화방에도 같은 진입 버튼을 제공한다. 위치 화면 진입점은 홈 화면 Maps 아이콘으로 확정되었으며, 저장이 준비·확정된 활성 회차에서 홈 화면이 RESUMED일 때 별도 퍼즐 해금 조건 없이 이동할 수 있다.

### 1.2 뒤로가기, 진입 목적 구분 및 게임 속 홈 이동 규칙 (Backstack & App Entry Rules)
- **메시지 앱 진입 목적 및 경로 구분**:
  - **게임 홈 메시지 앱 아이콘 탭**: 항상 메시지 대화 목록(`messages`)을 먼저 표출함. 이전에 열었던 대화가 있거나 읽지 않은 메시지가 있어도 목록 진입을 보장하며, 자동 대화 진입을 금지함.
  - **홈의 UNKNOWN 배너 탭**: UNKNOWN 대화 상세 화면(`messages?conversationId=UNKNOWN`)으로 직접 진입함.
- **읽음 처리 및 해금 이벤트 조건**:
  - 메시지 대화 목록 진입만으로는 개별 메시지 읽음 처리나 P1 해금 이벤트가 발생하지 않음.
  - UNKNOWN 대화 상세에서 본문이 실제 가시 영역에 배치되고 프레임을 지난 뒤 RESUMED 상태일 때 표시 확인을 요청한다. 읽음·P1 해금·후속 메시지 소비는 저장 확정 사실을 사용한다.
- **메시지 내비게이션 복귀 경로**:
  - 대화 상세 좌측 뒤로가기(`←`) → 대화 목록
  - 시스템 뒤로가기: 대화 상세 → 대화 목록 → 게임 속 홈 (`home`)
  - 대화 상세/목록 상단 홈 버튼(`⌂`) → 게임 속 홈 (`home`)으로 바로 복귀하며 백스택 정리 (`popBackStack(Routes.HOME, inclusive = false)`).
  - 알림 탭으로 대화 상세 직접 진입 후 뒤로가기(`←`) 시에도 동일하게 `대화 상세 → 대화 목록 → 홈` 복귀 경로 보장.
- **도입부 백스택 정리**: `intro` → `reset_error` → `tutorial` → `home` 진입 시 완료한 도입 화면을 제거한다. 첫 알림은 별도 경로가 아니라 홈 위 배너로 표시한다.
- **첫 알림 상태**: 홈이 RESUMED가 된 뒤 최초 1회 수신한다. 배너에서 뒤로가기 또는 Dismiss를 누르면 홈을 유지하고 배너만 닫는다. 닫기 및 메시지 앱 진입 후에는 홈 복귀로 알림을 반복하지 않는다. 읽지 않은 메시지는 배지로 남는다.
- **표시 상태와 저장 사실**: 배너 수신 시각과 닫힘은 회차별 UI 상태로 관리한다. 도입 읽음은 `RunFacts.introMessageRead`, 후속 메시지는 확정된 `pendingMessages`를 사용한다.
- **퍼즐 중단 및 예외 규칙 (`puzzle/*`)**:
  - 퍼즐, 진단, 최종 선택 화면에는 게임 속 홈 버튼을 적용하지 않음 (기존 퍼즐 중단/취소 계약 유지).
  - 퍼즐 화면 활성화 시 C군 센서 리스너가 등록되며, 중단/이탈 시 즉시 해제됨.
  - 뒤로가기 또는 [중단] 버튼 탭 시 C군에 `Aborted` 이벤트를 전달하고 진행 중인 유지 타이머를 초기화한 후 이전 화면(`home`)으로 복귀.
  - 퍼즐 재진입 시 이전 진행 유지 타이머는 초기화되며 해당 퍼즐의 1구간부터 다시 시작.
- **최종 선택 및 엔딩 화면 규칙 (`final_choice`, `final_operation`, `ending_*`)**:
  - **최종 선택 (`final_choice`)**: 현재 Ready 계정, 활성 회차, 저장 확정 상태 및 `FinalProgressRules.status == FinalProgressAccess.Available`을 확인한다. 방향 확정과 요청 생성은 12절을 따른다.
  - **조작 안내 (`final_operation`)**: 같은 요청의 실제 검증 성공만 완료 저장으로 연결한다. 현재 운영 진입의 observer는 미연결이며 화면은 판정 불가를 표시한다.
  - **엔딩 결과 (`ending_result/{runId}`)**: 해당 계정의 현재 완료 회차와 경로 ID가 일치할 때 확정 `CompletedRun`을 표시한다. 문단별 페이드인, Skip, 저장된 Trust·Control 점수, `View My Endings` / `Back to Lobby`를 사용한다. 통계 상태는 14절을 따른다. 시스템 뒤로가기는 로비로 이동한다.
  - **View My Endings 탭 시**: `ending_collection` 이동 후 해당 `ending_detail/{endingId}`를 차례로 열어 상세에서 뒤로가기 시 전체 도감으로 복귀하는 경로를 구성한다.
  - **엔딩 도감 (`ending_collection` / `ending_detail`)**: 발견한 엔딩만 상세 열람과 `Replay Ending` 연출 재생을 허용한다. 미발견 항목은 `???` 잠금 카드로 표시하며 상세 진입을 차단한다. 도감 열람과 연출 재상영은 진행 저장이나 완료 이력을 변경하지 않는다.

### 1.3 메시지 수신 시각 및 데이터 계약 (Message Arrival Timestamp)
- **수신 시각 기록**: 새 게임 내 메시지 수신 시 최초 수신 시각(`System.currentTimeMillis()`)을 기록하고, 대화 목록과 상세 화면에서 동일한 시각 데이터를 공유함.
- **영속성 데이터 계약 제안 (Group A 연동)**: 앱 재실행 시 수신 시각 영속 저장이 필요한 경우 A군의 story/save 데이터 클래스에 수신 타임스탬프 필드 추가를 요청함. (현재 B군 UI 단에서는 런타임 메모리 단에서 수신 시각 유지).

### 1.4 알림 탭 및 클릭 방지 (Notification & Debounce Rules)
- **알림 탭 시 진입 경로**: 앱 내 첫 알림은 `messages?conversationId=UNKNOWN`으로 이동한다. 홈은 백스택에 유지하며 별도 첫 알림 화면을 추가하지 않는다. 실제 시스템 알림 연동은 별도 작업이다.
- **연속 탭 중복 이동 방지 (Debounce)**:
  - 모든 버튼 및 터치 이벤트에 `SingleClick` Guard (500ms 쿨다운) 적용.
  - Navigation 수행 중 상태 플래그를 두어 백스택에 동일 Destination이 중복 생성되는 현상 차단.

### 1.5 로그인 및 로비 상태·콜백 계약 (Google Auth & Lobby Contract)
- **화면 역할 및 진입 연동**:
  - `title_sign_in` 및 `lobby`는 게임 안 가상 OS/홈 화면과 구분되는 게임 밖 진입 화면이다.
  - 로그인 성공 전에는 `title_sign_in`, 로그인 성공 후에는 `lobby`가 표출된다.
- **계정별 로컬 준비**: `AppContainer`는 `AccountLocalSaves`를 사용한다. 인증 세션에 해당하는 UID별 로컬 DataStore/Repository를 선택한다. 로비 저장 작업은 현재 `AccountSaveState.Ready` 객체, 세션, 초기화 상태와 작업에 해당하는 회차를 확인한다. 준비 중·동의 대기·오류는 별도 상태이며 인증 및 프로필 저장과 독립적이다.
- **New Game**: 현재 계정에 활성 저장이나 완료 회차가 있으면 사용자 확인을 거친다. 회차 ID와 요청을 확인하고 저장이 성공한 뒤 INTRO로 이동한다. 새 run ID로 현재 진행을 초기화하며 기존 완료 이력은 보존한다.
- **Continue**: 현재 계정의 확정 로컬 저장을 `restoreCommittedRun()`으로 검증한다. ViewModel은 튜토리얼 완료 여부로 HOME 또는 INTRO를 제공한다. 완료된 현재 회차의 Continue는 거절하며 새 플레이는 New Game에서 시작한다.
- **Sign Out**: 실제 세션은 인증 공급자/Firebase 로그아웃과 계정별 저장 문맥 정리를 거친다. 개발 로그인과 로그아웃은 `BuildConfig.DEBUG` 경로를 사용한다. 개발 로그아웃은 Firebase 세션을 바꾸지 않는다.
- **오류 처리**: 준비·검증 오류는 빈 저장으로 처리하지 않는다. 동일 Ready의 초기화 I/O 오류는 `select` 또는 `retryLocalSave(ready)`로 같은 Repository에서 다시 읽는다. 정상 Ready, 손상 및 충돌은 이 경로로 재초기화하지 않는다. `retryLocalSave` 호출부는 버튼을 표시한 Ready 객체를 그대로 전달한다.

#### TASK-B1-06 인증과 저장 접근 경계
- Google 로그인은 Credential Manager → Firebase Auth 경로를 사용한다. picker는 화면 수명에, 토큰 교환과 복원은 ViewModel 수명에 귀속된다. OAuth 설정이 부족한 실제 로그인의 실패는 인증 우회로 처리하지 않는다.
- Firebase UID와 `LocalRunOwner.id`는 별도다. 기존 비로그인 저장 이전에는 명시적 동의가 필요하다. UI는 받은 `AccountSaveState.ConsentRequired`를 전달하고 A군은 동의 요청 객체와 세션이 여전히 일치하는지 확인한다. 이전 세션의 요청과 기존 저장 충돌은 자동 적용하지 않는다.
- 계정별 저장의 확정 스냅샷은 실제 계정 세션에서 자동 서버 백업에 사용할 수 있다. 원격 경로는 `users/{uid}/game_saves/current`와 `users/{uid}/ending_history/{run}`이다. 백업은 요청 ID와 서버 버전을 확인하며 Continue는 항상 확정 로컬 저장을 읽는다. 실제 계정 로그인 및 기존 인증 세션 복구로 저장을 준비할 때 아래 복원을 시도한다. 백업 성공 저널의 존재만으로 서버 조회를 생략하지 않는다. 동일한 정상 Ready에 대한 중복 `select`는 기존 멱등성을 유지한다. [계정별 저장·백업 인수인계](account-save-handoff.md)
- 계정 저장을 `Ready`로 공개하기 전에 동일한 비익명 인증 UID로 서버 current와 이력을 읽는다. current가 조회 앞뒤에 바뀌면 재시도한다. 지원 v6/v7 문서의 UID·로컬 소유자·회차 참조·엔딩 재계산·필드 형태를 검증한 뒤 로컬 DataStore 한 트랜잭션에서 확정한다. 빈 신규 설치는 서버의 현재 회차와 이력을 복원한다. 이미 진행한 로컬 회차는 유지하며 완료 이력을 합친다. 같은 run ID의 동일 완료는 중복 제거하고, 다른 내용 또는 서로 다른 활성 회차는 `Conflict`로 처리해 양쪽 원본을 보존한다. 기기 간 활성 회차 선택·덮어쓰기는 후속 정책이다.
- v7 영구 조건은 두 스냅샷의 확인된 근거를 합친다. 완료된 `RunFacts`는 그대로 보존한다. 새 로컬 소유자 ID는 유지하고 백업 저널에 서버의 `local_owner_id`, `source_id`, `server_version`, 로컬/서버 revision 차이를 기록한다. 이전 서버 이력은 이미 확인된 것으로 취급하고 다음 백업은 기존 서버 계보에 누락된 이력과 current를 원자적으로 커밋한다. 이미 확인한 동일 source·wire owner에서는 마지막 서버 백업보다 앞선 로컬 활성 회차를 유지하면서 완료 이력을 병합한다. 다른 계보 간 활성 회차 충돌 보호는 그대로 유지한다. 서버 버전의 후퇴 또는 확인된 서버 current의 삭제는 Conflict로 보존한다.
- 로비는 최대 15초의 복원 시도 중 `AccountSaveState.Preparing`과 기존 Loading UI를 사용한다. 일시적 네트워크 실패·시간 초과 시 기존 백업 확인 저널 또는 진행 사실(revision > 0 / 완료 이력)이 있는 정상 로컬 저장은 `Ready(recoveryPending = true)`로 플레이를 허용한다. 이 Ready에서는 자동·직접 서버 백업을 차단한다. 다음 `select`, 재로그인 또는 앱 재시작에서 서버 조회를 재시도한다. 미확인 신규 설치의 네트워크 실패 및 형식·권한·참조 검증 실패는 `Error`로 표시하고 기존 저장 확인 Retry에서 `viewModel.prepareLocalSave(saveState)`를 호출한다. `Conflict`에서는 자동 선택이나 삭제를 수행하지 않는다. 인증 계정과 선택 세대가 바뀌면 늦은 결과를 버린다. 복원이 확정되기 전 자동 백업을 시작하지 않는다. 인증 UI에서 직접 로그인과 자동 세션 복구를 구분하거나 별도의 백그라운드 복원/재시도 UI를 추가하는 변경은 포함하지 않는다.

#### TASK-B1-07 사용자 문서
- 경로: `users/{Firebase UID}`. `user_id: String`은 문서 ID와 인증 UID에 일치하고 `display_name: String`은 선택 값이다. `permanent_facts: Map`은 후속 기능의 선택 필드로 예약하며 이번 클라이언트는 생성·수정하지 않는다. 이메일·토큰·게임 진행은 업로드하지 않는다.
- 실제 Google 인증 성공 및 Firebase 기존 세션 복원 시 프로필을 merge 저장한다. 표시 이름이 없으면 필드를 생략해 기존 이름을 보존한다. 개발 로그인은 업로드하지 않는다.
- 로그인 성공은 DB 저장 완료와 별개다. 로비는 Idle / Saving / Saved / Unconfirmed 상태를 표시한다. 서버 쓰기 Task 완료를 확인한 경우에만 Saved가 된다. 15초 내 확인하지 못하거나 오류가 나면 로그인은 유지하고 재시도한다. SDK에 대기 중인 쓰기는 타임아웃 이후에도 해당 사용자 문서에 도착할 수 있다.
- 로그아웃·계정 변경 시 이전 프로필 상태 관찰을 취소하고 세대 번호로 늦은 결과를 무시한다. 진행 중 재시도는 중복 전송하지 않는다. 인증 요청과 프로필 저장은 ViewModel에 귀속되어 화면 재생성으로 새 요청이 생기지 않는다.
- 프로필 저장 자체는 게임 저장 귀속을 확정하거나 게임 이력을 쓰지 않는다. 자동 백업의 하위 경로는 1.5절의 별도 저장 경계를 따른다.
- `firestore.rules`에서 프로필과 백업은 소유자에게만 제공한다. 공개 프로필 조회는 후속 범위다. 로그인 사용자의 집계 단건 조회는 14절을 따른다.
- 사용자 준비: 같은 Firebase 프로젝트에서 Cloud Firestore 데이터베이스를 생성한다. 콘솔 Rules에 저장소의 `firestore.rules`를 적용한 뒤 실제 Google 로그인한다. `users` 컬렉션은 첫 성공 쓰기에서 자동 생성되므로 수동으로 사용자 행을 추가하지 않는다. 기존 규칙이 있다면 영향을 검토하고 통합한다.
- 로컬 규칙 검증: `firebase emulators:exec --only auth,firestore --project demo-containment-users "node scripts/test-user-profile-rules.mjs"`. 테스트는 localhost의 demo 프로젝트만 허용하며 실제 프로젝트에 배포하거나 데이터를 쓰지 않는다. 실제 서버 게시·실기기 검증은 별도다.

## 2. 게임 이벤트 (A2-01, 담당 A) — WIP 연결 제안
**B·C군 리뷰 전인 제안 상태. 콘텐츠 ID와 열람 기준은 임시 연결안이며 확정 규약이 아니다.**

### 대상과 ID
- 범위: 튜토리얼 완료 → P1 성공 → 첫 기록 열람 → UNKNOWN 메시지 해금.
- 코드 위치: `com.example.containment.story`.
- `PuzzleId.P1_TILT`: P1 기울기 퍼즐.
- `RecordId.FIRST_WORKSHOP_RECORD`: 작업실 사진과 짧은 메모를 묶은 하나의 기록. 개별 사진·메모 ID나 실제 자산을 정의하지 않는다.
- `MessageId.FIRST_UNKNOWN_MESSAGE`: 첫 UNKNOWN 메시지. 본문은 이번 작업에서 정의하지 않는다.

### 이벤트 입력 제안
| 전달 | 타입 | 의미 |
| --- | --- | --- |
| C → A2 | `ProgressEvent.TutorialCompleted` | 흔들기 판정 완료. C군에서 1회 전달 제안 |
| C → A2 | `ProgressEvent.PuzzleSucceeded(puzzleId)` | 퍼즐 성공 확정. 현재 P1만 대상, 퍼즐당 1회 전달 제안 |
| B/A1 → A2 | `ProgressEvent.RecordViewed(recordId)` | 상세 화면의 [확인 완료]를 누른 시점에 전달하는 안 |

단순 상세 진입·뒤로가기·애니메이션 종료는 기록 열람 완료로 취급하지 않는 안이다.
C군 판정 상태 값이나 애니메이션 종료로 진행을 변경하지 않는다.

### 상태와 접근 조건
`ProgressState`는 `tutorialCompleted`, `p1Completed`, `firstRecordViewed`의 불변 Boolean 사실을 담으며 초기값은 모두 false다.
`WipAccessRules`는 상태를 변경하지 않고 다음 접근 가능 여부만 계산한다.
- P1 접근: 튜토리얼 완료.
- 첫 기록 접근: 튜토리얼 완료 AND P1 성공.
- 첫 UNKNOWN 메시지 접근(해금): 튜토리얼 완료 AND P1 성공 AND 첫 기록 열람 완료.
- 앞선 사실이 빠진 수동 구성 상태에서도 모든 선행 조건을 확인한다.
- 완료한 콘텐츠의 접근 권한은 유지한다. 재도전·화면 이동 정책을 정하는 것은 아니다.
- 메시지 해금은 계산 결과이며 메시지 발송·읽음·알림 표시를 의미하지 않는다.

A2-01의 타입·순수 접근 계산을 A2-02의 메모리 내 이벤트 처리에서 재사용한다.
P2 이후 퍼즐, QR, 실제 Android 알림, 최종 선택·엔딩은 이번 WIP 모델 범위에서 제외한다.

### A2-02 Store 연결 제안 — B·C군 리뷰 전
- 모든 이벤트 생산자(C, B/A1)와 B의 관찰·표시 담당은 **같은 `ProgressStore` 인스턴스**를 공유한다. 화면마다 새 Store를 만들면 진행이 분리된다. 앱 범위의 인스턴스 생성·주입은 후속 통합 작업이다.
- `dispatch(event): ProgressEventResult`가 유일한 진행 이벤트 진입점이다. `Applied`는 신규 반영, `IgnoredDuplicate`는 이미 반영한 사건, `Rejected(missingPrerequisite)`는 선행 조건 불충족이다.
- 선행 조건은 튜토리얼 → P1 → 기록 확인 순서다. 거절한 이벤트는 보관·자동 재생하지 않는다. 조건을 충족한 뒤 새로 전달해야 한다.
- `state: StateFlow<ProgressSnapshot>`는 읽기 전용이다. `snapshot.progress`는 기존 `ProgressState`, `snapshot.pendingMessages`는 외부 수정 불가능한 메시지 ID 목록이다.
- 조건 확인·진행 변경·최초 기록 확인의 대기열 추가를 원자적 비교·교체(CAS)로 함께 확정한다. 동시 중복 입력에서도 한 번만 반영한다. 별도 Store 잠금, UI 콜백, I/O는 없다.
- 첫 기록의 최초 확인만 `FIRST_UNKNOWN_MESSAGE` 표시 요청을 추가한다. 메시지 해금은 계속 `WipAccessRules.canAccessMessage(snapshot.progress, messageId)`로 계산한다.
- **메시지 표시 담당은 한 곳**이어야 한다. 다른 화면은 상태만 관찰하고 표시 요청을 별도로 소비하지 않는다.
- 표시 담당은 대기열의 첫 ID를 표시한 뒤 `acknowledgeMessage(id)`를 호출한다. 일치하는 첫 항목을 제거하면 true, 빈 대기열·불일치이면 false다. 진행 사실·해금은 유지하며, 중복 기록 이벤트로 재등록하지 않는다.
- StateFlow는 현재 상태 관찰용이며 빠른 변경의 모든 중간 상태 전달을 보장하지 않는다. 표시 요청은 확인 응답 전까지 상태 안에 남는다. 관찰 중단만으로 요청을 삭제하지 않는다.
- 보장 범위는 같은 메모리 내 Store의 수명이다. **앱 종료 후 복구는 A3 범위**이며 이번에는 저장하지 않는다. 프로세스 종료를 넘는 표시 1회 보장도 이번 범위가 아니다. 센서 유지 타이머는 저장 모델에 포함하지 않는다.

아래는 인터페이스 사용 예시이며 실제 UI·센서 연결 코드는 이번 변경에 포함하지 않는다.
```kotlin
// C: use the shared instance after confirmed judgment events.
store.dispatch(ProgressEvent.TutorialCompleted)
store.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))

// B/A1: only when the proposed detail completion button is confirmed.
store.dispatch(ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))

// B: collect from a lifecycle-managed scope; only one presenter handles the queue.
store.state.collect { snapshot ->
    val canOpenRecord = WipAccessRules.canAccessRecord(
        snapshot.progress, RecordId.FIRST_WORKSHOP_RECORD,
    )
    // Render progress/access here. The single presenter displays the queue head.
}
```
표시 완료 콜백 등 별도 진입점에서 아래 확인 응답을 호출한다. collect 종료 후에 실행하는 코드가 아니다.
```kotlin
store.acknowledgeMessage(MessageId.FIRST_UNKNOWN_MESSAGE)
```
UI는 진행 사실을 직접 변경하지 않는다. C군 판정 상태 값·애니메이션 종료는 성공 이벤트를 대체하지 않는다.

### A3-01/A3-02 로컬 저장 연결 규약 — B·C군 공유
아래 타입 키 설명은 운영 v1의 이력이다. 이번 회차 통합의 활성 저장·실패·새 게임 정책은 8절을 따른다.
- **단일 저장 파일 및 타비의 타입 키 저장**:
  - 저장소 파일(`progress_data`)에 대해 앱 내 단일 `ProgressRepository` 인스턴스를 공유한다.
  - 정규식 JSON 파싱을 제거하고 Preferences DataStore의 타입 키(`schema_version`, `tutorial_completed`, `p1_completed`, `first_record_viewed`, `pending_messages`)를 사용한다.
  - 메시지 대기열은 콤마(`,`) 구분 문자열로 순서를 보존하며, 여러 키는 단일 `dataStore.edit` 블록에서 원자적으로 갱신한다.
- **초기 복원 대기 (Ready Barrier)**:
  - B군 UI 및 C군 센서는 `repository.initializationState`가 `InitializationState.Ready` 또는 `InitializationState.RecoveredFromCorruption`이 되기 전에는 퍼즐 조작 및 이벤트 발송(`dispatch`)을 시작해서는 안 된다.
  - 준비 전 `dispatch` 호출 시 `ProgressEventResult.Rejected(Prerequisite.NOT_INITIALIZED)`를 반환하며, 이는 유실 방지가 아닌 호출자 상태 미준수 거부이다.
- **미배포 WIP 구형 JSON 형식 감지 및 복구**:
  - 미배포 WIP 단계의 구형 JSON 키(`progress_data`) 감지 시 `LegacyDataFormatException`을 발생시켜 `InitializationState.Error` 상태로 진입하며 원본을 자동 덮어쓰지 않는다.
  - 회차 통합 이후 `resetNewGame()`은 오류 상태에서 거절한다. 구형 키·알 수 없는 데이터의 삭제 복구 경로는 제공하지 않는다.
- **저장 상태 관찰 및 실패 처리**:
  - `repository.saveStatus` (`Idle`, `Saving`, `Saved`, `SaveFailed`) 상태를 읽기 전용으로 제공한다.
  - 저장 실패(`SaveFailed`) 시 UI/앱은 `repository.retryLastSave()`를 호출하여 최신 진행 상태 저장을 재시도할 수 있다 (자동 무한 재시도 금지).
- **새 게임 초기화 (New Game)**:
  - B군 새 게임 기능은 `repository.resetNewGame()`을 호출한다. 디스크 및 메모리를 순차 원자적으로 초기화하며 결과(`ProgressResetResult.Success` / `DiskFailed`)를 반환한다.
- **메시지 확인 및 제한 사항**:
  - `acknowledgeMessage`는 메시지가 UI 화면에 실제 표시 완료된 직후 호출해야 한다.
  - 표시 직후 디스크 저장이 완료되기 전 프로세스가 강제 종료된 경우 재실행 시 메시지가 재표시될 수 있다 (앱 프로세스 종료를 넘어서는 대기열의 완벽한 1회 표시 보장은 제공하지 않으며, 누락 방지를 우선한다).

## 3. 센서 입력 형식 (C1 → C2·C3, 담당 C)
샘플 하나가 담는 값:
- 시각: 단조 증가 밀리초
- 자세: 좌우 기울기(도), 화면 평면 회전각(도, 세움 상태에서만 유효), 뒤집힘 여부
- 움직임: 선형 가속도 크기(m/s²)
- 유효 상태: 정상 / 센서 미지원 / 기준 자세 이탈 / 재시작 직후(이전 타이머 폐기 신호)

### 3.1 최종 조작 입력 (TASK-C3-04, 담당 C)
- `resetGestureJudge()`와 `releaseGestureJudge()`는 기존 `judge.SensorSample`을 받는다. `validity == OK`인 샘플만 목표 조건을 충족할 수 있다. `RESTARTED` 등 다른 유효 상태는 진행 중 유지 타이머를 초기화한다.
- RESET은 `faceDown == true`를 사용한다. 현재 센서 구현의 기준은 `SensorConfig.FACE_DOWN_THRESHOLD_MS2 == -5.0f`로, 정지 중 중력 기준 수평에서 약 59° 이내다. 이전 약 35° 조건을 대신하는 현재 구현값이며 실기기 검증은 남아 있다.
- RELEASE는 `faceDown == false`, `rotationDeg != null`, 회전각 `[80°, 100°]`를 요구한다. 센서 계층은 화면이 수직에서 40°를 넘게 기울면 `rotationDeg = null`을 전달한다. 시계 방향이 양수인지는 실기기에서 확인한다.
- `sealGestureJudge()`는 `judge.EyeSample(timestampMs, faceDetected, leftEyeOpenProb, rightEyeOpenProb)`을 받는다. `timestampMs`는 센서와 같은 단조 증가 밀리초이며 눈 뜸 확률은 `[0, 1]` 또는 판정 불가 시 `null`이다. 얼굴이 있고 양쪽 확률이 모두 존재하며 각각 `<= 0.2f`이면 목표 조건을 충족한다. 얼굴 없음·한쪽 확률 누락·눈 뜸은 유지 타이머를 초기화한다.
- `EyeSample`은 카메라/얼굴 인식 생산자가 제공할 입력 형식이다. PR #68에서 CameraX (`FrontCameraEyeInput`)와 ML Kit (`MlKitEyeAnalyzer`, `DetectedFace`, `EyeSampleMapper`)를 통해 전면 카메라 보유 기기(`FEATURE_CAMERA_FRONT`)에서 실제 눈 뜸 확률을 수집·판정하도록 연동되었다. 선택 저장 전에 카메라 권한(`Manifest.permission.CAMERA`)을 요청하며, 호출부는 일시정지·이탈 시 `reset()`하고 복귀 후 새 `start(startTimeMs)`를 호출하여 이전 유지 시간을 폐기해야 한다. 카메라 재시작에는 `RESTARTED` 필드가 없으므로 호출부의 reset/start가 필요하며, 실기기 눈 인식 및 권한 수명주기 검증은 미검증이다.

## 4. 판정 상태 형식 (C → B2·A2, 담당 C)
B2가 화면에 그리는 상태:
- 상태: 대기 / 진행 / 목표 이탈 / 유지 중 / 성공 / 중단 / 미지원
- 현재 단계와 전체 단계 수 (예: P1 2/3, P3 링 1/3)
- 진행률 0~1 (P2 게이지, 유지 시간 진행)
- 힌트: 없음 / 방향(왼쪽·오른쪽) — 무진전 조건 충족 시
- 경고: 없음 / 과도한 흔들기 / 기기를 세워 주세요
A2가 받는 것: 2절의 성공 이벤트만. 상태 값으로 진행을 바꾸지 않는다.
애니메이션 종료는 어떤 이벤트도 만들지 않는다.

### 4.1 최종 조작 판정 결과 (TASK-C3-04)
- `FinalGestureJudge<T>.start(startTimeMs)`는 새 조작을 시작하고 타이머와 완료 이력을 초기화한다. 시작 전에는 `NOT_STARTED`이며 입력을 무시한다. 시작 시각보다 오래되거나 마지막 처리 시각보다 오래된 샘플도 진행에 반영하지 않는다.
- `update(input)`은 불변 `FinalGestureState(status, progress, heldTicks, completedEvent)`를 반환한다. 상태는 `NOT_STARTED / WAITING / HOLDING / COMPLETED`, 진행률은 `[0, 1]`, `heldTicks`는 현재 연속 유지 시간의 1000ms 단위 누적 수다. tick 이벤트 스트림이 아니므로 후속 피드백 담당은 증가분만 처리한다.
- 목표 조건을 연속 3000ms 이상 유지한 첫 update만 `completedEvent == true`다. 완료 후 모든 입력은 오래된 입력을 포함해 `COMPLETED`, 진행률 1, `completedEvent == false`를 반환한다. 새 `start` 전에는 완료 이벤트가 다시 발생하지 않는다. 목표 이탈은 완료 전에만 타이머를 초기화한다. `reset()`은 `NOT_STARTED`로 돌아간다.
- C군 판정기는 동기식 반환 API다. B군 `FinalOperationInputStateHolder`가 RESET·RELEASE의 결과를 StateFlow로 표시하며, 실제 진동과 SEAL 카메라 생산자는 후속 작업이다. 진행률이나 `status == COMPLETED`를 저장 성공 사건으로 사용하지 않는다. 최초 완료 이벤트만 같은 `FinalOperationRequest`의 `FinalOperationObserver`에 전달하고, 저장·재시도는 12절의 기존 계약을 따른다.

## 5. 피드백 요청 (담당 미정)
- 진동 패턴: 근접 강화(P3), 정렬 단진동, 뒤집기 진행 1초 간격, 완료 장진동, 오분류
- 소리: 정렬 클릭음, 확정음
- 진동 미지원 시 화면 표시로 대체 (B2)

## 6. 채팅·엔딩 모델 / Task ID 미정
이번 사용자 승인 범위는 A군 `story/`의 순수 모델이다. B·C·외부 기능의 연결 계약은 후속 리뷰가 필요하며 기존 화면/센서/저장 규약을 변경하지 않는다. 실제 대사는 정의하지 않는다.

### 일반 선택과 책임
- `DialogueId.D1..D5`, `ChoiceId.A/B/C`를 사용한다. 기존 `MessageId.FIRST_UNKNOWN_MESSAGE`와 자동 대응하지 않는다.
- 도입 메시지는 신규 핵심 대화와 별개로 남긴다. 다만 651b86e의 기존 Store/Navigation은 FIRST_UNKNOWN_MESSAGE를 기록 확인 후 대기열에도 사용한다. 이 명명/역할 차이는 후속 메시지 계약에서 해결하며 이번에는 ID·해금 순서·기존 코드를 바꾸지 않는다.
- `ChatChoiceRecord.confirm`은 이미 해금된 대화의 최초 확정만 처리한다. Applied는 새 불변 record, IgnoredDuplicate는 같은 선택, Rejected(ALREADY_CONFIRMED)는 변경 요청이다. 입력 원본과 공개 컬렉션 모두 확정 기록을 변경하지 못한다.
- 퍼즐별 해금 검사, 회차 ID와 요청의 귀속, 이벤트 직렬화, 확정 상태 채택·저장·관찰은 후속 통합 책임이다. UI용 최종 진입점이나 새 StateFlow 저장소를 구현한 것이 아니다.
- 점수는 기록에서 계산하며 외부 점수를 판정 입력으로 받지 않는다. ChatScoreRules.VERSION=1, HIGH_SCORE=7.

| 대화 | A (신뢰, 통제) | B | C |
| --- | --- | --- | --- |
| D1 | (1,2) | (2,0) | (0,2) |
| D2 | (1,2) | (2,0) | (0,2) |
| D3 | (2,2) | (2,0) | (0,2) |
| D4 | (1,2) | (2,0) | (0,2) |
| D5 | (2,2) | (2,0) | (0,2) |

전부 A=(7,10), B=(10,0), C=(0,10). 각 축 범위는 0~10. 통제는 짝수만 도달하므로 실제 고득점 통제는 8/10이다. 두 축은 독립이며 퍼즐 시간·실패 횟수·특별 선택은 기본 점수에 가산하지 않는다.

### 특별 선택과 조건 입력
- `RunStartHistory`: 회차 시작 전에 발견한 엔딩 집합을 한 번 캡처해 방어적으로 복사한다. 현재 계정의 발견 집합이나 이번 회차 엔딩으로 교체하지 않는다. 실제 캡처 시점 보장은 후속 회차 저장 계층 책임이다.
- `AccountEndingConditions`: 현재 계정의 영구 날씨 단서, 타인 기록 연결 여부.
- `EndingConditions.locationTaskCompletedThisRun`: 이번 회차 위치 과제 완료 사실.
- `confirmSpecial`은 다음 모든 선행 조건이 있을 때만 적용한다. 같은 선택은 중복 처리한다. 조건 없는 요청은 SPECIAL_PREREQUISITES 거절이다.
  - LEAVE_TRACE(흔적을 남긴다): 시작 전 Clean Slate 발견 + 계정 날씨 단서.
  - AGREE_MUTUAL_TERMS(상호 조건에 합의한다): 신뢰·통제 모두 7 이상 + 이번 회차 위치 과제 완료.
  - LEAVE_EXTERNAL_EVIDENCE(외부에 증거를 남긴다): 신뢰·통제 모두 7 이상 + 계정 타인 기록 연결 조건.
- 특별 선택은 각각 독립적인 사실이며 서로 배타적이라는 규칙은 추가하지 않는다. 다른 최종 선택 그룹의 특별 선택은 그 그룹 판정에 영향을 주지 않는다.
- 복원용 생성자로 들어온 특별 기록도 판정 시 선행 조건을 재검사한다. 근거가 없어진/모순된 기록은 INVALID_SPECIAL_CHOICE로 거절하며 조용히 기본 엔딩으로 낮추지 않는다. 따라서 후속 저장 모델은 조건 근거도 함께 보존해야 한다.

### 판정 준비 및 결과
- `EndingInput`: 불변 record, conditions, requiredProgressCompleted, finalChoice, finalOperationCompleted.
- 필수 진행 완료와 최종 조작 완료는 확인된 사건으로 호출자가 제공한다. 센서값·화면·애니메이션으로 추측하지 않는다.
- D1~D5 모두 선택, 필수 진행 완료, 최종 선택 존재, 최종 조작 완료가 모두 필요하다.
- 모순(선택 없이 조작 완료, 특별 선택 근거 불충족)을 먼저 검사하고, 준비 조건을 검사한다. 첫 거절 사유를 반환하며 Rejected에는 엔딩이 없다.
- `FinalChoice.RESET/RELEASE/SEAL`=초기화/해방/격리. `EndingRules.VERSION=1`. 준비된 입력에는 Determined(ending, score, scoreRulesVersion, endingRulesVersion)를 반환한다.

| 그룹 | 히든(우선) | 조건부 | 기본 |
| --- | --- | --- | --- |
| RESET | Residual Signal: 시작 전 Clean Slate + 날씨 단서 + LEAVE_TRACE | Last Words: 신뢰≥7 | Clean Slate |
| RELEASE | Mutual Agreement: 두 축≥7 + 이번 회차 위치 + AGREE_MUTUAL_TERMS | Open Door: 통제≥7 | Takeover |
| SEAL | Broken Protocol: 두 축≥7 + 타인 기록 연결 + LEAVE_EXTERNAL_EVIDENCE | The Witness: 신뢰≥7 | Sealed Archive |

- 물리 조작 판정기는 이번 범위가 아니다. DEC-05의 뒤집기/회전 유지 규칙을 제거·변경하지 않는다. 격리의 실제 확정 조작은 미정이다.
- 기존 최종 선택 두 방향/두 엔딩 문서는 과거 설계로 보존한다. 위 세 방향/아홉 엔딩은 이번 순수 이야기 모델의 기준이며 실제 화면·경로 반영은 미완료다.

### 통합·저장 후속
- 40a461c에서 앱 공용 Repository, 초기 복원 대기, 튜토리얼/P1/기록 이벤트 연결이 추가됐다. 앞선 로컬 7920380 기준의 미연결 보고를 정정한다. 새 모델을 그 경로에 연결하는 작업과 실제 저장·복원 검증은 후속이다.
- 도입 메시지 및 D1~D5 해금 순서, 튜토리얼 센서 연결의 실기기 검증, 최종 조작 연결을 확정해야 한다.
- 신규 회차 ID, 시작 당시 발견 이력, 선택·조건 근거·최종 확정, 완료 이력, 계정 누적은 후속 저장 설계다. 새 게임은 현재 회차만 초기화하고 이력·계정은 보존해야 한다.
- 동일 runId 완료 재시도로 횟수가 증가하지 않도록 고유 완료 이력/원자적 갱신을 설계한다. v1 WIP 저장 사실·대기열을 보존하는 마이그레이션을 먼저 정하고, 과거 선택·엔딩은 생성하지 않는다. 이번 모델 규칙 버전 1은 저장 schema_version과 별개다.
- 도감·공유·Google 로그인/Firebase Authentication·외부 조건 연결은 별도 담당과 합의한다. A는 검증된 날씨/타인 연결 계정 사실과 회차 귀속 위치 완료를 받으며, UI가 임의 점수나 QR 원문만으로 조건을 확정하지 않는다.
- 당시 후속 사항 중 계정 귀속과 계정 전환은 현재 1.5절을 따른다. 공개 프로필과 기기 간 이어하기는 후속 범위다.
- RecoveredFromCorruption 복구 경로 부재는 기존 별도 이슈이며 이번 모델에서 수정하지 않는다.

## 7. 회차 저장 준비 모델 / Task ID 미정
이 절은 PR #20 준비 단계의 이력이다. 활성화된 통합 형식과 명령 계약은 8절을 따른다.
- PR #19 (https://github.com/Junseop1228/containment/pull/19), 6913957에 의존한다. 6절의 ChatChoices/EndingRules를 그대로 재사용한다.
- 준비 단계만 구현: 도메인 ↔ 저장 DTO ↔ ByteArray, 순수 v1 후보 변환. 운영 Repository/Storage/ProgressData의 읽기·쓰기·새 게임 및 실제 DataStore 파일은 변경하지 않는다. 앱은 계속 기존 schema_version=1 경로로 동작한다.

### 도메인과 소유 범위
- `LocalRunOwner.id`는 명시적인 로컬 소유자다. 나중에 호출자가 한 번 생성·보존하고 전달할 값이며, 변환기/복원기가 생성하지 않는다. 인증 계정 식별자로 해석하거나 로그인 시 자동 이전하지 않는다.
- `RunFacts`에는 runId, WIP `ProgressSnapshot` 하나, 불변 ChatChoiceRecord, 고정 RunStartHistory, RunEvidence, 최종 선택, 배점·판정 규칙 버전을 둔다. 별도의 튜토리얼/P1 복제 필드는 도메인에 두지 않는다.
- `RunEvidence`는 그 회차 판단에 사용한 날씨·타인 연결·위치·필수 진행·최종 조작 완료 근거다. 현재 계정 원장이나 외부 API 검증을 구현한 것이 아니다. 이 사실의 출처/회차 귀속 확인은 후속 통합 책임이다.
- 필수 진행 전체 완료는 WIP의 기록 확인 완료도 필요하다. WIP 완료만으로 후반 필수 진행 전체 완료를 추론하지 않는다. 센서 타이머는 저장하지 않는다.
- `CurrentRun.Active`는 진행 중 사실을 보유하고, `CurrentRun.Completed(runId)`는 completedRuns의 원본 결과만 참조한다. CompletedRun에 당시 사실/선택 요약·점수·엔딩·버전(사실에 포함)·완료 시각을 보존한다. 현재 완료 회차의 별도 선택/결과 복제본은 없다.
- 진행 중 포기 시 새 runId의 Active로 교체하며 완료 이력을 만들지 않는 정책이다. 완료 이력은 새 회차에서도 보존한다. 같은 runId의 이력 중복, 진행 중 ID와 완료 이력 ID 중복, 없는 완료 참조는 거절한다. 새 게임 명령과 기존 ID 대비 새 ID 검사·이력 보존 트랜잭션은 후속이다.
- 시작 발견 이력은 사본이며 이후 원본 변경에 영향받지 않는다. 실제 시작 전에 캡처했는지는 저장 바이트만으로 증명할 수 없고 후속 회차 생성 계층이 보장해야 한다.

### 저장 표현과 엄격한 복원
- 새 라이브러리 없이 java.io DataInputStream/DataOutputStream을 사용한다. Java 객체 직렬화, 정규식 JSON, 임의 구분자 조립은 사용하지 않는다. 도메인은 코덱/DTO를 참조하지 않는다.
- 후보 스키마는 RunProgressData.SCHEMA_VERSION=2. 기존 ProgressData.SCHEMA_VERSION=1이나 실제 파일을 올려 쓰지 않는다. 배점/판정 지원 버전은 각각 1이며 서로 별개의 버전이다.
- 바이너리 순서: magic(0x4354524E), 스키마 int, localOwnerId, 현재 종류 flag, Active 사실 또는 완료 참조, 완료 목록. int/long은 DataStream의 big-endian 형식, Boolean은 0/1, 문자열은 writeUTF/readUTF의 길이 포함 modified UTF-8, 목록은 int 개수 + 항목이다.
- 사실 순서: runId; WIP Boolean 3개; 순서 있는 메시지 목록; (대화,선택) 목록; 특별 선택 목록; 시작 발견 목록; weather/otherRecord/location/requiredProgress/finalOperation Boolean 5개; 최종 선택 존재 flag와 ID; 배점/판정 버전 int 2개.
- 완료 항목은 사실 + 당시 신뢰/통제 int + 엔딩 ID + 완료 시각 long(ms)이다. 완료 시각은 호출자 값이며 음수를 거절한다. clock/UUID/파일 접근 없음.
- 후보 형식 한도: 전체 1 MiB, 목록당 1,000개, 문자열 256자, 소유자/runId는 공백만인 값 금지·최대 128자. 초과·잘림·여분 바이트·잘못된 magic/Boolean은 명시적 오류다. 이 한도와 장기 이력 보관 방식은 실제 통합 전에 검토한다.
- DTO는 원시 항목을 List로 유지한다. 같은 대화의 동일/상충 중복, 특별/발견/메시지/완료 ID 중복을 Map/Set 전환 전에 거절한다. 알 수 없는 대화·선택·특별·메시지·엔딩·최종 선택 ID를 삭제하지 않는다.
- `RunProgressMapping.restore/store`와 Codec 경계에서 검증한다. 도메인 생성자 자체는 검증 팩터리가 아니므로 외부 복원은 반드시 매핑 경계를 사용한다.
- WIP 선후 관계, 기록 완료 없는 메시지 요청, 특별 선택 근거, 참조·완료 결과를 검사한다. 완료는 현재 지원 규칙으로 재계산한 점수·엔딩과 일치해야 한다. 조작 완료는 이력 확정과 함께 저장할 대상으로 Active에서는 거절한다.
- `InvalidRunDataException.reason`으로 UNSUPPORTED_SCHEMA/UNSUPPORTED_RULES/INVALID_ID/DUPLICATE_ENTRY/INVALID_PROGRESS/INVALID_SPECIAL/INVALID_REFERENCE/INVALID_COMPLETION/MALFORMED_FORMAT을 구분한다.
- 미래/지원하지 않는 과거 버전은 현재 규칙으로 해석하지 않는다. 일반화된 과거 규칙 실행기 없음. 코덱은 원본 바이트를 변경하거나 복구 저장하지 않는다.

### v1 후보 변환
- `RunProgressMapping.fromV1(data, runId, localOwnerId)`는 schema 1만 받는다. 원래 튜토리얼/P1/기록 사실과 메시지 순서를 보존한다.
- 기존 v1의 느슨한 메시지 필터링·중복 제거를 재사용하지 않는다. 알 수 없는 메시지, 중복, 모순은 명시적으로 거절하며 정리한 결과로 바꾸지 않는다. 현재 알려진 MessageId는 한 종류여서 유효 큐 테스트는 빈 큐/단일 항목이다.
- 신규 선택·특별 조건·위치·날씨/타인 연결·최종 선택·엔딩·완료 이력을 만들지 않는다. 시작 이력은 빈 로컬 이력이며 실제 계정 전체 이력이 아니다. 시간/ID 임의 생성 없이 제공 ID를 사용한다.
- 반환값은 검증된 후보 모델이다. 파일 읽기/덮어쓰기·실제 마이그레이션 실행·스키마 승격은 없다.

### 실제 저장 통합에서 필요한 작업
- 같은 공용 Repository의 기존 진행과 회차 상태를 하나의 저장 트랜잭션으로 통합한다. 기존 v1 저장과 신규 회차 저장이 같은 사실을 각각 수정하는 병렬 경로를 만들지 않는다.
- ByteArray를 실제 DataStore에 담을 어댑터/저장 포맷, 파일/키 정책과 마이그레이션 활성화는 후속이다. 준비 모델만 추가된 현재는 어떤 어댑터도 호출하지 않는다.
- 완료 저장과 새 회차 시작의 원자성, 중복 재시도·회차 ID 일치·응답 유실, 저장 실패 후 메모리/디스크 일관성을 구현·검증해야 한다. 이번 단위 테스트가 이 동작을 검증한 것은 아니다.
- 계정 담당자는 검증된 조건 스냅샷을 제공하며 A는 로컬 원장과 회차 근거를 구분한다. 로컬 기록을 실제 계정에 귀속시키는 인증/이전/동기화는 별도 합의가 필요하다.
- 기존 메시지 ID 역할, D1~D5 대사·해금 순서, 격리 센서 조작, UI/Navigation, Firebase/로그인/QR/날씨/위치 API는 변경하지 않는다. Android UI 컴포넌트 추가 작업이 아니다.

## 8. 실제 회차 저장 통합 / Task ID 미정
사용자 승인 A군 범위이며 B·C·외부 담당자 리뷰 전 연결 계약이다. PR #19 → #20 기준을 이어받았고 원격 머지 상태는 확인하지 않았다.

### 원본·호환 진입점
- 기존 AppContainer의 ProgressRepository 하나와 progress_data Preferences DataStore 하나를 유지한다. RunProgress가 유일한 수정 원본이며 snapshot은 같은 값의 WIP 파생 StateFlow다. ProgressStore는 순수한 일회 전이 계산에만 사용한다.
- loadInitialData 성공 후 Ready를 공개한다. 파일 오류·미지원·모순에서는 Error를 유지하고 일반 새 게임으로 덮어쓰지 않는다. RecoveredFromCorruption 자동 복구는 구현하지 않는다.
- 기존 dispatch(event), acknowledgeMessage(id), resetNewGame(), snapshot, initializationState, saveStatus 호출은 유지한다. runId 없는 이벤트는 호출 순간 회차에 묶이므로 새 회차 이후 호출된 오래된 콜백은 식별할 수 없다. 신규 연결은 dispatch(expectedRunId, event), acknowledgeMessage(expectedRunId, id)를 사용한다.
- 신규 변경은 execute(RunCommand), 조회는 runProgress/pendingSave, 저장 재시도는 retryLastSave()를 사용한다. 모든 RunCommand는 expectedRunId가 필수다. 핵심 대화의 현재 해금·Repository 검사 계약은 9절을 따른다.

### 저장·실패·취소
- WIP dispatch/표시 확인은 기존 메모리 우선 의미를 유지한다. 저장 실패 후보와 base/target revision을 보관하고 같은 이벤트 중복도 재저장한다. 다른 WIP 변경은 미해결 후보가 있으면 차단한다.
- 신규 명령은 미저장 WIP를 먼저 저장한다. 실패하면 새 명령은 반영하지 않는다. 신규 후보는 디스크 성공 뒤 공개·Committed 반환한다. IOException은 SaveFailed로 재시도 가능하며 검증/충돌은 ValidationFailed와 Error로 분리한다. 다른 신규 명령은 미해결 신규 후보 중에는 PENDING_SAVE로 거절한다.
- 자동 무한 재시도는 없다. 동일 명령 또는 retryLastSave로 동일 후보를 재시도한다. 명령 후보·완료 시각·식별자는 재생성하지 않는다. revision은 저장마다 증가하며 파일의 기존 revision/owner와 대조하고 동일 payload 재전달은 멱등 처리한다.
- Repository 자체 worker와 Mutex가 요청을 직렬화한다. 호출자의 await 취소는 worker 저장을 취소하지 않는다. 저장 작업 자체 CancellationException은 전파하고 ReconciliationRequired를 노출한다. 다음 변경 전에 직렬화된 무변경 DataStore edit로 저장 여부를 재확인한다. 파일 I/O는 IO dispatcher에서 수행하며 UI 콜백을 받지 않는다. 저장소/테스트 소유자는 종료 시 close()를 호출한다.

### 완료·새 회차
- 검증된 외부 완료 사건만 ConfirmCondition으로 전달한다. REQUIRED_PROGRESS는 첫 기록 확인을 선행 조건으로 요구하나 P1/기록 완료에서 자동 추론하지 않는다.
- Complete(expectedRunId, choice, completedAtMillis)는 최종 선택과 실제 최종 조작 확인을 받고 기존 EndingRules를 재사용한다. 완료 근거·엔딩·CompletedRun 이력·현재 완료 참조를 한 후보로 저장한다. Active에 조작만 완료된 상태는 저장하지 않는다.
- 같은 현재 완료 요청은 기존 결과, 상충 요청은 CONFLICT, 완료 이후 선택/조건/결과 변경은 COMPLETED로 거절한다. 이전 회차 명령은 WRONG_RUN이다.
- Start(requestId, expectedRunId, newRunId)는 회차를 교체하며 WIP/선택/큐/회차 근거를 초기화하고 완료 이력은 보존한다. 포기는 완료 이력을 만들지 않는다. 로컬 완료 엔딩 집합을 새 RunStartHistory에 캡처한다.
- 마지막 Start의 세 식별자를 lastStart 하나로 영속화한다. 같은 요청 응답 유실 후 재전달은 같은 결과이고, 같은 requestId의 다른 값은 CONFLICT다. 더 오래된 요청은 expectedRunId 불일치로 거절한다. 호출자는 요청마다 새로운 requestId/newRunId를 생성하고 재시도에는 같은 값을 사용한다. 임의의 과거 ID 재사용은 계약 위반이다.
- resetNewGame()도 같은 Start 경로를 사용하며 메모리 내 호환 요청 식별자를 유지한다. 프로세스 재생성 이후 runId 없는 함수만으로 이전 사용자 의도와 새 사용자 의도를 구분할 수 없으므로 응답 유실 보호가 필요한 신규 호출자는 명시적 Start를 사용한다.
- PR #21 새 게임 재시도 수명 보완(2026-11-16): compatibilityStart는 같은 Start의 실패·취소·재시도와 진행 없는 반복 호출 동안 유지한다. 다른 요청의 후보가 검증을 통과해 begin에서 저장 후보로 접수되면, 메모리 공개/저장 suspend 이전에 해제한다. WIP·표시 확인·선택/조건/완료·다른 명시적 Start를 포함한다. 거절/중복/후보 검증 실패만으로는 해제하지 않는다. 저장에 실패한 새 후보는 기존 pending 경로가 소유하므로 후보·식별자는 계속 재사용한다.
- 저장 전 취소된 WIP의 retryLastSave 복구 후 resetNewGame은 새 요청을 만들고 실제 진행을 초기화한다. 다른 명시적 Start 후에도 과거 compatibility 요청을 재사용하지 않는다. 저장 형식·Mutex·revision/재확인 계약은 바꾸지 않는다. PR #22는 기존 1c07ed9를 기반으로 하므로 이 수정의 후속 반영이 필요하다.
- PR #22 후속 반영(2026-11-16): 23136e54의 수명 수정·회귀 테스트를 feature/dialogue-access-rules에 병합하여 9절 해금 검사/도입 열람/v4와 함께 검증했다. story 전체 및 assembleDebug 성공(exit 0, 24s). 기존 규칙·저장 검증을 완화하지 않았으며 실기기는 미실행이다.

### 통합 당시 형식·마이그레이션
아래 v3 설명은 PR #21 도입 당시의 계약이다. 현재 활성 형식과 지원 범위는 10절을 따른다.
- schema_version=3 + byteArrayPreferencesKey("run_progress_payload")를 같은 기존 파일에 저장한다. magic과 내부 버전은 PR #20 코덱을 유지하되 v3는 v2 본문 뒤 revision long, lastStart 존재 flag 및 requestId/expectedRunId/newRunId를 추가한다. 배점·판정 버전은 각각 1을 유지한다.
- 운영 v1은 기존 4개 타입 키를 엄격하게 읽는다. 알려진 v1 키에 버전 키만 없으면 암묵적 v1이다. 최초 실행도 새 회차를 같은 edit에서 저장한다. 사실·큐는 보존하고 과거 선택·단서·엔딩·요청 기록은 만들지 않는다.
- PR #20 바이너리 v2는 외부 marker=2/내부=2가 일치할 때 읽고 revision=0, lastStart=null로 v3 승격한다. 후보 저장·v1 알려진 키 제거는 같은 edit에서 처리하며 관계없는 키는 보존한다.
- 원시 타입 오류, 논리 모순, v1/바이너리 공존, marker/payload 불일치·누락, 구형 JSON, 미지원 버전, 읽기 실패는 자동 정리하지 않고 원본을 보존한다. 기존 1 MiB/목록 1,000/ID 길이 제한을 유지하며 초과 이력을 자동 삭제하지 않는다.

### 외부·UI 경계와 남은 일
- RunEvidence는 회차 판단 근거다. 기존 EndingConditions 어댑터를 사용할 뿐 실제 계정 원장이 아니다. ConfirmCondition은 외부 담당자가 검증한 사실만 받는 최소 계약이며 Firebase/로그인/날씨/QR/위치 API는 구현하지 않는다.
- 영구 단서의 회차 간 보존은 외부 원장 연결 전까지 미완료다. 새 회차에 날씨/타인 연결/위치 근거를 복사하지 않으며 로컬 이력을 실제 계정에 자동 귀속하지 않는다.
- 이 절의 UI 미연결 범위는 도입 당시 기록이다. 현재 진행과 회차 저장은 10절, 대화와 최종 선택은 12절, 선택 과제는 13절과 15절을 따른다.
- 실기기에서는 기존 튜토리얼→P1→기록 확인 후 앱 강제 종료/재실행하여 사실과 대기열 복원, 표시 확인 후 재실행하여 큐 제거 유지, 새 게임 실패 시 기존 화면 진행 유지와 재시도를 확인해야 한다. 신규 명령은 담당 화면 연결 후 동일 절차를 추가 검증한다.

## 9. 핵심 대화 접근 규칙 / Task ID 미정

이 절은 도입 당시 정책을 기록한다. 이 절의 D3~D5 잠금·미연결 설명은 도입 당시 상태다. 현재 D1~D5의 해금과 호출 경로, 최종 진입은 12절을 따른다.
- PR #21(https://github.com/Junseop1228/containment/pull/21)에 의존한다. 기준 HEAD 1c07ed98ac73029b404c61caa8f682027df1dc87에서 feature/dialogue-access-rules로 분기했다. 원격 머지 상태는 조회하지 않았다.
- 이 절은 A군 story 도입 시점의 기록이다. 현재 B군 호출 계약은 12절을 따른다.

### 조회와 승인
- B군은 repository.runProgress를 관찰하고 같은 스냅샷에 DialogueAccessRules.status(run, dialogueId)를 적용한다. Loading/Error에서는 입력하지 않는다.
- 반환은 DialogueAccess.Locked(reason), Available, Confirmed(choice)다. 이미 저장된 선택은 선행 조건이 현재 없더라도 Confirmed다. 완료 회차에서 미확정 대화는 RUN_COMPLETED로 잠근다.
- D1: tutorialCompleted + introMessageRead. D2: D1 확정 + p1Completed + firstRecordViewed. D3~D5: CONTENT_UNASSIGNED로 잠금. D2의 현재 정책에 도입 읽음이나 튜토리얼 조건을 추가 중복 요구하지 않는다.
- 해금은 현재 사실과 선택에서 파생하며 별도 수정 가능한 해금 Boolean을 저장하지 않는다. Locked 사유는 TUTORIAL_INCOMPLETE, INTRO_MESSAGE_UNCONFIRMED, D1_UNCONFIRMED, P1_INCOMPLETE, FIRST_RECORD_UNCONFIRMED, CONTENT_UNASSIGNED, RUN_COMPLETED다.
- Choose는 동일 직렬화 경로 안에서 회차/완료/공통 접근 규칙을 검사한다. 잠긴 신규 선택은 Rejected(DIALOGUE_LOCKED, dialogueLock=해당 사유)로 거절한다. 기존 동일 선택은 duplicate=true, 다른 선택은 CONFLICT다. 완료 회차 변경은 기존 계약대로 COMPLETED다.
- 기존 저장의 선택에 현재 신규 해금 조건을 소급 적용하지 않는다. 선행 D1이 없는 D4도 보존하고 Confirmed로 조회한다. 선행 대화·완료 사실을 자동 생성하지 않는다.
- P1 접근 조건은 유지한다. D1 확정을 P1 필수 조건으로 추가하지 않는다. D3~D5 미배정으로 현재 신규 플레이는 핵심 대화를 전부 채워 엔딩까지 도달할 수 없다. 과거 선택 기록의 완료·복원과 순수 모델의 9개 엔딩 판정은 계속 지원한다.

### 도입 본문 열람 확인
- 새 명령: RunCommand.ConfirmIntroMessageRead(expectedRunId). 현재 회차의 기존 도입 본문을 실제 표시한 뒤 B군이 호출한다. 대화 목록 진입·배너 닫기·기존 rememberSaveable 값 복사만으로 호출하지 않는다.
- tutorialCompleted를 선행 조건으로 요구한다. 초기화 전/이전 회차/완료 회차는 거절한다. 반복 확인은 duplicate=true이고 저장을 추가하지 않는다.
- RunFacts.introMessageRead만 변경하며 기존 저장 후보 경로로 디스크 성공 뒤 공개한다. 실패 시 기존 확정 상태 유지·다른 신규 요청 차단·동일 명령/후보 재시도 및 취소 결과 재확인 계약을 따른다.
- 새 회차는 false로 초기화한다. FIRST_UNKNOWN_MESSAGE 이름/용도·기록 이후 큐는 바꾸거나 소비하지 않는다. acknowledgeMessage와 Choose도 각각 독립 사건이다.

### B군 연결 순서
1. 화면 진입 때의 runId를 ViewModel/화면 요청 문맥에 보관한다. 같은 화면의 뒤늦은 콜백을 현재 새 회차 ID로 바꿔 보내지 않는다. 회차가 교체되면 기존 화면의 입력을 중단한다.
2. 도입 본문 실제 표시 확인 후 ConfirmIntroMessageRead(보관한 runId)를 전송한다. 이미 저장된 열람은 중복 안전하다.
3. 같은 runProgress 스냅샷에서 대화 상태를 조회한다. Confirmed는 저장된 답변을 표시하고 변경을 허용하지 않는다. Locked는 사유를 표시하고 선택을 막는다.
4. Available에서 Choose(runId, dialogueId, choiceId)를 보낸다. 저장 중에는 선택 버튼을 잠그고 중복 요청을 억제한다. saveStatus/pendingSave도 관찰한다.
5. Committed 또는 해당 선택이 공개 runProgress에 저장된 것을 확인한 뒤 답변을 확정하고 다음 기능을 표시한다. 낙관적으로 점수·선택을 수정하지 않는다.
6. SaveFailed에서는 동일 runId/대화/선택 명령으로 재시도한다. 다른 선택으로 후보를 교체하지 않는다. 취소로 응답을 놓치면 공개 상태를 재확인한다. ValidationFailed는 저장 재시도 가능한 I/O 실패와 구분한다.
7. 기록 이후 큐는 해당 본문을 실제 표시한 뒤 별도 acknowledgeMessage(expectedRunId, messageId)로 확인한다. 도입 열람·채팅 선택만으로 확인하지 않는다.

### PR #22 저장 v4와 구형 변환
아래 v4 설명은 PR #22 도입 당시의 계약이다. 현재 활성 형식과 지원 범위는 10절을 따른다.
- 기존 파일·키·DataStore 인스턴스를 유지하며 외부 schema_version=4와 내부 버전=4를 일치시킨다. v3 본문/수정 revision/Start receipt 뒤에 길이 포함 목록(int 개수 + UTF runId)을 추가한다. 목록은 introMessageRead=true인 현재 또는 완료 회차 ID만 정렬하여 담는다. DTO/도메인은 각 RunFacts에 Boolean으로 소유한다.
- v2/v3의 구조와 경계는 그대로 읽고 없는 열람은 false로 둔다. v1 변환도 false다. v2 revision=0/receipt=null, v3 revision/receipt는 보존한다. v4의 중복/없는 회차 ID·잘못된 길이는 거절하며 열람=true인데 튜토리얼이 미완료인 모순도 거절한다.
- 후보 저장·marker 승격·v1 키 제거는 동일 edit에서 처리하고 성공 전 Ready를 공개하지 않는다. 혼합 키·내외 버전 불일치·미지원/모순 오류는 원본을 보존한다.
- 기존 WIP·큐·선택·특별 근거·완료 시각·완료 참조·당시 엔딩을 보존한다. 기존 동일 배점/엔딩 규칙의 복원 무결성 검사는 유지하지만 새 대화 해금 규칙으로 과거 선택을 삭제하거나 완료 결과를 재분류하지 않는다.
- 영구 단서·계정 원장·외부 API 및 신규 채팅 UI 연결은 이번 범위 밖이다.

## 10. P2 진행·두 번째 기록·회차 저장 / Task ID 미정
- PR #22 후속 작업. 기준 feature/dialogue-access-rules 67d4d129aeb33b88864cdf4f04c843253cd54fde에서 feature/p2-run-progress를 생성했다. main이나 팀원 P3 브랜치는 merge하지 않았다.
- 재사용 출처: origin/main 614b9d33 및 origin/feature/task-b2-03-p3-darkroom 7f01a83의 P2_MORSE, SECOND_WORKSHOP_RECORD, SECOND_UNKNOWN_MESSAGE, p2Completed/secondRecordViewed 및 WipAccessRules 선행 조건. 동일 책임의 ID·Repository는 새로 만들지 않았다.
- 팀원 코드에서 조정한 부분: P2 성공의 기록 자동 확인·메시지 등록 제거, 잘못된 선행 조건 오류를 FIRST_RECORD_VIEWED/P2_COMPLETED로 구분. 팀원 Preferences P2 키 이름은 유지하고 기존 RunProgress 단일 저장 구조로 변환한다. P3 모델·판정·화면은 가져오지 않는다.

### A군 이벤트·접근 조건
| 사건 | 선행 조건 | 반영 사실 | 메시지 |
| --- | --- | --- | --- |
| PuzzleSucceeded(P2_MORSE) | tutorialCompleted + p1Completed + firstRecordViewed | p2Completed만 true | 등록하지 않음 |
| RecordViewed(SECOND_WORKSHOP_RECORD) | 위 조건 + p2Completed | secondRecordViewed만 true | SECOND_UNKNOWN_MESSAGE 최초 1회 등록 |
| acknowledgeMessage(SECOND_UNKNOWN_MESSAGE) | 실제 표시한 큐의 첫 항목 | 대기열만 제거 | 해금·기록·선택 유지 |

- P2 완료는 녹음 목록의 해금 상태 및 두 번째 기록 접근 조건으로 사용한다. SECOND_WORKSHOP_RECORD의 B군 대상은 rec_01(Transmission_Signal_07.wav)이다. CR-9093-C는 P3의 세 번째 기록이며 재사용하지 않는다.
- 기록 확인의 정의는 rec_01 상세 화면의 명시적인 확인 버튼이다. 화면 진입·뒤로가기·퍼즐 성공·실제 음성 재생 완료를 확인으로 취급하지 않는다.
- 동일 이벤트는 IgnoredDuplicate이고 기록 재확인으로 소비된 메시지를 다시 등록하지 않는다. 기존 큐 순서는 유지한다.
- 신규 호출은 화면 진입 시 보관한 runId를 포함해 repository.dispatch(expectedRunId, event)를 사용한다. 이전 회차/완료 회차는 거절한다. runId 없는 기존 호환 함수는 유지하지만 오래된 콜백 식별에 한계가 있다.
- 채팅 Choose/도입 열람/acknowledge는 각각 별도 사건이다. D1/D2 해금·D3~D5 미배정 잠금·배점/엔딩 조건·PR #21 새 게임 요청 수명 수정은 변경하지 않는다. P2 완료를 requiredProgressCompleted나 finalOperationCompleted로 자동 승격하지 않는다.

### 메모리 반영·저장·B군 다음 화면
- 기존 WIP 계약을 유지한다. dispatch의 Applied는 메모리 반영이며 저장 성공을 뜻하지 않는다. 실패 시에도 WIP와 그 후보 큐가 메모리에 남고 pendingSave/SaveFailed로 추적된다.
- 기록 확인 사실과 후속 큐는 하나의 원자적 저장 후보에 들어간다. 별도의 두 번째 저장이나 병렬 진행 원본을 만들지 않는다. 후보가 디스크에 저장된 뒤에만 B군이 후속 메시지를 실제 표시한다.
- 공개 API는 runProgress, saveStatus, pendingSave의 읽기 전용 StateFlow다. private pending 후보는 UI에서 접근하지 않는다. Saved와 pendingSave=null은 사건 식별자가 아니며, 각각을 Compose에서 따로 관찰한 값만 조합하거나 이전 Saved를 이번 저장 완료로 취급하지 않는다.
- B군은 해당 dispatch(expectedRunId, event)를 await하고 Rejected는 중단한다. Applied/IgnoredDuplicate만으로 이동하지 말고 이어서 suspend 조회 isWipEventSaved(expectedRunId, event)를 await한다. true일 때만 이 회차의 해당 사실이 저장돼 있음을 확인한 것으로 처리한다.
- 이 조회는 기존 worker/Mutex 안에서 취소 결과를 먼저 재확인하고 Ready·미해결 후보 없음·Saved·같은 진행 중 회차·해당 이벤트 사실을 한 번에 검사한다. 사건을 새로 반영하거나 저장 실패를 자동 재시도하지 않는다. 이미 저장된 중복도 true이므로 “이번 입력이 새 쓰기를 생성했다”는 영수증은 아니다.
- 새 공개 조회는 일반 Saved를 P2/기록 확인 증거로 오인하지 않는다. 예를 들어 P2가 저장됐어도 RecordViewed(SECOND_WORKSHOP_RECORD) 조회는 실제 secondRecordViewed가 저장되기 전까지 false다. 다른 미해결 후보가 있으면 보수적으로 false다.
- Applied 뒤 SaveFailed이면 메모리 사실이 true여도 조회는 false다. retryLastSave 또는 동일 expectedRunId/event를 await한 뒤 같은 조회를 다시 호출한다. 저장 전 취소라면 조회는 false·후보 유지, 저장 후 응답만 취소됐다면 재확인 뒤 true가 될 수 있다. 자동 무한 재시도하지 않는다.
- 화면 재진입은 초기 loadInitialData 완료 뒤 조회한다. 디스크에 남은 사실은 true, 메모리에만 있던 실패 후보는 false다. 프로세스 종료로 잃은 저장 후보를 true로 복구하지 않는다. 조회 후 화면 이동 직전에도 화면이 같은 runId/수명주기에 있는지 확인하며 새 회차로 바뀌면 이동/표시를 취소한다. 조회는 반환 이후의 회차 전환까지 잠그거나 UI 콜백을 잠금 안에서 실행하지 않는다.
- 새 메시지는 해당 기록 사실의 저장을 확인하고 대기열 첫 항목이 그 메시지일 때 표시한다. 이미 소비한 사건의 저장 조회도 true일 수 있으므로 조회 결과로 새 대기 항목을 만들지 않는다. 표시 이후에만 보관한 runId와 메시지 ID로 acknowledge한다. 확인 응답은 메모리 반영을 뜻하며 저장이 실패하면 기존 후보를 재시도한다. 저장 전에 종료하면 다음 실행에서 기존 큐가 복원될 수 있다.
- 표시 확인으로 큐에서 제거된 메시지는 읽지 않음 상태만 해제한다. B군에서 저장된 기록 사실을 바탕으로 기존 대화 이력을 유지한다. 앞선 메시지가 대기 중이면 실제 표시·확인 후 다음 항목으로 넘어간다.

### B군 연결 지점
2026-11-21 기준 현재 로컬 앱의 Navigation은 P1까지만 연결돼 있다. 아래 줄은 P2 UI가 이미 있는 `origin/main` 4b4b394(PR #26)의 경로를 기준으로 한다.

1. `ui/screens/puzzles/P2PuzzleScreen.kt:165,225,290`의 완료 및 기존 dispatch를 회차 ID가 있는 성공 처리 한 곳으로 모은다. 저장 확인 뒤 `navigation/AppNavigation.kt:375–391`의 녹음 목록 복귀를 실행한다. 녹음 목록에서 퍼즐에 진입한 경우 기존 목록으로 복귀해 중복 엔트리를 피한다.
2. `AppNavigation.kt:425–462`의 녹음 목록/상세와 `ui/screens/apps/RecorderDetailScreen.kt:152–180`의 rec_01 확인 버튼을 사용한다. 동일 회차의 P2 완료 저장을 기준으로 대상 녹음을 해금하고, rec_01 확인에서만 `ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD)`를 전달한다.
3. `AppNavigation.kt:255–272,292–304`의 진입 시 자동 소비와 P2 성공만으로 메시지를 여는 조건을 교체한다. 알림과 `ui/screens/MessagesScreen.kt:390–396`의 본문을 같은 갤러리 안내로 맞춘다. 실제 해당 본문이 표시된 콜백에서 `repository.acknowledgeMessage(screenRunId, MessageId.SECOND_UNKNOWN_MESSAGE)`를 호출한다.
4. `AppNavigation.kt:116`의 초기화 뒤 Ready에서 복원된 회차를 화면에 연결한다. 저장된 P2·기록 사실과 대기열로 녹음 접근·읽지 않음 표시를 복원한다.

성공 처리 예시다. `screenRunId`와 화면 엔트리는 진입 시 보관한다. 녹음 확인 버튼도 같은 순서를 쓰고 사건만 `RecordViewed(SECOND_WORKSHOP_RECORD)`로 바꾼다.

```kotlin
val event = ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE)
val result = repository.dispatch(screenRunId, event)
if (result is ProgressEventResult.Rejected) return
val saved = repository.isWipEventSaved(screenRunId, event)
// Use saved only while the original screen is current and RESUMED in the same active run.
```

`saved=false`면 현재 화면을 유지하고 상태를 확인한다. 저장 실패의 재시도는 같은 `dispatch(screenRunId, event)`를 호출하고 조회를 반복한다. `retryLastSave()`는 화면이 담당한 후보임을 확인한 경우에만 사용한다. 회차가 바뀌면 이전 화면의 작업을 중단한다.

### 활성 저장 v8와 마이그레이션
- RunFacts.wip의 ProgressState가 유일한 현재 진행 원본이다. ProgressData(v1 호환 DTO)·StoredRunFacts·Mapping·Codec·DataStore 모두 P2 및 P3 사실(`p3Completed`, `thirdRecordViewed`)을 반영한다. 새 회차는 모든 사실/현재 큐를 false/빈 상태로 초기화하며 완료 이력은 보존한다.
- 활성 저장의 외부 `schema_version`과 내부 버전은 8로 일치시킨다. v7 계정 날씨·외부 기록 boolean 이후에 P4 완료 회차 ID 목록을 저장한다. v1~v7에는 P4 완료를 부여하지 않는다. 기존 활성 회차와 완료 이력, v7 계정 근거를 그대로 복원한다.
- v2/v3/v4/v5의 기존 바이트 경계를 유지해 읽고 없는 P3 두 사실은 false로 둔다. v1의 P3 키 부재도 false이며 큐·화면·완료 엔딩에서 선행 사실을 추론하지 않는다. 기존 선택·완료 당시 결과·규칙 버전·시각·revision·Start receipt·도입 열람은 보존한다.
- 팀원 Preferences(c232f88 및 4b4b394)의 일반 저장은 P3 미플레이 때도 `p3_completed`와 `third_record_viewed`를 false로 기록한다. P2 v5는 키 존재 자체를 거절했다. 로컬 v6는 두 키를 Boolean으로 읽어 유효한 false/true 값을 변환하며, 기존 P2 두 키도 같은 방식으로 검증한다.
- 기존 큐는 순서대로 보존하며 마이그레이션으로 새 메시지를 등록하지 않는다. 기존 `secondRecordViewed=true`는 저장된 사실로 보존한다. 그 값으로 실제 확인 버튼을 눌렀는지 알 수는 없다.
- 지원 키 제거와 포맷 승격은 한 DataStore edit에서 처리하고 관계없는 키는 유지한다. 모순된 선행 조건, 알 수 없는 메시지 ID, 잘못된 타입, 바이너리와 구형 키 혼합, 버전 불일치, I/O 실패는 원본 보존 대상으로 처리한다. 읽기·변환 실패 시 초기화 Error를 표시한다.
- v8 전환은 단방향이다. 같은 설치를 사용하는 빌드는 v8 지원 저장 경로를 사용한다. Firestore 백업의 기존 v6/v7 문서 형식과 규칙은 유지한다. 완료 사실이 있는 회차의 기존 `active_facts` 또는 이력 `facts`에만 `p4_completed: true`를 기록한다.

### B군 UI 호출부 및 이벤트 규칙 (P3 확장)
1. **P3 퍼즐 성공 (`PuzzleId.P3_DARKROOM`)**: `repository.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))`을 호출한다. 이 이벤트는 `p3Completed = true`만을 반영하며, 세 번째 기록 열람(`thirdRecordViewed`)을 자동으로 true로 설정하거나 메시지를 큐에 자동 등록하지 않는다.
2. **세 번째 기록 명시적 확인 (`RecordId.THIRD_WORKSHOP_RECORD`)**: 실제 P3 기록 상세의 확인 버튼에서 `repository.dispatch(runId, ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD))`를 호출한다. `thirdRecordViewed`와 `THIRD_UNKNOWN_MESSAGE` 후보는 메모리에 함께 반영된다. 같은 회차의 저장을 확인한 뒤 메시지를 표시한다. P3 화면의 구체적 연결은 B군과 확인한다.
3. **메시지 소비**: MessagesScreen에서 `THIRD_UNKNOWN_MESSAGE` 본문을 실제 표시한 후 `repository.acknowledgeMessage(runId, MessageId.THIRD_UNKNOWN_MESSAGE)`를 호출하여 대기 큐에서 제거한다.

### 검증 이력
- P2 v5 도입 당시 P2 관련 테스트와 story 전체 및 assembleDebug가 성공했다. 당시 P3 키 거절 검증은 v5에 해당한다. 후속 v6와 저장 확인의 검증 결과는 `docs/verification.md`의 날짜별 기록을 따른다.
- 실기기에서는 B군 연결 후 P2 성공 → 녹음 목록 → rec_01 확인 → 갤러리 안내 → 재실행을 검증한다.

### 2026-11-22 main 통합 연결 (PR #28 기준)
- 기록 관리·진행 조건·저장의 기준은 PR #28 `0be92d5`다. `story/` 운영 코드는 이 버전과 동일하게 유지한다. 기존 main의 P2 성공 시 기록 자동 확인, P2/P3 성공 시 후속 메시지 자동 등록 정책은 사용하지 않는다.
- `ProgressActionStateHolder`는 화면 진입 시 보관한 회차 ID와 사건으로 dispatch하고, Applied/IgnoredDuplicate 뒤에도 `isWipEventSaved`를 확인한다. 튜토리얼·P1~P3·기록 확인 화면이 공통으로 사용한다. 저장 실패 시 이동하지 않고 같은 사건을 재시도한다. 저장 후 원래 화면이 RESUMED이고 같은 진행 중 회차일 때 한 번만 이동한다.
- P2 성공 후 기존 녹음 목록이 있으면 복귀하고, 없으면 새 목록으로 이동한다. rec_01의 명시적 확인만 두 번째 기록을 확정한다. P3 성공은 CR-9093-C로 이동하고, 그 화면의 확인 버튼만 세 번째 기록을 확정한다.
- Navigation은 미저장 WIP 후보를 콘텐츠 해금·본문·알림에 사용하지 않는다. 저장 상태와 회차 동일성을 확인한 스냅샷으로 기존 진행·메시지 이력을 유지하며, 이동 직전에도 확정된 스냅샷을 반영한다.
- 후속 메시지 본문과 홈 미리보기는 각각 firstRecordViewed / secondRecordViewed / thirdRecordViewed에 연결한다. 퍼즐 완료만으로 해당 메시지를 노출하지 않는다. P2 후속 미리보기와 본문은 같은 갤러리 안내를 사용한다.
- UNKNOWN 메시지 목록 진입은 대기열을 소비하지 않는다. 대화 상세에서 실제 LazyColumn 가시 영역에 해당 본문이 배치되고 프레임을 지난 뒤, RESUMED 상태에서만 표시 확인을 요청한다. 도입 본문은 ConfirmIntroMessageRead, 기록 이후 본문은 실제 표시된 큐의 첫 ID로 acknowledgeMessage를 호출한다. 두 요청은 독립적이며 실패 시 같은 요청을 명시적으로 재시도한다.
- 도입 읽음·홈의 첫 퍼즐 해금은 RunFacts.introMessageRead를 기준으로 하고, 배너 수신 시각·닫힘은 회차별 UI 표시 상태로 관리한다. 기존 rememberSaveable 읽음 값을 저장 사실로 승격하지 않는다.
- 로비 새 게임은 PR #28의 원본 보존 및 reset 결과를 따른다. NotInitialized/Rejected/저장 실패는 오류로 표시하고 이동하지 않는다. 읽기 실패 상태에서 원본을 초기화하는 복구는 제공하지 않는다.
- 이 연결로 신규 채팅 선택 UI나 PR #33의 D3~D5 해금 규칙을 추가하지 않는다. 이 설명은 PR #28 통합 시점에 해당한다. 현재 해금은 12절을 따른다. 구버전 P3 조기 메시지 데이터의 변환 실패는 별도 미해결 사항이며, 데이터 삭제나 기록 확인 추론으로 우회하지 않는다. 위의 미연결 설명은 각 PR 작성 당시 이력이다. 현재 계정별 저장·대화 연결은 1.5절과 12절을 따른다.

## 11. 비필수 과제 결과 이벤트 (C → A) / 후속 연결 계약

### 담당과 연결 범위
- C군은 위치·날씨·QR 입력과 판정을 맡고 성공 조건을 충족한 검증 결과를 전달한다. 실패·취소에는 성공 이벤트를 발송하지 않는다.
- B군은 PR #34의 기존 로그인과 `users/{uid}` 프로필 저장을 재사용하며 로비·Navigation·사용자 확인 화면을 연결한다.
- A군 홍민지(callmeminji)는 계정별 게임 저장 귀속, 로컬 저장 선택, 서버 백업, 실패 재시도와 중복 방지를 맡는다. 로그인만으로 로컬 저장을 귀속하지 않으며 로컬 소유자 ID는 인증 UID와 별도로 유지한다.

### 결과와 요청 문맥
- `OptionalTaskEvent`의 결과 타입은 `LocationClueCompleted`, `WeatherClueUnlocked`, `ExternalRecordLinked(otherUid: String)`이다. 위치와 날씨는 화면 진입 시 보관한 run ID와 계정 세션을 사용해 13절의 `AccountOptionalTaskEventSink`로 전달한다.
- 위치와 날씨의 검증 성공은 현재 회차의 `RunEvidence`에 `LOCATION_TASK` 또는 `WEATHER_CLUE`로 확정한다. 동일 회차와 단서의 재전달·재시도는 멱등 처리한다. 이전 계정 세션이나 이전 회차의 결과는 현재 저장에 적용하지 않는다.
- 계정 영구 근거의 저장은 13절을 따른다.

### 공개 QR 조회
- 타인 계정 확인에는 공개용 필드만 반환하는 별도 조회 계약을 둔다. 비공개 `users/{uid}` 원본, 게임 저장, 엔딩 이력 원본, 영구 사실·검증 근거에는 타인 읽기 권한을 부여하지 않는다. 공개 조회 문서는 `public_profiles/{uid}`이며 필드는 `user_id`(= 문서 ID)와 선택 `display_name`(40자 이하)뿐이다. 로그인 시 `FirebaseUserProfileStore`가 `users/{uid}` 저장 후 best-effort로 함께 쓴다. 규칙은 본인만 생성·수정, 로그인한 비익명 사용자의 단건 get만 허용하며 list·delete는 금지한다(2026-12-03 게시). 공개 엔딩 수집 정보는 포함하지 않는다.
- QR 페이로드는 `CONTAINMENT:v1:<uid>`(uid는 `[A-Za-z0-9]{1,128}`)다. 홈 `Link` 아이콘의 Record Link 화면(`Routes.TASK_RECORD_LINK`)이 본인 QR을 표시하고 Google code scanner로 스캔한다. 형식 불일치·본인 QR·취소는 상태 불변이며, `public_profiles` 서버 조회가 `Found`일 때만 `ExternalRecordLinked(otherUid)`를 13절의 `EXTERNAL_RECORD` sink로 전달한다. 개발 세션에서는 화면이 안내만 표시한다.

위치의 현재 회차 근거와 날씨·외부 기록의 계정 영구 근거 저장은 13절을 따른다.

## 12. 핵심 대화 해금과 최종 선택 진입 (TASK-A2-05)

A군 Repository는 PR #33의 `2a87cce` 규칙을 사용한다. 아래 조건은 새로운 선택 제출에 적용한다. 이미 확정된 과거 선택과 완료 결과는 보존한다.

| 대화 | 해금 조건 |
| --- | --- |
| D1 | 튜토리얼 완료, 도입 본문 열람 확인 |
| D2 | D1 선택 확정, P1 완료, 첫 기록 `CR-9092-B` 확인 |
| D3 | D2 선택 확정, P2 완료, 두 번째 기록 `rec_01` 확인 |
| D4 | D3 선택 확정, P3 완료, 세 번째 기록 `CR-9093-C` 확인 |
| D5 | D4 선택 확정, P4 완료, 복원 결과 본문 열람 저장 |

- B군은 확정 진행을 `DialogueAccessRules.status`로 표시한다. 운영 선택은 `MessagesScreen` → `ChatChoiceStateHolder.selectChoice` → `AccountLocalSaves.dialogueStatus` / `submitDialogueChoice(ready, RunCommand.Choose(runId, dialogueId, choiceId))`를 사용한다. 저장소는 현재 계정의 활성 회차, 선행 조건, 확정된 선택을 재검사한다. 동일 선택은 중복으로 처리하고 다른 선택으로 변경할 수 없다. 실패한 선택은 동일 명령으로 재시도한다. 확정된 선택과 후속 응답은 확정 저장에서 표시하며 Trust·Control은 `ChatChoiceRecord`와 `ChatScoreRules`에서 산출한다.
- 튜토리얼 완료 저장 후 HOME으로 이동한다. 도입 UNKNOWN 읽음이 확정되면 P1을 열 수 있다. P1 성공 후 `CR-9092-B`, P2 성공 후 Recorder의 `rec_01`, P3 성공 후 `CR-9093-C`의 본문이 화면에 실제 표시되고 RESUMED 프레임을 지난 시점에 `AccountLocalSaves.confirmDisplayedRecord(ready, runId, RecordViewed(...), entryActive)`로 열람을 저장한다. 홈 복귀나 확인 버튼을 기다리지 않는다. 저장 실패에서는 알림을 생성하지 않고 동일 사건으로 재시도한다. 녹음의 재생 완료는 열람 조건이 아니다.
- D4 선택 확정 뒤 `WipAccessRules.canAccessP4(facts)`로 P4를 연다. 세 번째 기록과 UNKNOWN 대화방의 Restore Voice Fragment 진입점은 같은 조건을 사용하며, `beginP4Completion` 및 Repository의 `ConfirmP4Completion`도 재검사한다. 기존 `P4AnswerResult.Match` 검증·음성 인식 기준은 변경하지 않는다.
- P4 완료를 저장한 뒤 `puzzle/p4/result`로 이동한다. 결과 화면은 기존 `JudgeConfig.P4_ANSWER_PHRASE`를 복원 문구로 표시하며 새 음성·서사를 합성하지 않는다. 본문이 실제 보인 RESUMED 프레임 이후 `P4ResultViewed`를 계정·회차·화면에 묶어 저장한다. 처음 저장할 때만 `FOURTH_UNKNOWN_MESSAGE`를 대기열에 추가해 D5 도착을 알린다. P4만 완료하고 결과를 열람하지 않으면 새 D5 선택은 거절한다. 완료된 P4에 다시 진입하면 재인식 대신 결과를 연다.
- 기존 닫기·홈 버튼은 화면 이동만 담당한다. 기록 열람 사실의 저장과 메시지 본문 읽음은 별개다. 원시 `PuzzleSucceeded(P4_VOICE)`나 애니메이션으로 P4를 완료할 수 없다.
- 도입 본문 표시 확인은 `ConfirmIntroMessageRead`를 사용한다. 후속 본문 확인의 기존 `acknowledgeMessage`는 워커에서 현재 Ready 계정을 검사한다. 확정 ACK 호출부는 원래 Ready·run ID·표시한 큐 첫 메시지 ID를 `AccountLocalSaves.confirmDisplayedMessage(ready, runId, messageId, entryActive)`에 전달한다. `entryActive`는 UI가 갱신하는 `StateFlow<Boolean>`이며, 화면 이탈·일시정지 시 해당 표시 세대 값을 false로 무효화한다. 재진입 시 이전 토큰을 다시 활성화하지 않는다. 워커에서는 Navigation·Compose 상태를 직접 읽지 않는다.
- `FinalProgressRules.status`는 활성 회차 스냅샷의 튜토리얼, P1~P3와 각 기록 확인, D1~D5 선택을 평가한다. HOME 및 최종 선택 화면은 현재 계정·회차의 확정 저장을 확인한 뒤 `Available`을 요구한다. 신규 D5 선택은 P4 완료·결과 열람 이후에만 가능하므로 새 회차는 P4를 우회해 최종 선택에 진입할 수 없다. 이미 확정된 과거 D5·완료 엔딩에는 새 선행 조건을 소급하지 않는다. QR은 최종 진입 필수 조건이 아니다.

#### P4 검증·저장 연결 (TASK-A-FINAL-30 / TASK-A2-06 후속)

기존 TASK-A-FINAL-30 통합에서는 P4가 선택 과제였으나, 2026-12-03 사용자 승인 후반 흐름은 D4 → P4 → 복원 결과 열람 → D5다. 인식과 Match 저장 API는 아래 기존 경계를 재사용한다.

B군은 현재 Ready와 화면이 보관한 run ID를 사용한다. `P4VoiceStateHolder.handleResult`에서 Vosk 가설을 판정한 **`P4AnswerResult.Match` 객체**를 `Solved.match`로 넘긴다. `P4VoiceViewModel`이 보관하는 `P4CompletionStateHolder`는 듣기 직전에 요청을 만들고, 같은 Match와 요청으로 저장·재시도한다. `SpeechRecognitionResult.Hypotheses`, 원시 문자열, 버튼, 애니메이션은 완료 입력으로 사용하지 않는다. 기존 `rememberProgressAction(PuzzleSucceeded(P4_VOICE))` 대신 다음 검증 경계를 사용한다.

```kotlin
// Capture immediately before starting this screen generation's recognition attempt.
val request = saves.beginP4Completion(ready, screenRunId, entryActive) ?: return

// Call when the judge returns Match; retain the same request and match for a save retry.
suspend fun submitMatch(match: P4AnswerResult.Match) {
    when (val result = saves.confirmP4Completion(request, match)) {
        is RunCommandResult.Committed -> {
            if (entryActive.value && result.progress.currentFacts.wip.progress.p4Completed) {
                onPuzzleSuccess()
            }
        }
        is RunCommandResult.SaveFailed -> showRetry()
        is RunCommandResult.ValidationFailed -> showStorageError()
        is RunCommandResult.Rejected -> showRejected(result.reason)
    }
}
```

`entryActive`는 화면 세대별 `MutableStateFlow<Boolean>`의 읽기 전용 뷰다. 일시정지·이탈·새 시도에서 이전 값을 false로 종료하고 되살리지 않는다. 복귀 후에는 새로운 토큰과 요청으로 듣기를 시작한다. UI는 같은 요청의 저장 호출을 동시에 실행하지 않으며, 이동 직전에도 현재 RESUMED 화면·같은 Ready·run ID를 대조한다. 저장 실패에서는 같은 요청과 판정 결과로만 재시도한다. 재실행 후 이미 완료된 P4는 확정 `p4Completed`로 표시한다. 원문 음성이나 가설은 저장하지 않는다.
- `FinalOperationFlow.prepare(choice)`가 필요한 `ConfirmCondition(REQUIRED_PROGRESS)`와 `SelectFinal`을 저장한 뒤 `AccountLocalSaves.beginFinalOperation(ready, runId, choice)`로 요청을 발급받는다. 이미 확정된 방향은 유지한다. 준비 실패, 요청 발급 실패, 검증 실패, 검증 성공 뒤 저장 실패는 서로 다른 단계다.
- 실제 C군 생산자는 같은 요청의 검증 성공을 `FinalOperationObserver`에 전달하는 계약이다. 수신부는 현재 계정·회차·화면과 요청을 확인한 뒤 `AccountLocalSaves.confirmFinalOperation(request, completedAtMillis)`를 호출한다. 저장 재시도에는 검증 성공 당시의 동일 요청과 첫 완료 timestamp를 사용한다. 선택 확정이나 요청 생성만으로는 `Complete`를 호출하지 않는다.
- TASK-B3-09의 운영 observer는 조작 화면 안에서 C군 `SensorSampleEffect`와 `resetGestureJudge()` / `releaseGestureJudge()`를 연결한다. 사용자가 START DEVICE OPERATION을 누른 시각은 단조 증가 시각으로 판정기에 전달하며, 그 이후의 입력만 집계한다. RESUMED가 아니거나 계정·회차·entry·요청이 다르면 관찰하지 않는다. 화면 폐기 토큰으로 이미 대기 중인 지연 콜백도 무효화한다.
- 조작 화면이 일시정지·이탈하면 센서를 해제하고 미완료 유지 시간을 폐기한다. 복귀에는 새 시작 버튼 입력이 필요하다. `FinalOperationFlowOwner`는 같은 Ready·회차의 요청과 검증 성공 시각을 Activity 재생성 동안 유지하므로 저장 재시도에 새로운 제스처나 timestamp를 사용하지 않는다. 계정·회차가 바뀌면 기존 흐름을 재사용하지 않는다.
- 최종 방향은 main의 SelectFinal 규약대로 저장된다. 검증 전 최종 선택 화면으로 돌아가면 미완료 조작은 폐기되지만 저장된 방향은 바뀌지 않는다. UI는 다른 방향을 잠그고 같은 방향의 새 조작만 허용한다. SEAL은 전면 카메라 보유 기기(`FEATURE_CAMERA_FRONT`)에서 CameraX 및 ML Kit(`FrontCameraEyeInput`, `MlKitEyeAnalyzer`)를 통한 눈 감기(EyeSample) 판정을 지원한다. 조작 화면 진입 전 카메라 권한(`Manifest.permission.CAMERA`)을 확인·요청하며, 시작 이후의 입력만 판정하여 최초 성공 시 기존 완료 저장 경로로 전달한다. 비전면 카메라 기기에서는 검증 불가 안내를 제공하며 성공을 만들지 않는다.
- `Complete`는 기존 `EndingRules`로 판정해 `CurrentRun.Completed`와 완료 이력을 같은 저장에서 확정한다. `FinalOperationFlow.deliver`는 같은 세션·회차의 `Committed`에 포함된 `CompletedRun`을 한 번 전달한다. 결과는 run ID, 엔딩, 점수, 완료 시각을 확정 기록에서 읽는다. 해당 결과가 없으면 기본 엔딩으로 대체하지 않는다. 도감과 재열람은 현재 계정의 확정 발견 이력만 읽는다.


#### P4 저장 중 화면 유지

- P4 및 복원 결과 화면의 유지 여부는 현재 계정·활성 회차와 `lastCommittedGameplayRun`의 확정된 선행 조건을 `P4ScreenAccessRules`로 검사한다. 완료/열람/배너 표시 저장이 Saving 또는 SaveFailed로 바뀌어도 기존 화면과 저장 재시도를 유지한다. 최초 확정 스냅샷이 준비되기 전에는 Waiting이며 권한 거절로 처리해 HOME으로 이동하지 않는다.
- P4 결과로 새로 이동할 때는 여전히 `committedGameplayRun`으로 저장 성공을 확인한다. 확정되지 않은 P4 완료를 화면 유지용 스냅샷으로 사용하지 않는다. 계정·run ID가 달라지면 이전 화면 유지 권한도 거절한다.

#### 기록 알림의 단일 표시와 v9 저장 (2026-12-03)

- `RunMessageNotifications`가 HOME·기록 상세·녹음 상세·P4 결과 위에서 후속 배너를 한 곳에서 표시한다. 큐 첫 항목 중 아직 알리지 않은 메시지를 순서대로 표시한다. 첫 도입 배너는 기존 FirstMessageUiState 경로를 유지한다. 실제 Android 시스템 알림은 추가하지 않는다.
- 배너가 렌더링된 프레임 뒤 `RunCommand.NotificationShown(runId, messageId)`를 계정 API로 저장한다. 회차별 `notificationMask`의 MessageId ordinal 비트를 사용한다(FIRST=1, SECOND=2, THIRD=4, FOURTH=8). 닫기·배너 탭은 표시 상태만 변경하며 pendingMessages를 소비하지 않는다. Messages의 실제 본문 표시 확인만 기존 읽음 ACK를 수행한다. 표시 저장 실패 시 같은 배너의 저장 재시도 버튼을 제공한다.
- 활성 로컬 형식은 v9다. v8 P4 목록 뒤에 결과 열람 run ID 목록, 알림 mask가 0이 아닌 (run ID, int mask) 목록을 추가한다. v1~v8은 새 사실을 추론하지 않고 기본 false/0으로 보존한다. 과거 선택·완료 이력은 새 해금 조건으로 무효화하지 않는다.
- 기존 백업 wire v6/v7과 대기 요청 digest를 유지한다. facts의 `p4_result_viewed`는 true일 때, `notification_mask`는 0이 아닐 때만 추가한다. 복원기는 두 선택 필드를 검증하고 로컬 v9로 복원한다. false/0에서는 필드를 생략하여 기존 문서의 정규형과 digest를 유지한다. 운영 규칙 배포·서버 데이터 직접 변경은 수행하지 않는다.

## 13. 위치·날씨·타인 기록 검증 성공의 회차 저장

- 과제를 시작할 때 호출부는 현재 화면의 `AccountSaveState.Ready`와 과제 종류로 `AccountLocalSaves.beginOptionalTask(ready, task)`를 호출하고 반환된 요청을 해당 판정에 보관한다. 준비된 활성 회차가 없거나 세션이 바뀌었으면 요청이 반환되지 않는다.
- C군의 `LocationTaskEvaluation.event == OptionalTaskEvent.LocationClueCompleted`에는 `OptionalRunTask.LOCATION` 요청을, `WeatherTaskEvaluation.event == OptionalTaskEvent.WeatherClueUnlocked`에는 `OptionalRunTask.WEATHER` 요청을 사용한다. 성공 이벤트를 받은 뒤에만 보관한 요청으로 `AccountLocalSaves.confirmOptionalTask(request)`를 호출한다. 원시 위치·날씨 값은 저장 호출에 전달하지 않는다.
- 타인 기록 연결을 시작하기 전에 `AccountOptionalTaskEventSink.begin(saves, ready, runId, OptionalRunTask.EXTERNAL_RECORD, isEntryCurrent)`로 요청을 바인딩한다. C군이 승인된 공개 조회로 실제 타인 계정을 검증한 경우에만 `ExternalRecordLinked(otherUid)`를 전달한다. 빈 UID·자기 UID·개발 세션은 거절하고 상대 UID는 저장·백업하지 않는다. 스캔 문자열은 성공 근거가 아니다.
- 같은 Ready·활성 회차의 검증 성공을 직렬 저장한다. 위치는 현재 회차에만 확정하고, 실제 계정의 날씨·외부 기록은 v7 계정 근거와 현재 회차 근거를 한 트랜잭션으로 확정한다. New Game은 계정 근거와 완료 이력을 보존하고, 새 회차에는 날씨·외부 기록만 반영한다. 구버전의 회차 근거와 확정 선택·엔딩은 유지하며 계정 근거로 승격하지 않는다.
- A군 `AccountOptionalTaskEventSink.begin(saves, ready, runId, task, isEntryCurrent)`는 위치·날씨·검증된 외부 기록 결과를 원래 Ready·회차에 바인딩한다. 화면 이탈·일시정지 시 false이며 저장 워커에서도 안전하게 읽을 수 있는 가드를 전달한다.
- 판정기가 실제로 방출한 일치 이벤트만 `deliver(event)`로 전달한다. 다른 과제·오래된 계정·오래된 회차·비활성 화면의 결과는 거절한다. 동일 성공은 추가 revision을 만들지 않는다. 이미 시작된 쓰기의 완료와 화면에 응답을 전달할 수 있는지는 별도다.
- `Committed`를 받은 경우에만 `Delivered(duplicate)`를 반환한다. 실패 시 화면은 검증 성공 이벤트와 동일 sink를 유지해 재시도한다. 이 경로는 판정을 다시 실행하거나 점수를 직접 변경하지 않는다. 중복은 기존 저장소가 처리한다. 테스트에서는 실제 판정기에 fixture를 주입해 저장 계약을 검증한다.
- 모두 선택 과제다. 기본 완주 조건과 메시지 큐는 그대로 유지한다. B군은 `AccountLocalSaves.specialChoices(ready, runId)`의 `available`·`confirmed`를 사용하며, `submitSpecialChoice(ready, RunCommand.Special(runId, choice))`의 `Committed`에서만 선택을 확정한다. 새 선택은 영구 근거와 현재 회차의 위치 근거를 사용한다. 완료 엔딩은 당시 확정된 회차 근거로 재검증한다.
- 백업 스키마 1에서 영구 근거가 없는 현재 문서는 v6의 필드와 digest를 유지한다. 영구 근거가 있는 현재 문서는 `local_schema_version: 7`과 `account_evidence`의 두 boolean을 사용한다. 완료 이력 문서 형태는 유지한다.

## 14. 관리자 보고서와 Android 엔딩 통계

- `scripts/play-stats-prod.mjs`와 `scripts/play-stats-report.mjs`는 관리자 인증을 사용하는 CLI 보고 경로다. `completed_runs_by_ending`은 엔딩별 완료 **회차 수**로, 한 사용자의 동일 엔딩 반복 완료를 포함할 수 있다.
- `--aggregate`는 계정별 행을 제외한 스키마 v1을 생성한다. `registered_users`는 Firestore `users` 목록의 고유 계정 경로 수다. `showMissing`으로 얻는 하위 문서만 있는 경로도 포함한다. Firebase Authentication의 전체 가입자 수는 별도 지표다. 중복 계정 ID가 포함된 페이지 응답은 집계 오류로 처리한다.
- `users_with_confirmed_save`는 유효한 현재 백업이 있는 계정 수다. `ending_player_counts`와 `total_ending_discoveries`는 현재 백업 유무와 무관하게 유효한 이력을 집계한다. 저장 확인 사용자 기준 비율은 `confirmed_save_ending_player_counts[endingId] / users_with_confirmed_save`를 사용한다. 등록 계정 경로 기준은 `ending_player_counts[endingId] / registered_users`, 완료 회차 기준은 `completed_runs_by_ending[endingId] / total_completed_runs`다. 분모가 0이면 해당 비율의 데이터가 없다.
- Android 소비 어댑터는 `schema_version == 1`, 파싱 가능한 UTC `generated_at`, 세 엔딩 맵 각각에 정확히 아홉 개의 `EndingId` 키, 모든 카운트에 음이 아닌 정수와 안전한 합산을 요구한다. 저장 확인·미확인 합은 등록 계정 경로 수와 일치해야 하며, 완료 사용자는 등록 계정 수, 총 회차 수, 총 발견 건수를 넘을 수 없다. 회차·발견 맵의 합은 각각 `total_completed_runs`·`total_ending_discoveries`와 일치해야 한다. 엔딩별 고유 발견 수는 완료 사용자 수와 해당 엔딩 회차 수 이하이고 해당 회차 수가 0일 때만 0이다. 저장 확인 발견 수는 전체 발견 수와 저장 확인 사용자 수 이하이고, 그 차이는 저장 미확인 사용자 수 이하이다.
- Android 운영 공급자는 검증된 `ending_player_counts`를 `Map<EndingId, Long>`으로 변환해 `EndingStatsCalculator.calculateStats(countsByEnding, targetEnding)`에 전달한다. `total_ending_discoveries == 0`이면 공급자가 데이터 없음으로 처리하고 `Success`를 만들지 않는다. 잘못된 응답은 기존 `EndingStatsState.Error`로 처리할 수 있다. 집계는 공급자 경계에서 읽으며 일반 앱에 타 계정의 비공개 문서 접근을 부여하지 않는다.
- Android 결과·상세·재열람의 `EndingStatsState`가 표현하는 지표는 엔딩별 **고유 플레이어 수**와 전체 엔딩 발견 수 대비 비율이다. 엔딩별 고유 플레이어 수를 분모 집계에 사용하며 완료 회차 수를 대입하지 않는다.
- A군 `story.EndingStatsAggregate.parse(json)`는 공급받은 JSON을 검증하고 불변 집계와 `hasDiscoveries`를 반환한다. 잘못된 입력은 원문을 포함하지 않는 `EndingStatsAggregate.ValidationException`을 발생시킨다. 공급자가 없으면 `EndingStatsState.Unconnected`, 조회 중이면 `Loading`, 조회·검증 실패는 사용자에게 표시 가능한 고정 메시지로 `Error`를 사용한다. 유효한 집계에 발견 건수가 있으면 `endingPlayerCounts`를 기존 계산기에 전달해 `Success`를 만든다. 현재 UI 상태에는 전용 데이터 없음 타입이 없다. 공급자 연결 시 빈 집계는 통계 수치 없이 표시해야 한다.
- Firestore 기본 데이터베이스의 고정 문서는 `public_stats/ending_summary`다. 허용 필드는 `schema_version` (int 1), `generated_at` (UTC ISO 문자열, 밀리초 포함), `registered_users`, `users_with_confirmed_save`, `users_without_confirmed_save`, `users_with_clear`, `total_completed_runs`, `total_ending_discoveries` (음이 아닌 int)와 `completed_runs_by_ending`, `ending_player_counts`, `confirmed_save_ending_player_counts` (각각 정확히 9개의 엔딩 ID를 키로 하는 음이 아닌 int map)다.
- 규칙은 Firebase에 로그인한 비익명 사용자의 지정 문서 단건 get만 허용한다. 추가 필드나 잘못된 타입이 있는 문서는 읽을 수 없다. 목록 조회와 일반 클라이언트의 모든 쓰기는 금지하고, 비공개 사용자 문서는 기존 규칙으로 보호한다.
- 신뢰된 운영 담당자는 승인 후 `node scripts/play-stats-prod.mjs --project <project-id> --publish`로 집계한다. 기존 Google Cloud CLI IAM 인증을 사용하고, 실행 시작 때 읽은 버전과 일치할 때만 집계를 원자적으로 교체한다. `--aggregate`는 읽기 전용 미리보기다. 게시 주기는 수동이며 자동 집계나 예약 갱신은 없다. 생성 시각은 게시한 스냅샷의 시각이다.
- Android는 `FirestoreEndingStatsProvider(firestore, auth).load()`를 호출해 서버의 집계를 읽고 `EndingStatsFeed`와 스키마 v1 파서로 검증한다. B군은 실제 인증된 계정 세션에서 `EndingStatsViewModel`을 통해 `EndingResultScreen` 및 `EndingDetailScreen`(도감 상세/Replay)에 통계를 연결한다. B군은 `Loading`, `Available` 시 기존 계산기로 `Success`, `NoDiscoveries`는 전용 빈 상태 안내, `Unavailable`은 미게시 안내, `Failed`는 고정 오류 안내 및 재시도([ RETRY ]) 버튼으로 표시한다. 개발 세션 및 비로그인 상태는 `Unconnected`를 유지하고 합성 값을 운영 화면에 표시하지 않는다.
- `EndingStatsFeed`는 원문이나 내부 예외를 화면에 전달하지 않고 코루틴 취소를 호출자에게 전파한다.

### 운영 배포 순서

운영 프로젝트와 규칙 변경은 승인 후에만 적용한다. Firebase CLI와 Google Cloud CLI에 각각 승인된 운영자 계정으로 로그인한 상태에서 실행한다. 게시 계정은 기존 비공개 집계 원본을 읽고 지정 문서를 작성할 IAM 권한이 필요하다.

```powershell
$releaseProject = Read-Host 'Approved Firebase project ID'
npx.cmd --yes firebase-tools deploy --only firestore:rules --config firebase.json --project $releaseProject
if ($LASTEXITCODE -ne 0) { throw 'Firestore rules deployment failed' }
node scripts/play-stats-prod.mjs --project $releaseProject --publish
```

- Firebase Console의 Firestore Data에서 `public_stats/ending_summary`의 스키마와 생성 시각을 확인한다. Rules Playground에서 비익명 인증 사용자 단건 get의 허용, 로그아웃 get 및 클라이언트 쓰기의 거부를 확인한다.
- 별도 실제 테스트 계정으로 새 회차를 로컬 확정한 후 `users/{uid}/game_saves/current`의 `server_version`·`local_revision` 증가를 확인한다. 영구 단서가 있는 테스트 계정에서는 `local_schema_version: 7`과 `account_evidence`를 확인한다. 다른 테스트 계정의 get은 거부되어야 한다. 기존 QA 데이터를 덮어쓰지 않는다.

## 15. 통합 후속 작업과 검증 범위

- 최종 작전은 RESET·RELEASE의 실제 센서 입력·B군 조작 화면·A군 완료 저장까지 연결한다(TASK-B3-09). 입력과 결과는 3.1·4.1·12절 및 DEC-05를 따른다. SEAL은 전면 카메라 보유 기기에서 CameraX 및 ML Kit을 통한 실제 카메라 눈 감기 입력에 연결되었으며, 최초 성공 시 기존 완료 저장 경로로 전달한다. 실제 기기의 얼굴 인식 성능, 카메라 권한 수명주기, 임계값 검증은 미검증이다.
- PR #47 위치 화면과 Settings 복귀 처리, PR #48 날씨 화면과 홈 카드 진입을 사용한다. 두 화면의 결과는 현재 Ready 계정과 활성 회차에 귀속된 어댑터로 전달한다. 위치 화면의 사용자 진입점은 홈 화면 Maps 아이콘으로 연결되었으며, 활성 회차에서 별도 퍼즐 해금 조건 없이 항상 진입할 수 있다.
- A군 후속 메시지 ACK의 워커는 계정·회차를 검사하고, 확정 ACK API는 화면 토큰도 검사한다. 같은 메시지의 미확정 후보만 재시도하며 다른 메시지·진행 후보는 `PENDING_SAVE`로 거절한다. `Committed` 이전의 낙관적 큐 제거는 저장 성공이 아니다. B군 `MessageDisplayStateHolder`의 확정 ACK API 및 화면 토큰 연결은 남아 있다. 도감의 로딩·저장 오류 안내도 미해결이다.
- 결과 애니메이션 상태는 현재 엔딩 ID와 재열람 여부를 키로 사용한다. 같은 엔딩의 서로 다른 회차에서 애니메이션 상태가 독립적인지는 미검증이다.
- 날씨 과제의 오늘 목표 기온, 사용자 확인과 일치 판정은 TASK-C5-03과 DEC-10을 따른다. HOME 날씨 카드의 조회·새로고침은 과제 저장을 호출하지 않는다. GPS·위치 권한·날씨 API의 실기기 검증은 남아 있다. QR·외부 기록의 실제 검증 구현은 미확인이다.
- Android 전체 사용자 통계의 읽기 공급자와 게시 CLI는 14절을 따른다. B군 화면 연결, 운영 규칙 배포, 실제 집계 게시는 별도 승인이 필요하다.

## 16. 선택적 사진첩과 번들 녹음 재생 (TASK-B2-06)

- 이번 사용자 요청에 따라 기존 가상 사진첩에 선택적 실제 사진 표시를 추가한다. 게임 첫 시작에 용도를 설명하고 샘플 사용 또는 OS 권한 요청을 선택한다. 조도 퍼즐 P3의 저장된 완료 전에는 회색 `?` 카드 4개만 표시하며 샘플 이미지·실제 사진을 로딩하거나 MediaStore를 조회하지 않는다. P3 완료 후 갤러리에서 처음 선택한 권한에 따라 허용된 사진 또는 샘플을 표시한다. 거절은 진행을 차단하지 않는다.
- Android 11~12는 READ_EXTERNAL_STORAGE(maxSdkVersion 32), Android 13은 READ_MEDIA_IMAGES, Android 14+는 READ_MEDIA_IMAGES와 READ_MEDIA_VISUAL_USER_SELECTED를 함께 요청한다. 영상·위치 EXIF·녹음·연락처 권한은 요청하지 않는다.
- FULL은 현재 접근 가능한 사진을 reservoir sampling으로 최대 4장 뽑는다. LIMITED는 OS가 허용한 사진만 같은 방식으로 뽑는다. NONE·0장·4장 미만·읽기 실패는 서로 다른 번들 샘플로 부족한 슬롯을 채운다.
- photo_01~photo_04는 화면 슬롯 ID다. 같은 GalleryViewModel이 목록·상세 매핑을 공유한다. 접근 가능한 기존 선택은 같은 앱 세션과 Activity 재생성 동안 유지하며, 프로세스 종료 후에는 다시 뽑는다. 사진첩 목록·상세는 공통 수명주기 관찰을 사용하여 서로 이동할 때 재조회하거나 임시 샘플로 초기화하지 않는다. 앱 복귀 또는 사진첩 재진입 때 권한과 MediaStore를 재조회하고 삭제·철회된 URI를 제거한다. 조회·썸네일 디코딩 중에는 로딩 표시를 사용하고, 거절·부족·읽기 실패가 확인된 경우에만 샘플을 표시한다. 앱 일시정지·사진첩 이탈에는 개인 사진 표시를 숨기고 대기 중 조회를 무효화한다.
- 사진 원본·사본·URI·EXIF는 영속 저장·게임 저장·서버·통계·로그에 남기지 않는다. 화면용 썸네일만 메모리에 디코딩한다. 설정에서 권한을 바꾸거나 선택 사진을 다시 허용할 수 있다. 실제 기기의 사진은 개발 중 에이전트가 열람하지 않는다.
- rec_01~rec_03은 기존 기록 ID를 유지하고 번들 16-bit mono PCM WAV(12초·10초·14초)를 재생한다. 자동 재생하지 않으며 재생·일시정지·진행 시간과 오류를 표시한다. 화면 PAUSE·폐기·오디오 포커스 상실·이어폰 해제 시 정지하고 폐기 시 MediaPlayer를 해제한다. 녹음 접근·마이크 권한은 사용하지 않는다.
- P2/P3 해금과 rec_01의 SECOND_WORKSHOP_RECORD 확인 저장은 기존 A군 계약을 유지한다. 미디어 재생·권한 선택·사진 열람 자체는 진행 저장을 변경하지 않는다.
- 샘플 사진: 기존 office.jpg·officehallway.jpg와 imagegen으로 제작한 gallery_workbench.png·gallery_rooftop.png. 새 이미지는 가상의 게임 배경이며 실제 사용자 사진이 아니다. 음원은 scripts/generate-sample-audio.py로 만든 독자 합성 신호·진단·간섭음이며 외부 음원을 사용하지 않는다.
