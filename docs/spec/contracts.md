# 군 간 연결 규약

이 파일의 형식을 바꾸는 변경은 같은 PR에서 이 파일을 함께 고치고, 영향 받는 군 담당자의 리뷰를 받는다.
상태: 2절은 A군 WIP 연결 제안(B·C군 리뷰 전), 3·4절은 C군 제안(확정 대기), 7절은 C군 제안(A·계정 저장 담당 리뷰 대기), 1절은 담당 군 작성 대기.

## 1. 화면 경로 및 이동 규약 (B1-02, 담당 B)

### 1.1 경로 목록 (Route Definitions)
| 경로 이름 (Route) | 화면 설명 | 전달 인수 | 비고 |
| :--- | :--- | :--- | :--- |
| `title_sign_in` | 타이틀·Google 로그인 화면 (`TitleSignInScreen`) | 없음 | 게임 밖 진입 화면, Google Sign-In 연동 대기 |
| `lobby` | 로그인 후 로비 화면 (`LobbyScreen`) | 없음 | 게임 밖 로비 (New Game / Continue / Sign Out) |
| `intro` | 도입 (중고폰 구매 스토리 & 초기화 진행) | 없음 | 시작 화면 |
| `reset_error` | 초기화 오류 화면 (`S02 Reset Error`) | 없음 | 오류 코드 `07-114-C` 표시 |
| `tutorial` | 센서 진단 튜토리얼 (`S03 Recovery Diagnostic`) | 없음 | 센서 정렬 상호작용 연습, `BuildConfig.DEBUG` 전용 수동 진행 지원 (release는 C군 흔들기 판정 연동 전까지 진행 차단) |
| `first_contact` | 첫 접속 신호 감지 (`S04 First Contact`) | 없음 | UNKNOWN 첫 메시지 도착 |
| `messages` | 메시지 대화 목록 (`MessagesScreen`) | 없음 | 홈 메시지 앱 아이콘 진입 기본 경로 (대화 목록 표출) |
| `messages?conversationId={conversationId}` | 메시지 특정 대화 상세 (`MessagesScreen`) | `conversationId` (선택, 예: `"UNKNOWN"`) | 푸시 알림 타격 시 직접 진입 경로 |
| `home` | 가상 OS 홈 화면 (`HomeScreen`) | 없음 | 앱 그리드 (Messages, Files, Device, Settings, Archive, Containment) |
| `puzzle/p1` | P1 기울기 퍼즐 (`P1PuzzleScreen`) | 없음 | P1 신호 정렬 퍼즐 |
| `puzzle/p2` | P2 모스부호 디코더 퍼즐 (`P2PuzzleScreen`) | 없음 | P2 3단계 키워드 모스부호 해독 퍼즐 (진동/시각 신호, 수신기 복구, 종이 매뉴얼, 디버그/릴리즈 구분) |
| `puzzle/p3` | P3 암실 조도 퍼즐 (`P3PuzzleScreen`, `docs/spec/p3-light-puzzle.md`) | 없음 | P3 갤러리 연동 밝기별 글자 발견 및 조합 퍼즐 |
| `puzzle/p4` | P4 터치 분류 퍼즐 (예정) | 없음 | P4 기록 분류 퍼즐 |
| `recorder` | 녹음기 앱 목록 화면 (`RecorderListScreen`) | 없음 | 가상 OS 녹음기 (P2 연동) |
| `recorder_detail/{recordingId}` | 녹음 파일 상세/재생 화면 (`RecorderDetailScreen`) | `recordingId` (String) | 예: `rec_01` |
| `gallery` | 갤러리 앱 목록 화면 (`GalleryListScreen`) | 없음 | 가상 OS 갤러리 추억 회상 (P3 연동) |
| `gallery_detail/{photoId}` | 사진 상세 화면 (`GalleryDetailScreen`) | `photoId` (String) | 예: `photo_01` |
| `qr_scan` | QR 코드 스캔 (예정) | 없음 | 카메라 QR 스캔 |
| `record_detail/{recordId}` | 해금 기록 상세 화면 | `recordId` (String) | 예: `CR-9092-B` |
| `final_choice` | 최종 선택 화면 | 없음 | 초기화 vs 해제 결단 |
| `ending/{endingType}` | 엔딩 화면 | `endingType` ("reset" \| "release") | 엔딩 연출 및 완료 |

