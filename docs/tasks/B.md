# B군 Task — UI (담당: 김준우)

11/05 미팅: 준우는 UI를 맡는다. 가상 Messages 앱 화면이 새로 필요하다. 퍼즐 화면은 판정 상태(`docs/spec/contracts.md` 4절)를 받아 표시만 한다.
아래는 Notion Task 문서에서 옮긴 요약이다. 담당자가 구체화하며 갱신한다.

## PR #29 B군 담당 경계 및 연결 검토 (2026-11-22)

기준은 PR #28이 반영된 main `85ef16b`다. 이 절은 B군의 담당 경계와 연동 요구사항만 정리하며, A·C군의 계약·명세를 직접 변경하거나 해당 기능의 구현 완료를 뜻하지 않는다.

| 대상 | C군에 허용하는 범위 | B군이 유지하는 범위 |
| --- | --- | --- |
| `ui/screens/tasks/` | 위치·날씨·QR 과제 화면 및 과제 내부 상태 표시 | 홈 아이콘·앱 진입 연결·공통 UI와 그 외 화면. 기존 기록 연동 화면은 B 소유이며, C는 스캔 결과·본인 QR 비트맵을 제공 |
| `ui/screens/TutorialScreen.kt` | TASK-C2-04 시작 버튼과 `judge.start()` 연결, 시작 전 입력 집계 차단에 필요한 화면 상태 | 기존 화면 구성과 PR #28의 완료 사건 전달·저장 확인·실패 재시도·저장 후 화면 이동 연결 |
| `navigation/` | 해당 과제의 경로 정의·화면 등록과 같은 변경의 `contracts.md` 1.1절 갱신 | 기존 경로·백스택·뒤로가기·홈 이동·해금 조건·저장 및 메시지 연결. C 등록 변경은 B군 리뷰로 확인 |

- 시작 버튼 연결은 기존 `ProgressActionStateHolder` 경로를 유지한다. 시작 버튼이나 애니메이션이 직접 완료를 결정하거나, 저장 확인 없이 `onTutorialComplete`를 호출하지 않는다.
- 새 과제 화면도 요청 시점의 회차 문맥을 보관하고 A가 확정한 결과로 UI를 갱신한다. 콜백 도착 시점의 새 회차 ID로 이전 요청을 다시 묶거나 UI에서 진행을 직접 변경하지 않는다. 계정 과제는 A군 홍민지(callmeminji)의 저장 귀속 확인과 contracts.md 11절을 따른다. B군은 PR #34의 기존 인증·`users/{uid}` 프로필 저장을 재사용하고 로비·Navigation·사용자 확인 화면을 연결한다.
- 홈 아이콘 추가는 B군에서 진행한다. C군 화면·경로 등록과의 연결 지점은 함께 확인하되 `HomeScreen` 등 C 예외에 없는 B 소유 파일로 편집 범위를 자동 확대하지 않는다.

## B1 앱 골격·도입·화면 이동
- TASK-B1-01 Compose 프로젝트·패키지 구조·공통 테마·실행 README (이 레포 루트에 생성, `AGENTS.md`와 같은 위치)
- TASK-B1-02 화면 경로·인수·뒤로가기·퍼즐 중단 규칙 → `docs/spec/contracts.md` 1절
- TASK-B1-03 도입부·임시 퍼즐 화면, 가짜 성공 이벤트로 첫 경로 / B1-04 WIP 경로 실제 연결 / B1-05 이동·복귀 검증
- AC-B1-01 다른 팀원이 받은 프로젝트를 빌드·실행
- AC-B1-02 새 게임에서 실제 센서로 WIP 경로 완주
- AC-B1-03 연속 탭·뒤로가기로 잠금 우회·중복 화면 없음

