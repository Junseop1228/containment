# B군 Task — UI (담당: 김준우)

11/05 미팅: 준우는 UI를 맡는다. 가상 Messages 앱 화면이 새로 필요하다. 퍼즐 화면은 판정 상태(`docs/spec/contracts.md` 4절)를 받아 표시만 한다.
아래는 Notion Task 문서에서 옮긴 요약이다. 담당자가 구체화하며 갱신한다.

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

## B2 퍼즐 화면·Lottie
- TASK-B2-01 공통 퍼즐 틀 / B2-02 P1 화면 / B2-03 P2 모스부호 화면 및 P3 조도센서 빛 해독 화면 (`docs/spec/p3-light-puzzle.md`) / B2-04 P4 화면 / B2-05 Lottie 연출 / B2-06 힌트·대체 표시 검증
- AC-B2-01 상태 주입 시 대응 표시, 중단 이벤트 전달
- AC-B2-02 애니메이션 종료만으로 성공 없음
- AC-B2-03 무진전 힌트, 뒤집기 중 소리·진동 구별

## B3 최종 선택·엔딩·발표
- TASK-B3-01 선택 화면 / B3-02 선택 결과 연결 / B3-03 엔딩·새 게임 / B3-04 WIP 자료 / B3-05 영어 발표 / B3-06 제출본 점검
- AC-B3-01 확정 전 취소 시 탐색 계속
- AC-B3-02 엔딩 재실행 후 저장 상태와 일치
- AC-B3-03 발표 자료와 제출 빌드 동작 일치

## 주차 목표
- 2주차: WIP 실제 경로, P1 화면, WIP 자료 / 3주차: P2·P3 화면, 선택·엔딩 기본 화면 / 4주차: P4 화면, 두 엔딩 / 5주차: 연출·검증 / 6주차: 발표 제출 12/06
