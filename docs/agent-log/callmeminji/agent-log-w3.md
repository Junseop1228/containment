# Agent Log — Week 3

- Member: 홍민지 (callmeminji)
- Period: 2026-11-21 ~ 2026-11-27
- Model(s) used: Android Studio에서 Codex 사용. 표시 모델명 및 reasoning 설정은 미확인(TODO(user)).

## P2 저장 확인 및 P3 저장 호환 검토 / TASK-A2-03, TASK-A3-01·02 관련 (2026-11-21)

### Purpose of agent use

중단된 P2 작업과 이후 작성된 v6 호환 변경을 보존하고, 11월 23일 미팅의 P2 → 녹음 확인 → 갤러리 안내 → 재실행에 필요한 A/B군 연결을 확인했다.

### Key prompts

1. Git과 현재 파일을 확인하고 기존 변경을 보존. 같은 origin이면 fetch 후 비교. 브랜치 이동, stage, commit, push, 병합 금지.
2. P2 완료와 rec_01 명시적 확인을 분리하고 해당 회차의 저장 확인, 읽기 실패·취소·재시도, P3 키 호환을 확인. UI·Navigation·센서·본문·에셋 수정 금지.
3. Android Studio의 Codex로 계속하고, 확인 가능한 모델과 reasoning 정보만 기록.

### What the agent changed and verified