### TASK-B1-06 실제 Google 인증 연결
- 범위: B군 `ui/auth/`, 타이틀·로비 상태 및 Navigation, 빌드 설정. 저장 계층 및 서버 백업은 후속 A군 연결 작업이다.
- 연결: `docs/spec/contracts.md` 1.5절. Credential Manager의 명시적 Google 버튼 흐름으로 받은 토큰을 Firebase Auth에서 인증한다.
- AC-B1-06-01: 사용자 요청으로 Google Services 플러그인을 앱에 직접 적용한다. 빌드 전에 제외 대상 설정 파일을 준비해야 한다. 실행 가능한 빌드에서 OAuth 설정이 부족하면 안내를 표시하며 가짜 성공을 만들지 않는다.
- AC-B1-06-02: 인증된 Firebase UID만 로비 사용자로 반영한다. 취소·실패 후 재시도 가능하며 SDK 오류 원문·토큰을 노출하지 않는다.
- AC-B1-06-03: 중복 탭·중복 picker 결과는 한 번만 처리한다. picker 화면 재생성 취소 후 재시도하며 토큰 교환은 ViewModel에서 유지한다.
- AC-B1-06-04: 앱 진입 시 기존 Firebase 세션을 한 번 복원한다. 로그아웃 시 provider 상태와 Firebase 세션을 정리하며 실패 시 로컬 인증 상태를 유지한다.
- AC-B1-06-05: 실제 계정은 A군의 계정별 저장 연결 전까지 New Game/Continue/복구 리셋을 실행할 수 없다. 개발용 세션과 실제 Firebase 세션을 구분하며 기존 저장은 삭제하지 않는다.
- 제외: 기존 저장 귀속 확인 UI·귀속 원장, UID별 Repository 전환, 서버 테이블·보안 규칙·백업, 로컬 Continue 목적지 결정. 해당 부분은 A군 저장 변경과 연결 계약이 필요하다.
- 준비: 팀 Firebase 프로젝트에 패키지 `com.example.containment`와 개발 SHA 등록, Google provider 활성화 후 설정 파일을 해당 worktree의 `app/google-services.json`에 직접 배치한다. 파일은 읽기·커밋 제외 대상이다.
- 검증: `GoogleAuthenticationTest`, 기존 로비 상태·ViewModel 테스트, debug 빌드. 실제 Google 계정 선택·회전·재실행·로그아웃은 Firebase 설정 후 실기기 확인한다.

### TASK-B1-07 로그인 사용자 문서 저장
- 범위: `ui/auth/`, 로비의 프로필 저장 상태·재시도, Firestore SDK 및 `users/{uid}` 보안 규칙. TASK-B1-06의 후속이며 게임 진행 저장은 제외한다.
- AC-B1-07-01: 실제 Google 로그인·기존 Firebase 세션 복원 후 `users/{uid}`에 `user_id`, 선택적 `display_name`을 merge 저장한다. `permanent_facts`는 생성·덮어쓰기하지 않는다.
- AC-B1-07-02: 인증 성공과 문서 저장 성공을 구분한다. 서버 쓰기 완료를 확인한 뒤에만 저장 완료를 표시한다. 실패·시간 초과 시 로그인 상태를 유지하고 재시도한다.
- AC-B1-07-03: 진행 중 중복 재시도는 무시하고, 로그아웃·계정 변경 뒤 늦은 결과를 새 사용자 화면에 반영하지 않는다. 개발 로그인은 Firestore에 쓰지 않는다.
- AC-B1-07-04: 보안 규칙은 본인 사용자 문서의 단건 조회·프로필 생성/수정만 허용한다. UID 변경·영구 조건 변경·타인 접근·게임 저장 하위 컬렉션 쓰기는 거절한다.
- 검증: 프로필 동기화 단위 테스트와 기존 인증 회귀 테스트, debug 빌드. 실제 계정 문서 확인은 Firestore 생성 및 규칙 게시 후 실기기에서 수행한다.
- 준비: Firebase 콘솔에서 Cloud Firestore 데이터베이스 생성 후 저장소 `firestore.rules` 적용. 실제 Firebase 프로젝트에 대한 자동 배포는 이 작업에 포함하지 않는다.

