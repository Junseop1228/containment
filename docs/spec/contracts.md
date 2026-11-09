# 군 간 연결 규약

이 파일의 형식을 바꾸는 변경은 같은 PR에서 이 파일을 함께 고치고, 영향 받는 군 담당자의 리뷰를 받는다.
상태: 2절은 A군 WIP 연결 제안(B·C군 리뷰 전), 3·4절은 C군 제안(확정 대기), 1절은 담당 군 작성 대기.

## 1. 화면 경로 (B1-02, 담당 B) — 작성 대기
- 필요한 화면: 도입, 설정, 초기화 오류, 튜토리얼(흔들기), 퍼즐, 기록 열람, 가상 Messages 앱, 홈, 게임 내 앱, 최종 선택, 엔딩
- 정할 것: 경로 이름, 화면 간 전달 인수, 뒤로가기·퍼즐 중단 규칙, 알림 탭 시 진입 경로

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
- **단일 저장 파일 및 타비의 타입 키 저장**:
  - 저장소 파일(`progress_data`)에 대해 앱 내 단일 `ProgressRepository` 인스턴스를 공유한다.
  - 정규식 JSON 파싱을 제거하고 Preferences DataStore의 타입 키(`schema_version`, `tutorial_completed`, `p1_completed`, `first_record_viewed`, `pending_messages`)를 사용한다.
  - 메시지 대기열은 콤마(`,`) 구분 문자열로 순서를 보존하며, 여러 키는 단일 `dataStore.edit` 블록에서 원자적으로 갱신한다.
- **초기 복원 대기 (Ready Barrier)**:
  - B군 UI 및 C군 센서는 `repository.initializationState`가 `InitializationState.Ready` 또는 `InitializationState.RecoveredFromCorruption`이 되기 전에는 퍼즐 조작 및 이벤트 발송(`dispatch`)을 시작해서는 안 된다.
  - 준비 전 `dispatch` 호출 시 `ProgressEventResult.Rejected(Prerequisite.NOT_INITIALIZED)`를 반환하며, 이는 유실 방지가 아닌 호출자 상태 미준수 거부이다.
- **미배포 WIP 구형 JSON 형식 감지 및 복구**:
  - 미배포 WIP 단계의 구형 JSON 키(`progress_data`) 감지 시 `LegacyDataFormatException`을 발생시켜 `InitializationState.Error` 상태로 진입하며 원본을 자동 덮어쓰지 않는다.
  - 사용자는 `resetNewGame()`을 호출하여 구형 키를 제거하고 새 게임으로 초기화하여 정상 복구할 수 있다.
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