- 시작 상태는 upstream 없는 `feature/p3-storage-compat`의 `842dbd2`. 같은 HEAD의 P2 커밋은 `origin/feature/p2-run-progress`에도 있었다. 기존 로컬 v6 구현·테스트·w2 이력 및 미추적 Gradle 파일 보존.
- 이번 Codex는 P2SaveConfirmationTest에 취소 후 읽기 실패/회복 검사를, P2StorageTest에 기존 v5 파일의 사실·큐 승격 및 재개방 검사를 추가했다. 운영 코드 변경 없이 contracts.md의 UI·저장 인계와 verification.md의 검증 결과를 갱신했다.
- 현재 v6 작업 트리에서 P2·P3 저장·Repository/Codec·이전 회차/새 게임·대화 해금 관련 10개 클래스와 `:app:assembleDebug` 성공(exit 0 / 2m 25s). 이전 Codex의 v5 결과는 w2와 기존 verification.md에 있다.
- fetch 후 `origin/main` 4b4b394(PR #26)와 팀원 P3 브랜치 c232f88을 비교했다. 원격에 P2·녹음기·갤러리 화면이 있고 로컬에는 B군 연결이 필요하다. v6 저장 파일 테스트를 통과했으며 팀 통합·실기기 시연은 미실행.

### Errors and manual fixes

빌드에서 기존 deprecation 경고가 출력됐다. 빌드 환경 설정 변경이나 사용자 수동 수정은 없었다. 변경과 이 기록은 제출 전 사용자 리뷰 대상이다.

## 계정별 로컬 저장 및 검증 / TASK-A2-03, TASK-A3-01·02, TASK-B1-06·07 (2026-11-23)

### Purpose of agent use

계정별 로컬 저장 구현, 로비 완료 회차 제어, 게스트 귀속 중단 복구 및 동의 검증, 늦은 요청 차단, P3 모순 저장 보호 기능을 완성하고 검증했다.

### Key prompts

1. AccountLocalSaves.select()에서 동의 검사를 복구해줘. 일반 select(session)으로 해당 계정이 ConsentRequired가 된 뒤, 현재 인증 UID·세션과 대기 중인 동의 요청이 모두 일치할 때만 게스트 저장을 귀속해줘. Inactive에서 consent=true를 직접 주는 호출, 취소·로그아웃·계정 전환 뒤 도착한 옛 동의는 무시해야 해.
2. 임시 파일로 게스트 귀속의 두 중단 지점(① 귀속 예약 후 대상 저장 쓰기 전, ② 대상 쓰기 후 귀속 확정 전)을 검증해줘.
3. 로비 직접 호출 테스트를 인증 대역의 일반 UID(development=false) 경로로 검증해줘. 완료 회차 Continue는 이동·회차 변경이 없어야 해. New Game은 쓰기를 보류한 동안 이동하지 않고 성공 후에만 INTRO로 이동하며, 실패하면 디스크의 완료 이력이 보존돼야 해. 테스트 대역을 사용해줘.
4. 작업 기록을 callmeminji의 agent-log-w3.md로 옮기고 날짜를 2026-11-23으로 바로잡아줘.

### What the agent changed and verified

- `AccountLocalSaves`: `select(session, consent = true)` 시 `mutableState.value`가 `ConsentRequired(session)` 상태와 일치할 때만 게스트 귀속을 진행하도록 동의 검사를 복구. Inactive에서 직접 consent=true 호출 및 취소·계정 전환 후 도착한 구 동의 요청 무시 보장. `close()`를 추가하여 DataStore 리소스 해제 및 재시작/테스트 간 충돌 방지.
- **게스트 귀속 중단 복구 검증 (`AccountLocalSavesTest`)**:
  - 중단 지점 ① (귀속 예약 후 대상 저장 쓰기 전) 및 ② (대상 쓰기 후 귀속 확정 전) 임시 파일 테스트 추가.
  - 동일 계정 재접속 시 전체 v6 저장 복구, 타 계정의 게스트 탈취 불가, 기존 대상 저장 덮어쓰기 방지 검증.
  - Inactive 직접 consent 호출 무시, 취소/계정 전환 후 도착한 옛 동의 요청 무시 테스트 추가.
- **로비 직접 호출 및 완료 회차 검증 (`TitleLobbyViewModelTest`)**:
  - 일반 UID (`development = false`) 인증 대역 경로로 검증.
  - 완료 회차 `continueLocalGame(ready)` 호출 시 내비게이션 및 회차 변경 없음 확인.
  - 제어 가능한 `ControllableProgressStorage` 테스트 대역을 적용하여 `startLocalGame(ready, overwriting = true)` 시 쓰기 보류 동안 이동하지 않고, 성공 후에만 `INTRO`로 이동하며, 실패 시 디스크 완료 이력이 보존됨을 검증.
- `app/google-services.json` 파일 존재 여부 확인 (`Test-Path` 확인, 파일 미존재).
- `:app:testDebugUnitTest` (217개 JVM 단위 테스트 전체 통과) 및 `:app:assembleDebug` (빌드 성공).

### Errors and manual fixes

- DataStore 파일 인스턴스 중복 생성을 막기 위해 `AccountLocalSaves.close()`로 스코프 취소를 연결.
- `delay(100)` 및 `setWritable(false)` 파일 읽기 전용 설정 대신 `CompletableDeferred` 기반의 명시적 쓰기 보류/실패 제어 테스트 대역을 도입.

### 인수 후 재검증 (2026-11-23)

- 프롬프트 요약: 기존 미커밋 변경을 보존하고 멈춘 테스트부터 확인한 뒤, 게스트 귀속 동의·중단 복구와 일반 UID의 완료 회차 Continue·New Game만 보완해 전체 테스트와 디버그 빌드를 검증한다.
- 실행 중인 JVM 스택에서 `testViewModel_StartLocalGame_OnCompletedRun_WithNormalUid_WriteFailure_DoesNotNavigateAndPreservesHistory`를 확인하고 이 worktree의 멈춘 테스트 워커만 종료했다. 직전 XML의 revision 충돌은 이전 초기화 방식에서 발생했다. 현재 초기화는 `installIfEmpty`를 사용한다.
- 단독 재현에서 계정 저장은 Ready에 도달했지만 실패 상태 대기가 5초 후 끝났다. 저장 팩토리가 계정 뒤에 게스트도 열어 마지막 대역을 덮어썼다. 계정 파일 이름으로 정확한 쓰기 대역을 선택하고, 저장 상태와 로비의 계정 사용 가능 상태를 함께 확인했다. 쓰기 진입·해제를 분리하고 대기와 정리에 제한 시간을 적용했다.
- 일반 UID에서 완료 회차 Continue의 직접 호출 차단, 쓰기 완료 후 INTRO 이동, 실패 시 이동 차단 및 디스크의 완료 이력 보존을 검증했다. 게스트 귀속의 두 중단 지점에서는 복구된 전체 v6 스냅샷을 비교했다. 기존의 오래된 동의 차단 테스트도 통과했다.
- 멈췄던 테스트 단독 통과 후 기본 옵션으로 `:app:testDebugUnitTest :app:assembleDebug`를 실행했다. BUILD SUCCESSFUL (15초), XML 기준 221개 통과, 실패·건너뜀 0개. 위 217개는 이전 시점의 결과다. 기존 Android Studio JBR을 명령 세션에서 사용했다.
- 실기기 TODO(user). 게스트 진행 후 일반 계정 로그인에서 귀속 취소·확인을 각각 확인하고, 로그아웃 후 다른 계정과 원래 계정에 차례대로 로그인해 진행·이력이 분리되는지 확인한다. 완료 회차에서 Continue 차단, New Game 후 INTRO 이동과 재실행 후 이력 보존을 확인한다. 회전·백그라운드 복귀 중 이동이 한 번만 발생하는지도 확인한다.
- 도구: Android Studio 연동 Codex. IDE 표시 모델명은 TODO(user). JUNU 로그는 잘못 추가된 끝 빈 줄만 정리했다.

### 동일 UID 재로그인 후 게스트 귀속 동의 검증 (2026-11-23)

- 요청 요약: A 계정의 첫 동의창을 보관하고 로그아웃한 뒤 같은 A 계정으로 로그인한다. 이전 창의 확인을 무시하고 현재 창에서 한 번만 귀속되는지 검증한다.
- 저장 계층은 동의 요청마다 고유 ID를 발급하고, mutex 안에서 화면이 전달한 요청 객체와 현재 대기 중인 요청 및 세션이 일치하는지 검사한다. B군 승인 범위인 `TitleLobbyViewModel.kt`의 전달 호출부와 A/B 연결 규약을 갱신했다.
- `testSameUidRelogin_RejectsOldGuestConsentAndImportsOnce` 단독 통과(14초). 이전 요청 전달 후 두 번째 요청, 게스트 원본, 미귀속 상태를 확인했다. 두 번째 요청만 전체 저장을 귀속하며 재전달은 계정 파일이나 귀속 정보를 변경하지 않는다.
- 기본 옵션 `:app:testDebugUnitTest :app:assembleDebug` 1회 성공(5초). XML 기준 222개 통과, 실패·건너뜀 0개. 실제 로그인/로비 화면은 실기기 미검증.
- 이 worktree의 최신 `Test-Path app/google-services.json` 결과는 `True`다. 설정 파일 내용은 열지 않았다.
- 도구는 Android Studio 연동 Codex. IDE 표시 모델명은 TODO(user).


[System Notification] Background shell session 'shell-25' (`$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio1\jbr'; .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`) finished with exit status 0. Full output was saved to `C:\Users\giyom\.android\studio\agent\conversations\containment-a28820282cd3be7bba9334956636e2\109b8fd1-f1d2-4099-87c9-116c04885fe3\session\agent\shell-logs\shell-25.log`. Call `interact_shell` with `sessionId="shell-25"` and `action="status"` if you need to inspect its final output.

## 계정별 서버 백업 1차 / A3 후속 (2026-11-23)

### Purpose of agent use

확정된 v6 저장을 팀 백업 필드로 변환하고, 앱 재실행 후 같은 미확인 요청을 복원하도록 구현한다.

### Key prompts

1. 인증 UID와 로컬 소유자를 분리하고 진행 중 사실, 완료 참조, 완료 당시 사실·점수·엔딩·시각을 팀 필드명으로 보존해줘.
2. 완료 후 새 게임·앱 종료·재실행, 서버 반영 후 응답 유실, A/B 계정 격리를 임시 파일과 서버 대역으로 검증해줘.

### What the agent changed and verified

- `GameBackupPayload`의 v6 매핑과 `AccountGameBackup`의 요청 기록을 추가했다. UID·로컬 소유자·저장 출처별 미확인 요청을 먼저 복원하며, 서버 확인 후 다음 스캔에서 최신 확정 디스크와 이력 차이를 다시 계산한다.
- `ProgressRepository.readBackupSnapshot()`은 직렬 경로에서 디스크만 읽는다. Continue는 기존 로컬 복원 경로를 사용한다. 인수인계 문서의 서버 필드명을 구현과 맞췄다.
- `AccountGameBackupTest` 3개 통과. 별도 요청이 없던 종료 직후의 복구, 완료 요청 응답 유실 뒤 동일 요청 확인 및 새 회차 반영, A/B 격리, 미확정 메모리 배제를 임시 Preferences 파일과 서버 대역으로 검증했다.
- 기본 옵션 `:app:testDebugUnitTest :app:assembleDebug` 1회 성공(36초). XML 기준 225개 통과, 실패·건너뜀 0개.
- 후속은 Firestore 트랜잭션·보안 규칙 및 Emulator 검증, 앱 인증 수명의 백업 예약·취소, 네트워크 재시도와 대량 이력 처리다. 실기기와 운영 서버는 미검증이다.

### Errors and manual fixes

- 첫 실행에서 오프라인 복구 fixture의 대화 선택이 빠져 완료 명령이 거절됐다. 기존 과거 회차 fixture를 이용해 준비 데이터를 수정했다. 사용자 수동 수정은 없었다.
- 도구는 Android Studio 연동 Codex. IDE 표시 모델명은 TODO(user).

## 계정별 서버 백업 Firestore 전송 / A3 후속 (2026-11-23)

### Purpose of agent use

기존 백업 매핑과 영속 요청을 사용하는 Firestore 트랜잭션을 추가하고, Android SDK 및 Auth·Firestore Emulator로 실제 전송을 검증한다.

### Key prompts

1. 트랜잭션에서 인증 UID·세션·기준 버전·저장 출처·로컬 owner를 검증하고, 완료 참조와 이력을 함께 반영해줘.
2. Emulator에서 정상 저장, 동일 요청 재전달, 두 클라이언트 경쟁, 다른 계정 거절과 부분 쓰기 방지를 검증해줘. 앱 시동·로그인 자동 업로드와 운영 배포는 제외해줘.

### What the agent changed and verified

- `FirestoreGameBackupRemote`는 주입받은 SDK로 세션을 최초 호출과 트랜잭션 시도마다 확인한다. 기존 이력을 정확히 비교하고 동일 요청은 기존 영수증을 반환한다. 기준·내용 충돌은 기존 데이터를 보존하며, 권한·네트워크 오류는 SDK 실패로 전파한다. 계정 로그인 및 Continue 경로는 기존대로 사용한다.
- Emulator 전용 `firebase.backup-emulator.json`과 `firestore.backup-emulator.rules`를 추가했다. 기존 users 프로필 규칙을 복사해 유지하고 백업 경로에만 검증 규칙을 추가했다. 기본 Firebase 구성이나 운영 규칙 파일은 변경하지 않았다.
- **Emulator 실제 실행**: Firebase CLI 15.37.0, Firestore Emulator Standard v1.22.0, 프로젝트 `demo-containment-backup`, Pixel 9 Pro Android 15 AVD. `emulators:exec --config firebase.backup-emulator.json --project demo-containment-backup --only auth,firestore`에서 `:app:connectedDebugAndroidTest`를 `FirestoreGameBackupEmulatorTest` 및 `backupEmulator=true` 인자로 실행했다. 3개 통과, 실패·건너뜀 0개. 완료 참조와 이력 원자성, 재요청 무쓰기, 이력 불일치·다른 출처 충돌, 동일 버전 경쟁, B→A 접근 거절과 배치 부분 쓰기 방지를 확인했다.
- **JVM 및 빌드**: 기본 옵션 `:app:testDebugUnitTest :app:assembleDebug` 1회 성공(7초). XML 기준 JVM 225개 통과, 실패·건너뜀 0개.
- 운영 Firebase, 실기기, 자동 예약·취소 및 대량 이력 처리는 이번 검증 범위 밖이다.

### Errors and manual fixes

- Windows Firebase CLI의 테스트 명령이 상대 Gradle 래퍼를 찾지 못해 절대 경로를 사용했다. Android 평문 정책으로 Auth Emulator 접속이 막혀 디버그에서 `10.0.2.2`만 허용했다. 클라이언트별 가상 API 키로 Auth Emulator SDK 캐시를 분리했다. 최종 재실행은 성공했다.
- 도구는 Android Studio 연동 Codex. IDE 표시 모델명은 TODO(user).

## 계정별 서버 백업 자동 예약 / A3 후속 (2026-11-23)

### Purpose of agent use

앱의 Ready 선택과 게임 저장 성공을 자동 백업으로 연결하고, Auth·Firestore Emulator를 주입한 실제 저장 경로로 검증한다.

### Key prompts

1. Ready에서 미확인 요청을 먼저 복원하고 이후 확정 디스크 저장으로 백업을 예약해줘. 전송 중 새 저장도 반영하고 실패가 로컬 플레이를 막지 않게 해줘.
2. 계정 전환·로그아웃에서 이전 작업을 취소하고, 일시 오류만 재시도해줘. 통합 테스트는 백업 API를 직접 호출하지 말고 앱의 진행 변경으로 서버 갱신을 확인해줘.

### What the agent changed and verified

- `ProgressRepository`의 디스크 확정 revision을 `AccountLocalSaves`의 Ready 수명에 연결했다. 전송기가 명시적으로 주입된 경우에만 `AutomaticGameBackup`이 기존 저널과 `syncOnce()`를 실행한다. 앱 기본 생성 경로에서는 운영 업로드를 비활성으로 유지한다.
- Ready 전환은 이전 작업을 취소한다. 일시 오류에는 1초부터 60초까지 지연을 늘리고, 권한 오류·충돌은 해당 Ready 세션의 자동 시도를 종료한다. 전송이 확인되면 최신 디스크를 다시 읽고, 실패한 저장은 확정 revision을 발행하지 않는다.
- **Emulator 실제 실행**: `demo-containment-backup`의 Auth·Firestore를 주입해 Android 15 AVD에서 `FirestoreGameBackupEmulatorTest` 4개 통과, 실패·건너뜀 0개. 새 테스트에서 기존 `TitleLobbyViewModel`의 로그인 성공 경로와 튜토리얼 저장 이벤트로 같은 회차의 진행·revision이 서버에서 갱신되는 것을 확인했다. 테스트는 `syncOnce()`나 `submit()`을 직접 호출하지 않았다.
- **JVM 및 빌드**: 최종 기본 옵션 `:app:testDebugUnitTest :app:assembleDebug` 성공(12초). XML 기준 JVM 228개 통과, 실패·건너뜀 0개. 기존 재실행·계정 격리를 재검증했고, 전송 중 저장, 동일 요청 재시도, 세션 취소 및 권한·충돌 중지를 추가 확인했다.
- 실기기와 운영 Firebase는 미검증이다. 대량 이력 분할은 후속으로 남겼다.

### Errors and manual fixes

- 첫 JVM 실행에서 개발 세션이 생성한 게스트 파일로 인해 B에 귀속 대기가 발생했다. 개발 세션 검증을 계정 전환 뒤로 옮겼다. 순수 JVM 권한 오류는 Android `SparseArray`에 의존하는 SDK 예외 대신 `SecurityException` 대역으로 모델링했다. 실제 SDK 권한 거부는 Emulator에서 별도 검증했다.
- 도구는 Android Studio 연동 Codex. IDE 표시 모델명은 TODO(user).

## 계정별 서버 백업 완료 이력 분할 / A3 후속 (2026-11-23)

### Purpose of agent use

대량 완료 이력을 여러 Firestore 트랜잭션으로 나누고, 앱 종료나 서버 응답 유실 뒤에 동일 요청부터 이어간다.

### Key prompts

1. 기존 요청 저널과 `syncOnce()`를 재사용하고, 완료된 현재 회차의 참조와 누락 이력은 같은 트랜잭션에서 반영해줘.
2. 작은 한도로 첫 분할 성공, 다음 분할 반영 직후 응답 유실, 새 게임과 앱 재실행을 검증해줘. 기본 APK 운영 백업은 비활성으로 유지해줘.

### What the agent changed and verified

- 새 요청은 누락 이력을 최대 5건씩 선택한다. 현재 완료 참조가 미확인이라면 우선 포함하고 이후 분할에서도 기존 참조를 검증한다. 이력당 최대 3회 및 완료 참조 1회의 규칙 접근을 합쳐 최대 16회다. v6 저장의 크기와 회차 필드 제약도 인수인계 문서에 기록했다.
- 저널이 남아 있으면 신규 분할 한도보다 먼저 기존 ID·기준 버전·내용을 복원한다. 확인 뒤 최신 디스크에서 다음 분할을 계산한다. 기본 APK의 백업 활성화 경로와 Firebase 설정·규칙은 그대로 두었다.
- **관련 JVM**: `AccountGameBackupTest`와 `AutomaticGameBackupTest` 7개 통과(27초). 응답 유실 뒤 동일 요청의 재전달이 서버 버전을 늘리지 않았고, 남은 이력과 새 회차의 최신 진행까지 반영했다. 재실행 시 한도를 2건에서 1건으로 바꿔도 기존 미확인 2건 요청 내용이 그대로였다.
- **Auth·Firestore Emulator**: `demo-containment-backup`, Android 15 AVD에서 `FirestoreGameBackupEmulatorTest` 5개 통과, 실패·건너뜀 0개. 한 건씩 총 세 트랜잭션을 실행하고 매 커밋 직후 완료 참조 및 이력의 실제 서버 내용을 확인했다.
- **전체 JVM 및 빌드**: 기본 옵션 `:app:testDebugUnitTest :app:assembleDebug` 1회 성공(12초). XML 기준 JVM 229개 통과, 실패·건너뜀 0개. 실기기와 운영 Firebase는 미검증이다.

### Errors and manual fixes

- 이번 분할 검증에서 실패나 사용자 수동 수정은 없었다.
- 도구는 Android Studio 연동 Codex. IDE 표시 모델명은 TODO(user).
## PR #29 — 저장 계약 복원과 비필수 과제 인계

- Model(s) used: Android Studio의 Codex. IDE 표시 모델명은 TODO(user).

### Purpose

PR #29에서 빠진 v6 저장 계약을 복원하고, 비필수 과제 판정과 계정 저장의 담당·연결 범위를 맞춘다.

### Key prompts

1. 기존 통합 작업을 보존하고 PR #29 최신 헤드의 별도 worktree에서 문서만 수정한다.
2. main의 7~10절을 복원하고 비필수 과제를 11절로 옮긴다. 요청 시점 회차·계정 귀속, 중복 방지, 공개 QR 계약을 명시한다.

### Changes and verification

- `contracts.md`의 저장 계약과 신규 11절, 팀 규칙·태스크·센서 명세의 담당 및 참조를 정리했다.
- 이벤트 식별자와 저장 수신부, 영구 원장, 공개 QR 조회는 후속 연결 요구사항이다. main 원문과 절 참조를 대조하고 `git diff --check`로 공백을 검사했다. Gradle 테스트·빌드 및 실기기 검증은 실행하지 않았다.

### Errors and manual fixes

- 원격 원문 조회 출력이 잘려 범위를 나눠 다시 읽었고, 범위 접합부의 줄바꿈을 보정했다. 사용자 수동 수정은 없었다.

## Firestore 자동 백업·플레이 통계 공유본 (2026-11-25)

- **목적·요청**: `containment-account-backup-stats`를 `ef5c17d` 기준으로 생성해 자동 백업과 통계 조회만 분리하고 기존 성공 저장 API를 유지한다.
- **선별 파일**: `AppNavigation.kt`의 AppContainer 전송기 주입, `FirestoreGameBackupRemote.kt`의 경합 처리, `FirestoreGameBackupEmulatorTest.kt`와 debug 루프백 설정, 세 통계 모듈(`play-stats*.mjs`) 및 세 검증 스크립트(`test-play-stats*.mjs`). 원본과 기존 handoff worktree는 수정하지 않았다.
- **이 worktree의 실행**: 관련 JVM 14개, 운영 CLI 대역 4개, Firestore 경합 단독 1개 통과. `test-play-stats-backup-flow.mjs`의 Android·CLI 두 단계가 통과했다. 새 회차로 current가 바뀐 뒤에도 같은 완료 이력과 신뢰 7·통제 10, `LAST_WORDS` 1회를 확인했다.
- **빌드 제한**: 기본 `:app:assembleDebug`는 `app/google-services.json`이 없어 `:app:processDebugGoogleServices`에서 중단됐다. 해당 리소스 생성만 제외한 JVM 및 Emulator용 앱·테스트 APK 빌드는 통과했다. 운영 접근, 설정 파일 열람·복사, 앱 데이터 초기화는 하지 않았다.
- **기본 빌드 재검증**: 이후 이 worktree에서 `Test-Path app/google-services.json`이 `True`였고, 작업 제외 옵션 없이 `:app:assembleDebug`가 성공했다. 테스트는 반복하지 않았다.
- **이전 검증과 구분**: 원본에서 확인한 Emulator 전체 클래스 및 기본 빌드는 이번 분리본 실적으로 집계하지 않았다.
- Android Studio 연동 Codex를 사용했다. IDE 표시 모델명은 TODO(user).

## 계정 게임 저장 Firestore 규칙 배포 준비 / A3 후속 (2026-11-26)

### Purpose of agent use

계정별 게임 백업 쓰기 권한을 배포 전에 로컬에서 검증한다.

### Key prompts

1. 기본 배포 설정과 백업 Emulator 설정을 구분하고, 프로필 접근을 유지하면서 게임 저장 두 경로의 규칙을 준비해줘.
2. 기본 설정에서 검증한 규칙과 테스트만 공유하고 운영 배포 여부를 기록해줘.

### Changes and verification

- `firestore.rules`에 본인 계정의 현재 저장 및 최초 완료 이력 생성 조건을 추가했다. 서버 버전 증가, 완료 참조 및 이력의 원자적 저장을 검사한다.
- 기본 `firebase.json`으로 로컬 Auth·Firestore Emulator(`demo-containment-users`)를 실행했다. 기존 프로필 규칙 검증 19개, `scripts/test-game-backup-rules.mjs`의 게임 백업 검증 23개가 통과했다.
- 운영에는 미배포이며 실제 운영 규칙과 데이터는 미확인이다.

### Errors and manual fixes

- 규칙 검증 실패나 사용자 수동 수정은 없었다.
- Android Studio 연동 Codex를 사용했다. IDE 표시 모델명은 TODO(user).