### TASK-B1-08 홈 화면 날씨 카드 구현
- 범위: `ui/screens/HomeScreen.kt`, `ui/screens/HomeWeatherCard.kt`, `ui/screens/HomeWeatherUiState.kt`, `ui/screens/HomeWeatherViewModel.kt`, `navigation/AppNavigation.kt`, `docs/tasks/B.md`.
- 내용: `WeatherClient`를 사용하여 가상 홈 화면에 고정 좌표(서울) 기준 현재 기온과 관측 시각을 표시하는 One UI 스타일 날씨 카드를 구성한다.
- AC-B1-08-01: 최초 홈 진입 시 자동으로 날씨를 조회하고, Loading/Success/Error 상태를 카드 UI로 구분한다.
- AC-B1-08-02: 성공 시 기온, 관측 시각, 지역명("Seoul")을 표시하며 Refresh 버튼으로 재조회를 허용한다. 실패 시 영어 안내와 Retry 버튼을 제공한다.
- AC-B1-08-03: 재조회 중에는 기존 성공 정보를 유지하고, 재조회 실패 시 이전 관측 시각과 갱신 실패 안내를 함께 표시한다. 요청 중 중복 조회를 차단하고 화면 회전 및 재구성에 의한 불필요한 재조회를 방지한다.
- 검증: `HomeWeatherViewModelTest` 단위 테스트, Loading/Success/Error/Refresh Compose Preview, debug 빌드.
### TASK-B1-08 D1–D5 선택형 채팅 UI
- 범위: `ui/screens/`, `ui/components/`, `navigation/`. Messages 앱 UNKNOWN 대화방 기반 D1–D5 선택형 채팅 UI 및 저장·상태 연동.
- AC-B1-08-01: 기존 메시지 화면 테마 및 UNKNOWN 말풍선을 재사용하고, 답변 선택 필요 시 키보드 영역의 3개 선택지(A/B/C) 패널이 아래에서 올라오는 애니메이션 연출을 적용한다. 선택 버튼 영역 전체를 누를 수 있고 긴 문구는 줄바꿈 처리한다. 패널은 메시지 목록 하단 공간을 차지해 마지막 메시지를 가리지 않는다.
- AC-B1-08-02: 선택 직후 우측 사용자 말풍선을 '저장 중' 상태로 표시하고, 저장 성공 시 '전송 완료'로 확정하며 패널이 아래로 내려간다. 저장 실패 시 해당 말풍선에 실패 상태와 재시도 버튼을 제공하며, 다른 선택이나 다음 대화로 진행하지 않고 동일 선택만 재시도한다. 연속 탭으로 인한 중복 전송을 방지한다.
- AC-B1-08-03: `DialogueAccessRules.status`와 `RunCommand.Choose`를 연동하여 D1–D5 해금 규칙을 준수한다 (D3–D5 임의 해금 금지). 이미 확정된 대화는 화면 재진입 및 앱 재실행 후에도 오른쪽 사용자 말풍선으로 복원하고 선택 패널을 재표시하지 않는다.
- AC-B1-08-04: 대화방 진입·복귀 시 목록 배치 후 최신 대화가 있는 하단부터 표시한다. 선택지나 새 메시지 등장 시 최신 대화를 볼 수 있도록 하단으로 스크롤하되, 사용자가 이전 대화 이력을 읽는 중에는 강제로 이동시키지 않는다. 기존 뒤로가기 및 홈 이동 동작을 유지한다.

### TASK-B1-09 홈 Maps 아이콘 및 위치 과제 진입점 연결
- 범위: `ui/screens/HomeScreen.kt`, `ui/screens/FirstContactScreen.kt`, `navigation/AppNavigation.kt`, `docs/tasks/B.md`, `docs/spec/contracts.md`, `DESIGN.md`.
- 내용: `HomeScreen`의 기능 없는 Settings 아이콘을 Maps(지도/위치 핀 아이콘)로 교체하고, 누를 때 `Routes.TASK_LOCATION` 경로로 이동하는 진입점을 연결한다.
- AC-B1-09-01: `HomeScreen`에서 기존 Settings 아이콘 자리에 Maps 라벨과 One UI 스타일의 지도/위치 핀 아이콘을 표시한다. 기존 홈 아이콘의 크기(60dp x 60dp), 간격, 텍스트 스타일(11sp)을 유지한다.
- AC-B1-09-02: 홈 화면이 RESUMED 상태이고 활성 회차가 존재할 때만 Maps 아이콘 탭 시 `Routes.TASK_LOCATION`으로 이동한다. `safeNavigate`와 `launchSingleTop = true` 패턴으로 연속 탭 및 중복 진입을 차단한다. 별도 퍼즐 해금 조건 없이 항상 접근 가능하다.
- AC-B1-09-03: Maps 아이콘을 누르는 것만으로는 위치 권한 요청이나 위치 조회를 시작하지 않으며, 기존 위치 과제 화면(`LocationTaskScreen`)의 판정, 권한, 저장, 뒤로가기 동작을 유지한다.
- 검증: `NavigationTest` 단위 테스트, HomeScreen Compose Preview, debug 빌드.

