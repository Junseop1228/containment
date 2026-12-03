# 로그인 이후 계정별 저장 연결 인수인계

2026-11-22 기준. TASK-B1-06 Google 인증과 TASK-B1-07 사용자 문서 저장의 후속 작업이다. A군은 `story/`·`save/`의 저장 기능을, B군은 로비·Navigation의 연결과 사용자 확인 화면을 맡는다. 아래 연결안은 A·B 리뷰 후 확정하며 A군 태스크 ID는 담당자가 배정한다.

## 현재 확인된 동작

- 사용자가 실제 Google 로그인 및 Firestore `users/{uid}` 저장 성공을 확인했다.
- `users`에는 인증 UID와 선택적 표시 이름만 merge 저장한다. 영구 단서·게임 저장·엔딩은 이번 PR에서 업로드하지 않는다.
- 실제 계정의 New Game / Continue / 복구 리셋은 비활성화돼 있다. 현재 `canUseLocalSave`는 개발 세션만 허용한다. 로그인 후 New Game을 누를 수 없는 현상은 이 제한으로, Firebase 오류가 아니다.
- 현재 앱은 기기 공용 `progress_data`와 단일 `AppContainer` Repository를 사용한다. `LocalRunOwner.id`는 로컬 식별자이며 Firebase UID가 아니다.
- 기준 main `85ef16b`의 저장 형식 v6는 현재 회차, 도입 메시지 읽음, P1~P3 진행과 기록 열람, 순서 있는 메시지 대기열, 대화/특별 선택, 조건 근거, 시작 당시 발견 엔딩, 규칙 버전, 완료 회차 전체 사실과 점수, revision, 마지막 새 게임 요청 영수증을 보존한다.

## 1단계 A군 계정별 로컬 저장

### 1. 저장 귀속과 상태 API

- [ ] Firebase UID와 기존 로컬 owner ID의 연결을 별도로 영속 저장한다. 기존 `LocalRunOwner.id`를 UID로 바꾸지 않는다.
- [ ] 계정별 준비 상태를 노출한다. 예: 확인 중 / 기존 저장 귀속 동의 필요 / 준비 완료 / 오류. 이름과 타입은 A·B 계약 리뷰에서 확정한다.
- [ ] 준비 완료 결과에는 해당 UID와 회차를 식별할 수 있는 정보를 포함한다. 다른 계정 또는 오래된 요청의 완료를 재사용할 수 없어야 한다.

### 2. 비로그인 저장의 일회 귀속

- [ ] 기존 저장이 있으면 B군 확인 화면에서 사용자가 명시적으로 동의한 뒤 최초 계정에만 귀속한다. 취소하면 원본과 미귀속 상태를 보존한다.
- [ ] 진행 중 회차와 완료 이력, 큐, 선택, 조건, 규칙 버전, revision, 새 게임 요청 영수증을 포함한 전체 스냅샷을 이전한다. 이전 중 실패하면 원본을 유지하고 재시도해도 중복 귀속되지 않게 한다.
- [ ] 해당 계정에 기존 저장 또는 서버 백업이 있으면 자동 덮어쓰거나 임의 병합하지 않는다. 충돌 상태를 보고하고 사용자 선택 정책을 별도 확정한다.
- [ ] 기존 비로그인 저장이 없는 새 계정에는 새로운 로컬 저장과 회차를 준비한다. 이를 타인 계정의 공용 저장으로 대체하지 않는다.

### 3. 계정 전환과 작업 수명주기

- [ ] UID별 저장 경로와 Repository 선택 API를 제공한다. 계정 A → 로그아웃 → 계정 B → 계정 A에서 각자의 진행과 완료 이력이 복원돼야 한다.
- [ ] 전환 전에 진행 중 쓰기의 성공/실패/취소 결과를 정리하고, 기존 worker와 DataStore 수명을 안전하게 관리한다. 같은 파일에 DataStore를 중복 생성하지 않는다.
- [ ] 모든 비동기 결과를 UID·run ID와 대조한다. 이전 계정·이전 회차의 늦은 성공 이벤트/저장/리셋 결과가 새 계정 진행을 변경하지 못하게 한다.

### 4. New Game과 Continue 제공자