### 1.2 뒤로가기, 진입 목적 구분 및 게임 속 홈 이동 규칙 (Backstack & App Entry Rules)
- **메시지 앱 진입 목적 및 경로 구분**:
  - **게임 홈 메시지 앱 아이콘 탭**: 항상 메시지 대화 목록(`messages`)을 먼저 표출함. 이전에 열었던 대화가 있거나 읽지 않은 메시지가 있어도 목록 진입을 보장하며, 자동 대화 진입을 금지함.
  - **UNKNOWN 메시지 푸시 알림 탭**: UNKNOWN 대화 상세 화면(`messages?conversationId=UNKNOWN`)으로 직접 진입함.
- **읽음 처리 및 해금 이벤트 조건**:
  - 메시지 대화 목록 진입만으로는 개별 메시지 읽음 처리나 P1 해금 이벤트가 발생하지 않음.
  - 사용자가 UNKNOWN 대화 상세를 직접 열어 메시지를 확인한 시점에만 읽음 처리 및 스토리 해금 이벤트를 발송함.
- **메시지 내비게이션 복귀 경로**:
  - 대화 상세 좌측 뒤로가기(`←`) → 대화 목록
  - 시스템 뒤로가기: 대화 상세 → 대화 목록 → 게임 속 홈 (`home`)
  - 대화 상세/목록 상단 홈 버튼(`⌂`) → 게임 속 홈 (`home`)으로 바로 복귀하며 백스택 정리 (`popUpTo(Routes.HOME)`).
  - 알림 탭으로 대화 상세 직접 진입 후 뒤로가기(`←`) 시에도 동일하게 `대화 상세 → 대화 목록 → 홈` 복귀 경로 보장.
- **도입부 백스택 정리**: `intro` → `reset_error` → `tutorial` → `home` 진입 시 완료한 도입 화면을 제거한다. 첫 알림은 별도 경로가 아니라 홈 위 배너로 표시한다.
- **첫 알림 상태**: 홈이 RESUMED가 된 뒤 최초 1회 수신한다. 배너에서 뒤로가기 또는 Dismiss를 누르면 홈을 유지하고 배너만 닫는다. 닫기 및 메시지 앱 진입 후에는 홈 복귀로 알림을 반복하지 않는다. 읽지 않은 메시지는 배지로 남는다.
- **B군 임시 표시 상태**: 수신 시각·배너 닫힘·읽음은 rememberSaveable로 화면 재생성 시 복원한다. Containment 해금 표시는 읽음 상태에 따른 UI 프로토타입이며, 실제 게임 진행 이벤트 및 앱 완전 종료 후 영속 저장은 A2/story/save 연동 전까지 미구현이다.
- **퍼즐 중단 및 예외 규칙 (`puzzle/*`)**:
  - 퍼즐, 진단, 최종 선택 화면에는 게임 속 홈 버튼을 적용하지 않음 (기존 퍼즐 중단/취소 계약 유지).
  - 퍼즐 화면 활성화 시 C군 센서 리스너가 등록되며, 중단/이탈 시 즉시 해제됨.
  - 뒤로가기 또는 [중단] 버튼 탭 시 C군에 `Aborted` 이벤트를 전달하고 진행 중인 유지 타이머를 초기화한 후 이전 화면(`home`)으로 복귀.
  - 퍼즐 재진입 시 이전 진행 유지 타이머는 초기화되며 해당 퍼즐의 1구간부터 다시 시작.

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
- **저장 로드 및 복원 기능의 책임 구분 (Local Startup Load vs Continue Restore)**:
  - **앱 시작 시 로컬 저장 로드**: `AppNavigation` 시작 시 `repository.loadInitialData()`가 자동으로 로컬 DataStore 저장을 로드하여 `SaveCheckStatus` (`HasSave` / `NoSave` / `Error`)를 결정함.
  - **로비 Continue 이어하기 버튼**: 클라우드/계정 동기화 복원 요청용으로 설계됨. 외부 복원 제공자가 전달한 검증된 목적지(`targetRoute`) 수신 시에만 이동하며, 미연동 시 `LobbyActionStatus.ActionFailed` 에러 상태를 표출하고 로비에 머무름 (UI 단에서 임의로 `HOME`/`INTRO`를 추측하지 않음).