## B2 퍼즐 화면·Lottie
- TASK-B2-01 공통 퍼즐 틀 / B2-02 P1 화면 / B2-03 P2 모스부호 화면 및 P3 조도센서 빛 해독 화면 (`docs/spec/p3-light-puzzle.md`) / B2-04 P4 화면 / B2-05 Lottie 연출 / B2-06 힌트·대체 표시 검증
- AC-B2-01 상태 주입 시 대응 표시, 중단 이벤트 전달
- AC-B2-02 애니메이션 종료만으로 성공 없음
- AC-B2-03 무진전 힌트, 뒤집기 중 소리·진동 구별
- TASK-B2-04/B2-05 (2026-12-04): P4 완료 화면의 Canvas 파형을 전용 `lottie/p4_voice_restored.json`으로 교체. 3초 1회 재생 후 마지막 프레임 유지, RESUMED에서만 재생, 모션 비활성 시 최종 프레임·로딩 실패 시 정적 완료 안내. 기존 RETURN HOME/onClose와 진행·저장·알림 계약 유지. 실제 기기 연출·복귀·모션 설정 확인은 verification.md의 TODO(user)를 따른다.

### TASK-B2-06 사진첩 콘텐츠와 녹음기 샘플 재생
- 범위: B군 `ui/screens/apps/`, `navigation/`, 사진 읽기 권한 선언, 번들 미디어와 생성 도구. 게임 진행·기록 확인 저장은 기존 A군 경로를 유지한다.
- AC-B2-06-01: 샘플 사진 4장은 서로 다르며 목록과 상세의 `photo_01`~`photo_04` 매핑이 일치한다. 게임 첫 시작에 선택적 사진 권한을 묻는다. 조도 퍼즐 P3의 저장된 완료 전에는 회색 `?` 카드 4개만 표시하고 샘플·실제 사진을 로딩하지 않는다. 완료 후 허용된 사진 또는 샘플을 표시하며 거절해도 진행할 수 있다.
- AC-B2-06-02: 전체 사진 권한은 접근 가능한 사진 중 중복 없이 무작위 최대 4장을 뽑는다. Android 14+ 선택 허용은 허용된 사진만 사용하고 4장 미만이면 샘플로 채운다. Android 11~12·13·14+의 권한 차이를 처리한다.
- AC-B2-06-03: 복귀 시 권한을 다시 확인하고 허용 범위에서 사진을 조회한다. 조회·디코딩 중에는 샘플 대신 로딩 표시를 사용하고, 목록·상세 전환은 같은 관찰·선택 상태를 유지한다. 삭제·권한 철회·읽기 실패가 확인되면 샘플로 대체한다. 원본·URI·EXIF를 게임 저장이나 서버에 쓰지 않는다.
- AC-B2-06-04: 녹음 3개는 실제 번들 WAV를 재생·일시정지하고 실제 길이를 표시한다. 화면 이탈·백그라운드·오디오 포커스 상실·이어폰 해제 시 정지하며 재생만으로 진행을 변경하지 않는다.
- 검증: 사진 선택·샘플 보충 정책과 녹음 카탈로그 단위 테스트, PCM 파일 길이·진폭·디코딩, Kotlin 컴파일. OS 권한 대화상자·실제 사진·재생 수명주기는 실기기 확인 대상이다.

## B3 최종 선택·엔딩·발표
- TASK-B3-01 선택 화면 / B3-02 선택 결과 연결 / B3-03 엔딩·새 게임 / B3-04 WIP 자료 / B3-05 영어 발표 / B3-06 제출본 점검
- AC-B3-01 확정 전 취소 시 탐색 계속
- AC-B3-02 엔딩 재실행 후 저장 상태와 일치
- AC-B3-02-NAV: 최초 완료 결과의 View My Endings는 모든 엔딩에서 로비의 도감 목록을 연다. 상세 자동 진입 없이 시스템 뒤로가기·로비 복귀 버튼으로 로비에 돌아가며 완료 결과/게임 화면을 다시 열지 않는다.
- AC-B3-03 발표 자료와 제출 빌드 동작 일치