- [ ] New Game은 귀속 완료된 현재 계정 저장에서만 실행한다. 새 run ID를 만들고 현재 회차만 초기화하며 완료 이력과 계정 누적은 보존한다.
- [ ] 기존 새 게임 request ID/expected run ID 검증과 revision 충돌 검사를 유지한다. 디스크 저장 성공 후에만 새 회차 준비 완료를 반환하고, 실패 시 기존 확정 저장을 유지한다.
- [ ] Continue는 로컬의 검증된 진행 사실과 현재 회차 상태를 바탕으로 복원 목적지를 제공한다. UI가 임의로 HOME/INTRO를 고르지 않게 한다. 완료 회차의 복귀 정책은 B군과 합의한다.
- [ ] 읽기 실패·손상·미지원 스키마를 빈 저장으로 간주하지 않는다. 새 게임 또는 로그인으로 기존 데이터를 조용히 덮어쓰지 않는다.

## 1단계 B군 후속 연결

- [ ] A군의 계정별 저장 준비 상태를 로비 상태와 연결한다. `users` 문서 저장 성공을 게임 저장 귀속 성공으로 간주하지 않는다.
- [ ] 기존 비로그인 저장 가져오기 확인/취소와 충돌·오류·재시도 화면을 제공한다.
- [ ] `canUseLocalSave`의 개발 세션 전용 조건을 해당 UID의 저장 준비 완료 조건으로 대체한다. UI 버튼뿐 아니라 상태 홀더의 작업 진입 검사도 함께 변경한다.
- [ ] `AppContainer`의 공용 Repository 선택을 A군 API와 연결하고, Continue의 미연결 콜백을 실제 로컬 복원 제공자로 대체한다.
- [ ] New Game 저장 성공 후에만 INTRO로 이동하고 기존 완료 이력은 남기는지 검증한다. 백그라운드 완료는 RESUMED 이후 한 번만 이동한다.

## 2단계 서버 백업

Continue는 확정 로컬 저장을 사용한다. 실제 계정 로그인과 기존 세션 복구 시 저장 준비에서 서버 current와 엔딩 이력을 재조회한다. 백업 성공 저널은 조회 생략의 근거로 사용하지 않는다. 최대 15초의 일시적 조회 실패에서는 기존 백업 확인 또는 진행 사실이 있는 정상 로컬 플레이를 허용하되, 복원 대기 Ready의 업로드는 차단한다. 다음 저장 선택/재로그인/앱 재시작에서 재조회한다. 동일 계보의 앞선 로컬 진행은 보존하고, 다른 계보의 활성 회차 충돌 및 형식·소유권 오류는 자동 병합하지 않는다. 세부 정책은 contracts.md 1.5절을 따른다. 직접 로그인/자동 세션 복구 구분 및 별도 백그라운드 복원 UI, 활성 회차 충돌 해결 UI, `permanent_facts`, QR 공개 조회는 후속 범위다.

### 문서 구조

인증된 Firebase UID는 경로와 `user_id`로 고정하며 두 값은 일치해야 한다. 최초 백업은 로컬 `LocalRunOwner.id`와 신규 `source_id`를 사용한다. 재설치 복원은 새로운 로컬 소유자 ID를 보존하고, 검증한 서버의 `local_owner_id`와 `source_id`를 백업 저널에 연결한다. 서버 버전과 wire revision 기준점을 함께 저장하므로 이후 업데이트에서도 서버 식별자와 이력을 변경하지 않는다.

| 문서 | 서버 필드 | 로컬 원본과 규칙 |
| --- | --- | --- |
| `users/{uid}/game_saves/current` | `user_id`, `local_owner_id`, `local_schema_version`, `local_revision` | 인증 UID, `RunProgress.owner.id`, `RunProgressData.schemaVersion`(현재 v6), `RunProgress.revision` |
| current | `current_state`, `current_run_id`, `active_facts`, `completed_run_id` | Active는 `current_state=active`, 현재 run ID와 `active_facts`를 저장한다. Completed는 `current_state=completed`, 같은 값의 `current_run_id`와 `completed_run_id`만 저장하고 사실과 결과는 해당 이력 문서에서 참조한다. 반대 상태 전용 필드는 제거한다. |
| current | `last_start` | `RunProgress.lastStart`의 `request_id`, `expected_run_id`, `new_run_id`. 영수증이 없으면 null. |
| current | `backup_schema_version`, `source_id`, `server_version`, `last_backup_request_id`, `request_digest`, `updated_at` | 서버 DTO 버전, 저장 계보 ID, 트랜잭션에서 증가시키는 충돌 버전, 직전 백업 요청 ID와 요청 내용 해시, Firestore 서버 시각. |
| `users/{uid}/ending_history/{run_id}` | `run_id`, `user_id`, `local_owner_id`, `backup_schema_version`, `facts`, `trust_score`, `control_score`, `ending_id`, `completed_at_ms` | 문서 ID와 `CompletedRun.facts.runId`가 일치한다. `RunProgress.completedRuns`의 완료 사실과 당시 점수·엔딩·로컬 완료 시각을 그대로 보존한다. 기록은 생성 후 불변이다. |