- **구현 사실 (UI/Navigation Layer)**:
  - `TitleSignInScreen` 및 `LobbyScreen` Composable, `TitleLobbyState`, `TitleLobbyViewModel`, `SignInStatus`, `SaveCheckStatus`, `LobbyActionStatus` 불변 상태 모델 구현 완료.
  - New Game 덮어쓰기 확인 대화상자, 로컬 저장 손상 시 복구 리셋 대화상자(Reset Save & Recover), 리셋 성공 토큰 기반 UI 상태 초기화 연동 구현 완료.
  - `BuildConfig.DEBUG` 전용 개발용 우회 로그인 진입점 지원.
- **A군 데이터 계약 요청 (Group A Contract Request)**:
  - 현재 B군 UI 단에서는 첫 메시지 읽음·수신 시각을 `rememberSaveable` 메모리 상태로 보유함.
  - 앱 완전히 종료 후 재실행 시 첫 메시지 읽음 상태가 유지되도록 A군의 `story/ProgressData` 및 `ProgressState`에 `firstMessageIsRead: Boolean` 및 `firstMessageArrivedAtMillis: Long?` 영속 저장을 요청함.
- **연동 대기 사항 (External Integration Pending)**:
  - **실제 Google Sign-In / Firebase Auth**: `requestSignIn` 콜백에 실제 Google SDK 연동 필요.
  - **계정별 저장 / 클라우드 동기화**: `performContinueRestore` 콜백에 계정 귀속 클라우드 복원 제공자 연동 필요.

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

## 4. 판정 상태 형식 (C → B2·A2, 담당 C)
B2가 화면에 그리는 상태:
- 상태: 대기 / 진행 / 목표 이탈 / 유지 중 / 성공 / 중단 / 미지원
- 현재 단계와 전체 단계 수 (예: P1 2/3, P3 링 1/3)
- 진행률 0~1 (P2 게이지, 유지 시간 진행)
- 힌트: 없음 / 방향(왼쪽·오른쪽) — 무진전 조건 충족 시
- 경고: 없음 / 과도한 흔들기 / 기기를 세워 주세요
A2가 받는 것: 2절의 성공 이벤트만. 상태 값으로 진행을 바꾸지 않는다.
애니메이션 종료는 어떤 이벤트도 만들지 않는다.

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
- 진행 중 회차의 기기 간 이어하기는 첫 범위에서 제외한다. 로그인 전/계정 전환 귀속 및 공개 프로필 범위는 미정이다.
- RecoveredFromCorruption 복구 경로 부재는 기존 별도 이슈이며 이번 모델에서 수정하지 않는다.

## 7. 비필수 과제 결과 이벤트 (C → A·계정 저장 담당)
비필수 과제(위치, 날씨, QR) 완료 시 C군이 발송하는 이벤트 정의:
- `OptionalTaskEvent` (sealed type, `judge/`에 정의):
  - `LocationClueCompleted`: 이번 회차(current run) 범위의 위치 단서 완료
  - `WeatherClueUnlocked`: 계정(account) 범위의 영구 날씨 단서 해금 (소모되지 않음)
  - `ExternalRecordLinked(otherUid: String)`: 계정(account) 범위의 영구 타인 기록 연동
- 발송 규칙: C군은 성공 조건 만족 시에만 이벤트를 발송하며, 실패 시에는 아무것도 발송하지 않는다.
- 중복 처리: 동일 이벤트 수신 시 중복 처리 및 멱등성 보장은 수신측(A 및 계정 저장 담당)의 책임이다.
- 임시 싱크: A군의 회차 저장소 및 계정 저장소가 main에 반영되기 전까지 C군은 이 이벤트를 임시 싱크(temporary sink)로 전달한다.
- 디버그 테스트 입력: 디버그 전용 테스트 입력은 실제 기록과 구별되어야 하며, 구체적인 방법은 계정 저장 담당자와 합의한다.