### TASK-B3-02 후속 — UNKNOWN 특수 선택 전용 화면
- 범위: B군 `ui/screens/`, `navigation/`, 전용 Lottie 에셋, 관련 테스트·계약. A군 선택 API와 C군 선택 과제는 재사용한다.
- AC-B3-02-S1: UNKNOWN의 청록/호박/보라 메시지에서 각각 날씨 신호/지도 연결/외부 증거 전용 화면으로 이동한다. 7초 Lottie 1회 자동 재생과 순차 대사 후 버튼을 표시한다. 정상 로딩 중에는 선택 불가, 실패·모션 비활성 시 정적 최종 화면을 사용한다.
- AC-B3-02-S2: 계정·회차·선택별 첫 진입을 UI 전용 로컬 기록으로 보관한다. 도중 이탈·회전·앱 재실행 후 재진입하면 연출을 생략하며, 다른 계정·회차·선택과 섞이지 않는다. 돌아가기·연출 완료는 게임 진행을 저장하지 않는다.
- AC-B3-02-S3: 행동 저장은 Activity 소유 ViewModel에서 원래 요청으로 유지한다. 저장 중 세 종류의 뒤로가기를 막고 중복 제출을 차단한다. 실패는 같은 명령으로 재시도하며 확정은 일치하는 Committed 결과 또는 복원된 확정 저장에서만 표시한다.
- AC-B3-02-S4: 현재 화면·RESUMED·계정·회차를 제출 시 확인한다. 오래된 계정·회차의 결과를 무시하고, 조건은 A군 available/confirmed를 사용한다. SEAL 미지원 제한을 변경하지 않는다.
- AC-B3-02-S5: 영어 대사·행동 버튼과 Go back for now를 사용하며 엔딩 이름·결과·취소 불가 경고를 표시하지 않는다. 작은 화면·글자 확대·시스템 여백을 지원한다.
- 검증: SpecialChoiceStateHolderTest, SpecialChoiceViewModelTest, SpecialChoiceAnimationTest 및 기존 엔딩·Navigation 회귀 테스트. 실제 Lottie 표시·뒤로가기·회전·모션 설정·접근성은 docs/verification.md의 수동 확인을 따른다.

### TASK-B3-07 엔딩 통계 UI 및 Firestore 공급자 연결
- 범위: `ui/ending/EndingStatsState.kt`, `ui/ending/EndingStatsViewModel.kt`, `ui/screens/EndingResultScreen.kt`, `ui/screens/EndingDetailScreen.kt`, `navigation/AppNavigation.kt`, `docs/tasks/B.md`, `docs/spec/contracts.md`, `docs/verification.md`.
- 내용: `FirestoreEndingStatsProvider`에서 가져온 엔딩별 도달 통계를 `EndingResultScreen` 및 `EndingDetailScreen`(도감 상세/Replay)에 연결하고, 구체적인 상태별(Loading / Success / NoDiscoveries / Unavailable / Failed) UI 표현 및 재시도(Retry) 동작을 제공한다.
- AC-B3-07-01: 실제 인증된 Google 계정 세션에서만 `FirestoreEndingStatsProvider`를 통해 통계를 조회하며, 비로그인 상태 및 개발 세션에서는 조회를 수행하지 않고 `EndingStatsState.Unconnected` 상태를 유지한다.
- AC-B3-07-02: 조회 결과를 상태에 맞게 구분 표시한다. `Available` 시 `EndingStatsCalculator.calculateStats`로 도달 인원 수 및 비율(%)을 표시하고, `NoDiscoveries` 및 `Unavailable` 시 0명/0% 가공 없이 전용 빈 상태/미게시 안내 문구를 표시한다. `Failed` 시 오류 안내 및 재시도([ RETRY ]) 버튼을 제공한다.
- AC-B3-07-03: 최초 화면 진입 및 [ RETRY ] 탭에서만 조회를 수행하며, 화면 회전/재구성 시 `EndingStatsViewModel`에 상태를 보관해 중복 조회를 방지한다. 진행 중인 동시 재시도는 한 번만 실행하고, 계정 변경/화면 이탈 시 이전 요청 결과를 무시하고 뷰모델 상태를 초기화한다.
- AC-B3-07-04: 통계 조회 실패나 취소(`CancellationException`)가 엔딩 결과 확인, 완료 저장, 도감 열람, Replay 연출, 로비 복귀 등의 메인 진행을 막지 않으며, 통계 조회 동작은 게임 진행 상태를 변경하지 않는다.
- 2026-12-04 표시 개선: 최초 결과·도감 상세는 서술 카드 대신 공통 EndingStatsCard를 중심으로 표시한다. 비율·인원은 큰 SansSerif 숫자, 단위·분모 설명은 작은 글자로 구분한다. 서술은 기존 Replay에 보존한다. 비율의 분모는 전체 엔딩 발견 수이며 계정 수 비율이나 희귀도 순위를 새로 만들지 않는다. 조회·재시도·버튼 콜백은 기존 경로를 유지한다.
- 검증: `EndingStatsViewModelTest` 단위 테스트, Compose Preview, debug 빌드.