`active_facts`와 이력의 `facts`는 `RunProgressMapping.store()`의 `StoredRunFacts`에 대응한다. `run_id`, 튜토리얼·P1~P3 성공 및 각 기록 열람, 도입 메시지 열람, 순서가 보존된 `pending_messages`, 대화별 선택과 특별 선택, 시작 당시 발견 엔딩, `RunEvidence`의 다섯 조건, 마지막 선택(없으면 null), 점수·엔딩 규칙 버전을 포함한다. 선택·엔딩 ID는 로컬 DTO의 안정된 문자열 표현을 쓴다. 비교 및 요청 해시는 스키마 버전, 고정 필드 순서, 집합 정렬, 큐 순서 보존을 정의한 정규 표현을 사용한다.

### 백업 시점과 재시작 복구

1. 저장 완료 알림은 백업 스캔을 깨우는 신호다. A군 `ProgressRepository.savePending()`에서 `storage.writeData()` 성공 후에 신호를 보내고, 실제 스캔은 Repository 직렬 경로에서 `DataStoreProgressStorage.readCurrent()`로 확인한 디스크 스냅샷을 사용한다. `runProgress`는 메모리 우선 후보가 포함될 수 있다. `restoreCommittedRun()`의 디스크 확인 로직을 참고하되, 미확정 후보가 있을 때도 마지막 유효한 디스크 스냅샷을 읽을 수 있는 별도 백업 API를 둔다.
2. `AccountLocalSaves.select()`에서 일반 계정이 `Ready`가 된 뒤 첫 스캔을 예약한다. 앱 재시작·재인증·연결 복구·백오프 재시도에도 스캔한다. 디스크 저장 직후 종료되어 신호나 큐가 유실돼도, 계정 로컬 파일의 현재 상태와 전체 `completedRuns`에서 작업을 다시 만든다. 로컬에서 완료된 여러 회차는 이후 새 게임을 시작해도 이력에 남으므로 최신 현재 상태와 함께 비교한다.
3. UID·로컬 owner·source별로 마지막 확인된 서버 버전과 현재 상태 해시, 확인된 이력의 회차 ID·해시, 서버 요청 직전 영속화한 불변 요청을 보관한다. 불변 요청에는 기준 버전(또는 신규 생성 조건), UUID, 요청 해시, 정확한 현재/이력 데이터가 포함된다. 다음 스캔은 미결 요청을 먼저 확인하고, 새 디스크 스냅샷에서 미확인 이력과 최신 현재 상태를 다시 계산한다. 확인 기록이 없는 이력은 서버 원본으로 대조한다. 장기 오프라인에서도 프로필 저장과 별도로 백업 대기 상태를 유지한다.
4. 작업과 결과는 예약 시점의 UID·로컬 owner·source·세션 세대에 고정한다. 서버 호출 직전과 트랜잭션 재시도 시 인증 UID 및 활성 세대를 검사하고, 로그아웃 시 활성 작업을 취소한다. 이미 제출된 A 쓰기는 A 경로에만 귀속되며 그 결과는 B에서 소비하지 않는다. A의 대기는 A 재로그인 때 재확인한다. 개발·게스트 세션에서는 예약하지 않는다. 백업 실패는 로컬 플레이와 Continue에 영향을 주지 않는다.

### 원자성, 재시도, 충돌