### TASK-B3-09 최종 기기 조작과 완료 저장 연결
- 범위: B군 `ui/screens/FinalOperationInteraction.kt`, `FinalOperationScreen.kt`, `FinalChoiceScreen.kt`, `navigation/AppNavigation.kt`, `FinalOperationFlowOwner.kt` 및 관련 테스트·계약. A군 저장과 C군 센서·판정기는 재사용한다.
- AC-B3-09-01: RESET·RELEASE는 조치 시작 버튼 이후 샘플만 기존 C군 판정기에 전달한다. 실제 동작 안내, 대기·유지 진행률·이탈·미지원 상태를 표시하며 버튼·애니메이션으로 성공시키지 않는다.
- AC-B3-09-02: 현재 RESUMED 조작 화면에서만 `SensorSampleEffect`를 구성한다. 일시정지·이탈 시 해제하고 타이머를 폐기하며 복귀에는 다시 시작을 요구한다. 재구성은 중복 등록을 만들지 않는다.
- AC-B3-09-03: 최초 검증 성공을 원래 FinalOperationRequest로 전달한다. 저장 실패는 같은 요청·최초 완료 시각으로만 재시도한다. Activity 재생성에도 `FinalOperationFlowOwner`가 해당 흐름을 유지한다. Committed 이후에만 결과를 전달하고 중복 이동을 막는다.
- AC-B3-09-04: 계정·회차·화면이 바뀐 입력과 폐기된 화면의 지연 콜백을 무시한다. 방향이 이미 확정됐다면 돌아가도 같은 방향만 재개할 수 있다. SEAL은 카메라/눈 확률 생산자가 없어 신규 선택을 차단하고, 기존 요청에는 검증 불가 안내만 표시하며 완료 사건을 만들지 않는다.
- 검증: `FinalOperationInputStateHolderTest`, `FinalOperationUiFlowTest`, 기존 C군 최종 판정·A군 완료 저장·엔딩 도달 테스트. 실제 기기의 각도·회전 방향·수명주기·재구성·저장 오류 확인은 응답에 미검증으로 명시한다. 작업 로그는 작성하지 않는다.

## TASK-B1-08 후속 — 기록 화면 알림 및 후반 진행

- AC-B1-FLOW-01: CR-9092-B·rec_01·CR-9093-C는 실제 본문이 보이는 RESUMED 프레임 이후 열람 저장. 홈 복귀 없이 공통 앱 내 배너 표시. 저장 실패는 동일 사건 재시도.
- AC-B1-FLOW-02: 배너 닫기·탭은 읽음이 아니며 홈/기록에서 중복 표시하지 않음. D4 이후 UNKNOWN 대화방에서만 P4 진입(기록 상세의 복원 버튼 제거), 완료 저장 성공 후 결과 화면을 먼저 표시하고 D5로 연결. 결과 화면은 별도 저장을 하지 않음. 배너 중복 방지는 실행 중 메모리 범위이며 재실행 후 미읽음 재표시는 허용.
- 기존 음성 자산·판정 재사용. 현재 결과 화면은 기존 정답 문구를 표시하며 새 핵심 서사·녹음을 제작하지 않는다.
- 검증: 계정 경계 통합 테스트와 빌드. 실제 렌더링·터치·회전·백그라운드 및 녹음 재생 수명주기는 실기기 TODO(user).

## 주차 목표
- 2주차: WIP 실제 경로, P1 화면, WIP 자료 / 3주차: P2·P3 화면, 선택·엔딩 기본 화면 / 4주차: P4 화면, 두 엔딩 / 5주차: 연출·검증 / 6주차: 발표 제출 12/06