- 온라인 Firestore 트랜잭션에서 current와 이번에 처리할 이력 문서를 먼저 읽는다. 예상 서버 버전 및 `source_id`·`local_owner_id`를 확인한 뒤 누락된 이력 생성과 current 전체 교체를 함께 커밋한다. 완료 current가 참조하는 이력은 기존 내용이 정확히 일치하거나 같은 트랜잭션에서 생성되어야 한다. 이력 키가 존재하면 정규화한 내용이 같은 경우에만 재사용하고, 다르면 전체 요청을 충돌로 종료한다. 트랜잭션 콜백은 재호출될 수 있으므로 영속 확인과 UI 갱신은 완료 뒤에 한다. [Firestore 트랜잭션](https://firebase.google.com/docs/firestore/manage-data/transactions)
- 새 요청은 완료 이력을 최대 5건까지 포함한다. 누락된 완료 current 참조를 먼저 넣고 나머지는 회차 ID 순으로 선택한다. 이전 분할에서 이미 생성한 완료 참조는 다음 트랜잭션에서도 정확한 내용을 읽어 검증한다. 각 분할은 current와 함께 커밋하며 자체 요청 ID와 기준 서버 버전을 가진다. 미확인 요청은 재시작 후 분할 한도가 달라져도 그대로 복원한다. 다섯 이력의 새 문서 생성에 규칙 접근 최대 15회, 완료 참조 검증에 1회로 트랜잭션 한도 20회 이내다. v6 로컬 바이너리는 전체가 1 MiB 이내이며, 회차별 값은 제한된 ID·열거형과 고정 필드이므로 current를 포함한 최대 6개 문서는 단일 문서 1 MiB 및 요청 10 MiB 한도에 여유를 둔다. [Firestore 사용 한도](https://firebase.google.com/docs/firestore/quotas)
- 서버 반영 후 응답이 유실되면 같은 불변 요청으로 재시도한다. current의 직전 요청 ID·해시와 예상 반영 버전이 맞고 해당 이력이 일치하면 이미 반영된 것으로 확인하고 쓰기 없이 로컬 확인 기록만 갱신한다. 직전 요청이 다르고 기준 버전이 변했다면 같은 내용처럼 보여도 충돌로 보류한다. UID·계보별 미확인 요청은 한 건만 허용한다. `last_start.request_id`는 게임의 새 회차 영수증으로, 백업 요청의 중복 제거에는 별도의 ID를 사용한다.
- 로컬 revision은 같은 저장 계보의 스캔 및 진행 비교에 쓰고 서버 CAS에는 `server_version`을 사용한다. 첫 백업은 온라인 트랜잭션에서 current 부재가 확인된 경우에만 생성한다. 버전·계보 불일치, 기존 문서의 미지원·검증 불가 내용, 예상과 달리 사라진 current는 충돌로 보류한다. 네트워크 오류나 권한 거부를 문서 부재로 해석하지 않는다. 충돌 후 최신 버전으로 기준을 자동 변경하지 않는다.
- 구현 PR의 Firestore 규칙은 인증 UID와 경로 일치, 허용 필드·타입, current의 버전 증가 및 계보 유지, 이력의 생성 전용 권한을 검사한다. 완료 current의 이력 참조는 `getAfter()`로 같은 원자 연산의 결과를 검사한다. 앱은 로컬 사실을 백업하므로 이 문서를 서버가 인증한 업적 근거로 사용하지 않는다. [Firestore 규칙의 원자적 검증](https://firebase.google.com/docs/firestore/security/rules-conditions)

### 구현 연결점과 검증

1차 로컬 구현은 `GameBackupPayload`로 v6 디스크 저장을 매핑하고, `AccountGameBackup.syncOnce()`로 한 건씩 준비·재시도한다. 별도 Preferences DataStore에 영속화한 v6 스냅샷, 이력 ID 집합, 백업 스키마, 요청 ID·해시와 마지막 확인 서버 버전으로 동일 요청을 복원한다. 저장된 스키마나 재구성 해시가 다르면 전송을 멈춘다. 확인 후 다음 호출에서 최신 디스크와 이력 차이를 계산한다. 전송 경계는 서버 대역 및 Auth·Firestore Emulator로 검증한다. 자동 예약은 전송기를 명시적으로 주입한 경우에만 활성화한다. A군 자동 작업은 각 분할 확인 후 최신 디스크로 다음 분할을 계산한다.

- 연결점은 A군 `story/ProgressRepository.kt`의 `savePending()`와 디스크 확인 경로, `story/ProgressStorage.kt`의 `DataStoreProgressStorage.readCurrent()`, `story/RunProgressData.kt`의 `RunProgressMapping.store()`, `save/AccountLocalSaves.kt`의 `select()`와 Ready 수명이다. A군 `save/`에 백업 조정기와 서버 저장소를 추가한다. 기존 인증 수명과 연결할 때 B군 `TitleLobbyViewModel.connectLocalSaves()`를 검토한다.

| 시나리오 | 도구와 검증 |
| --- | --- |
| 정상 저장과 완료 | 저장소 대역에서 쓰기 보류·실패 시 서버 호출이 없고 디스크 커밋 뒤만 호출되는지 확인. Emulator에서 Active 매핑, 완료 트랜잭션의 참조와 이력, 이후 New Game의 이력 보존, 오류 시 부분 쓰기 0건을 확인. |
| 오프라인·종료 복구 | 대역에서 디스크 쓰기 직후 예약 전에 종료하고 다시 연다. 오프라인에서 두 회차 완료 후 새 게임을 만든 fixture로 전체 이력과 최신 Active가 백업되는지 확인. 여러 단위가 필요할 때 중간 종료 후 미확인 단위부터 재개되는지 확인. |
| 동일 요청 재시도 | 서버가 반영한 뒤 응답만 유실시키는 대역으로 재실행. 동일 ID와 해시로 읽기 확인만 하고 이력 건수·서버 버전이 그대로인지 확인. 같은 회차 ID에 다른 내용이면 원자적으로 거절. |
| 계정 격리 | A 작업을 보류한 채 B로 전환하는 대역에서 A 데이터가 B로 업로드되지 않는지 확인. Auth/Firestore Emulator에서 미인증 및 B의 A 경로 읽기·생성·수정을 거절하고 A의 정상 작업은 허용하는지 확인. |
| 두 기기 충돌 | 같은 UID의 두 클라이언트로 동일 기준 버전 경쟁 및 이미 백업된 계정에 새 source 진입을 재현. 승자만 커밋하고 패자는 자동 재기준화 없이 충돌을 유지하며 패자의 이력도 일부 생성되지 않는지 확인. 캐시만 읽을 수 있거나 서버 조회가 거절되면 쓰지 않는지 확인. |

규칙 테스트는 실제 프로젝트 대신 Emulator에서 수행한다. [Firestore 규칙 Emulator 테스트](https://firebase.google.com/docs/firestore/security/test-rules-emulator)

운영 활성화 전 팀 결정은 대상 Firestore 프로젝트·데이터베이스와 에디션, 기존 백업 충돌 시 사용자에게 제공할 정책, 백업 빈도다. 초기 정책은 다른 계보에 대해 자동 인수 없이 충돌을 표시한다.

## 인수 기준

1. 비로그인 저장 가져오기 동의/취소/실패/동일 요청 재시도에서 원본과 전체 v6 사실이 보존된다.
2. A/B 계정 전환과 앱 재실행 후 진행·완료 이력이 섞이지 않고, 같은 로컬 저장을 두 계정에 귀속할 수 없다.
3. 실제 로그인 후 준비 완료된 계정에서 New Game → INTRO가 가능하다. 연속 탭·회전·백그라운드·저장 실패에서 중복 회차나 잘못된 화면 이동이 없다.
4. Continue는 해당 계정 로컬 저장을 복원하고, 인터넷이 없어도 준비된 로컬 진행을 이어간다. 읽기 오류·미지원 데이터는 덮어쓰지 않는다.
5. 이전 UID·회차의 늦은 이벤트와 취소된 저장 결과가 새 계정·새 회차에 반영되지 않는다.
6. 기존 저장 버전별 fixture와 완료 회차 재검증 테스트를 유지하고, 기존 미지원/모순 데이터 오류를 자동 성공으로 바꾸지 않는다.

계약 타입·이전 정책 변경은 `contracts.md`와 함께 리뷰한다. A군 구현에서 B군 패키지까지 임의 수정하지 않고 필요한 UI 변경을 B군 후속 작업으로 연결한다.
