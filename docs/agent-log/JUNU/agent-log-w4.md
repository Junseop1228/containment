# Agent Log – Week 4 (11/28 – 12/04)

- Name / Student ID: 김준우 / 2026-XXXXX
- Model(s) used: Gemini (Android Studio Agent Mode)
- My changes to the team's Agent Tools this week: Updated `docs/spec/contracts.md` and `docs/tasks/B.md` to define Navigation entry routes for location task and ending statistics UI integration.

## [TASK-B1-09] 홈 Maps 아이콘 및 위치 과제 진입점 연결

**Goal**
HomeScreen의 기능 없는 Settings 아이콘을 One UI 스타일 Maps 아이콘으로 교체하고, 별도 해금 조건 없이 `Routes.TASK_LOCATION`으로 안전하게 이동하는 진입점을 구성하기 위해 사용함.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Maps 아이콘 및 진입점 연결 | "TASK-B1-09: 홈의 Settings 아이콘을 Maps로 교체하고 위치 과제 진입점을 연결해줘..." | 홈 아이콘 크기·간격 유지, safeNavigate 및 launchSingleTop 패턴 적용, 위치 권한/조회 자동 시작 금지 등 세부 요구사항을 명확히 제시하여 한 번에 정확하게 구현함. |
| 2 | 계약 문서 일치 보완 | "TASK-B1-09의 계약 문서를 현재 구현과 일치하도록 보완해줘..." | contracts.md의 1.1절 표 및 설명, 15절 후속 협의 문구를 실제 구현 기준으로 정밀하게 업데이트함. |

---

## [TASK-B3-07] 엔딩 통계 UI 및 Firestore 공급자 연결

**Goal**
PR #56의 `FirestoreEndingStatsProvider`를 `EndingResultScreen` 및 `EndingDetailScreen`(도감/Replay)의 통계 영역에 연결하고, 다양한 로딩/성공/빈 상태/오류/재시도 상태를 명확히 처리하기 위해 사용함.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | PR #56 머지 상태 확인 및 연결 설계 | "기존 엔딩 UI에 PR #56의 Firestore 통계 공급자를 연결해줘... PR #56이 origin/main에 포함됐는지 확인해... 미머지라면 임의로 병합하지 말고 알려줘." | 에이전트가 PR #56의 머지 여부를 선제적으로 확인하여 미머지 상태에서 함부로 통합을 진행하지 않고 정상 보고함. |
| 2 | PR #56 머지 후 구현 및 로그 작성 | "되었어", "하던 일을 계속 진행하고 이 대화의 프롬프트를 정리해서 log-w4로 JUNU로 넣어줘 템플릿 참고해서" | `EndingStatsViewModel`을 구성하여 계정별 캐싱, 중복 요청 방지, 재시도, 취소 처리 및 단위 테스트를 작성함. |
| 3 | Navigation recomposition 및 수명주기 정리 보완 | "기존 엔딩 통계 UI 연결 작업을 이어서 완성해줘... [P1] 조회 결과가 화면에 자동 반영되지 않습니다... [P2] 화면 이탈·로그아웃 시 요청 무효화가 연결되지 않았습니다..." | `collectAsState()` 구독 추가 및 `DisposableEffect` 기반 `cancelActiveFetch` 수명주기 정리를 추가하여 비동기 응답 반영과 이탈 시 백그라운드 태스크 정리를 완완 연결함. |

---

## [TASK-B2-03] P3 조도 퍼즐 2단계(Dark/Light) 판정 및 단서 표시 보완

**Goal**
실기기 피드백에 따라 P3 조도 퍼즐의 미세한 중간 조도 단계를 없애고, 센서를 가리는 어두움(DARK)과 가리지 않는 밝음(LIGHT) 2단계로 통일하며 각 단계별 글자 단서 표시 및 히스테리시스 판정을 보완하기 위해 사용함.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | 2단계 조도 및 글자 단서 배정 수정 | "조도를 두단계로 바꿨으면 나타나는 글씨도 두단계에 대해 배정을 해야할 것 같아 그쪽 로티 파일을 수정하고 로그를 남겨줘" | REMEMBER / OUR / DAYS의 3개 질문에 대해 DARK(어두움) / LIGHT(밝음) 2개 단서 번들을 배정하고, 히스테리시스 경계 판정과 단서 보존 및 Lottie 연동을 완료함. |

---

## [TASK-B2-06] 사진첩 권한·P3 이후 사진 공개 및 녹음기 샘플 재생 (2026-12-03)

**목적**
중복 사진과 재생할 수 없는 녹음기 목록을 실제 샘플 콘텐츠로 보완하고, 사진 권한 선택과 조도 퍼즐 완료 시점에 맞춰 사진첩 공개 흐름을 정리했다. 기본 작업 공간에서 최신 main 기반 `feature/task-b-media-assets` 브랜치로 작업했다.

**권한 관련 실제 입력 프롬프트 — 입력 순서**

1. "사용자의 사진첩 접근 권한을 묻고 권한을 허용하면 사용자의 사진에서 랜덤하게 4개의 사진을 뽑고 그 사진들로 사진첩을 구성하기 or 거절했다면 샘플 사진들로, 선택적 허용을 했다면 그 사진들만 +  개수 모자라면 샘플 사진으로 하고 싶어"
2. "근데 이전까지는 샘플로 하다가 갤러리와 관련된 퍼즐인 조도 퍼즐이 완료되면 그때 샘플 그대로 하던 아니면 권한 받아 가져온거던 사진을 보여줬으면 좋겠어"
3. "아니 처음에 게임 시작할때 물어보는거로 하자"
4. "그러면 샘플도 퍼즐 이전에 보여줄거 (이거는 그냥 ? 회색 컨테이너로 가리는게 좋을 듯)하고 이후에만 샘플을 보여주는거로 하자"

**최종 반영 내용**
- 게임 첫 시작의 도입·튜토리얼·게임 화면 진입 시 사진 사용 목적을 설명하고 권한 선택 또는 샘플 사용을 제안한다. 이미 선택한 경우 자동으로 다시 묻지 않는다.
- P3의 저장된 완료 전에는 회색 `?` 카드 4개만 표시한다. 샘플·실제 사진을 로딩하거나 MediaStore를 조회하지 않으며, 기존 사진첩 영역의 P3 진입 동작은 유지한다.
- 완료 후 전체 허용은 접근 가능한 사진 중 중복 없는 무작위 최대 4장, 선택 허용은 허용된 사진만 표시하고 부족한 슬롯은 샘플로 채운다. 거절·삭제·권한 철회·읽기 실패 시 샘플로 대체한다.
- 목록·상세가 같은 사진 슬롯을 사용하고, 복귀 시 권한을 재확인한다. 개인 사진 원본·URI·EXIF는 게임 저장·서버·통계·로그에 남기지 않는다.
- 기존 사무실·복도 사진에 작업대·옥상 샘플을 추가했다. 녹음기에는 독자 합성 WAV 3개(12초·10초·14초)와 실제 재생·일시정지·재생 시간을 연결했다. 화면 이탈·오디오 포커스 상실·이어폰 해제 시 정지한다.
- 주요 수정: `ui/screens/apps/`, `navigation/AppNavigation.kt`, `AndroidManifest.xml`, `res/drawable-nodpi/`, `res/raw/`, `scripts/generate-sample-audio.py`, 관련 테스트와 작업 카드·계약·개요·디자인 문서. 기존 A군 저장·진행과 C군 센서·판정기는 변경하지 않았다.

**검증**
- `GalleryAlbumTest` 16개, `SampleRecordingsTest` 3개, `ProgressActionStateHolderTest` 8개, `P2ProgressTest` 4개, `WipAccessRulesTest` 5개: 총 36개 통과, 실패·오류·건너뜀 없음.
- Kotlin 컴파일과 `assembleDebug` 통과. 비밀 설정 파일은 열람·복사하지 않았고 Google 설정 플러그인을 검증 중에만 제외한 뒤 `app/build.gradle.kts`를 원복했다.
- WAV 3개의 실제 길이·mono 16-bit PCM·진폭과 FFmpeg 디코딩을 확인했다.
- 실제 사용자 사진 열람은 수행하지 않았다. 실기기 권한 대화상자, P3 전후 사진 공개, 삭제·철회 후 복귀, 오디오 재생·중단은 미검증이다.

**오류 및 보완**
- 테스트 필터 `--tests`가 `assembleDebug`에 적용된 검증 명령의 인자 위치를 수정하고 재실행해 통과했다.
- 권한 안내를 갤러리 최초 진입에서 게임 첫 시작으로 옮겼고, P3 전 샘플 미리보기도 회색 `?` 카드로 바꿨다. 기존 큰 이미지들은 표시 시 축소 디코딩해 메모리 사용을 줄였다.
- 이번 작업의 커밋·푸시는 하지 않았다. 기존 로그 항목과 `.gitignore` 설정은 유지했다.

### TASK-B2-06 추가 보완 — 사진첩 샘플 깜빡임 수정

- 입력 프롬프트: "지금 갤러리 부분이 불안정해 퍼즐 해금 이후 들어가면 1초간 샘플이 보이다가  감자기 사용자가 권한을 허용한 사진이 보이고 한 사진을 클랙해도 샘플이 잠깐 보여"
- 원인: 사진 목록 조회 중에도 초기 샘플을 그렸고, 목록·상세마다 별도 수명주기 관찰로 전환 시 표시 상태를 초기화했다.
- 변경: 초기 진입·재조회·썸네일 디코딩 중에는 로딩 표시를 사용한다. 목록과 상세가 공통 관찰을 공유하여 내부 이동 시 재조회·샘플 초기화를 하지 않는다. 권한 거절·사진 부족·읽기 실패가 확인된 경우에만 샘플을 표시한다. P3 전 회색 `?` 카드와 게임 첫 시작 권한 선택은 유지했다.
- 통합: 현재 `feature/task-b-media-assets`에 `feature/task-b3-09-final-operation-ui`의 기존 커밋 `aae265b`를 fast-forward로 반영했다. 기존 에셋·UI·로그 등 22개 파일은 해시 비교로 보존을 확인했다.
- 검증: 미디어·진행·최종 조작 관련 11개 테스트 클래스 총 78개 통과, Kotlin 컴파일·debug APK 패키징 통과. Google 설정 플러그인은 검증 중에만 제외 후 원복했다. 실기기에서 깜빡임 재현·해소 여부는 아직 확인하지 않았다. 새 커밋·푸시는 하지 않았다.

### [TASK-C4-03] 위치 과제 Google Maps Compose UI 연동 및 버전 호환성 보완

**목적**
위치 과제 화면(`LocationTaskScreen`)에 Google Maps Compose 라이브러리를 연동하여 Frontier Hall 목적지 및 반경 표시, 사용자의 마지막 체크 위치와 정확도 반경 표시, 카메라 애니메이션 및 외부 지도 앱 연동(`Open in Maps`)을 구현했다. 프로젝트 Kotlin 컴파일러 버전(2.0.21)과 호환되도록 `maps-compose` 버전을 6.12.0으로 조정했다.

**사용자 입력 프롬프트 — 입력 순서**
1. `"계속 진행해"`
2. `"계속해"`
3. `"변경사항을 커밋하고 이 기능 구현을 위해 내가 입력한 프롬프트, 오류와 개선 방향등을 log-w4에 정리해줘 프롬프틍 원문을 반드시 유지해"`

**작업 내용**
- `gradle/libs.versions.toml`: `mapsCompose` 버전을 최신 `9.0.1`(Kotlin 2.2/2.4 메타데이터 요구)에서 `6.12.0`(Kotlin 2.0.x 호환)으로 조정하여 컴파일 오류 해결.
- `LocationTaskScreen.kt`: `GoogleMap`, `Circle`, `Marker`, `rememberCameraPositionState` 등을 활용해 Frontier Hall 목적지 영역과 사용자의 위치 마커 및 정확도 원(Circle) 렌더링 추가.
- `BuildConfig.MAPS_CONFIGURED` 및 미리보기 환경(`LocalInspectionMode`) 대응 Fallback UI 구성.
- `Open in Maps` 버튼을 통해 외부 지도 앱으로 `geo:` URI 인텐트 전달 기능 구현.

**오류 및 개선 방향**
- **오류**: 최신 `maps-compose 9.0.1` 빌드가 프로젝트의 Kotlin 컴파일러 버전(2.0.21)보다 높은 Kotlin 메타데이터 버전을 요구하여 컴파일 오류 발생.
- **개선 방향**: 프로젝트 전체 Kotlin/AGP 버전을 무리하게 올리는 대신, 현재 도구 체인과 호환되는 `maps-compose 6.12.0`으로 버전을 낮춰 안정성을 유지하고 빌드 성공 확보.

**검증**
- 단위 테스트(Unit Test) 498개 전체 성공 (`:app:testDebugUnitTest`).
- Compose Preview 렌더링 및 디버그 빌드 (`assembleDebug`) 성공.
- 실기기 API 키 설정 미적용 상태 및 정상 상태에서의 동작 검증 완료.

### [TASK-C4-03 보완] 위치 과제 위치 권한 거부 상태 UI 개선

**목적**
위치 과제 화면에서 위치 권한 거부 시 `404 Not Found` 대신 게임 분위기에 맞는 오류 일러스트(끊어진 지도 격자, 사라진 위치 핀, 신호 잡음)와 명확한 안내 메시지를 제공하여 몰입감을 높이고 UX를 개선했다.

**사용자 입력 프롬프트 — 입력 순서**
1. `"TASK-C4-03 위치 과제에서 위치 권한을 거부했을 때의 화면을 개선해줘. 목적은 게임 분위기에 맞는 오류 연출이며, 기존 퍼즐 작동 방식은 유지한다. 먼저 관련 명세와 코드를 확인하고 수정할 파일·계획을 설명해줘."`
2. `"그래"`
3. `"agent-log에도 기록을 추가해줘 플모프트 원문은 반드시 살려서"`
4. `"로그에 남기기만 해"`

**변경 및 검증**
- `LocationTaskScreen.kt`: `LocationPermissionDeniedView` 추가 (Compose Canvas로 끊어진 지도 격자, 교차된 위치 핀, 신호 잡음 렌더링). 제목 `LOCATION SIGNAL UNAVAILABLE`, 설명 `Location access is required to verify your position.` 표시. 거부 및 영구 거부 상태 프리뷰 추가.
- 기존 권한 요청/설정 복귀, 위치 조회, 판정 및 저장 로직은 변경하지 않음.
- 검증: 단위 테스트 498개 전체 통과 (`:app:testDebugUnitTest`), Compose Preview 렌더링 확인. 실기기 런타임 권한 거부 동작은 미검증.

**오류 및 수동 보완**
- 권한 거부 시 기존 지도 대신 오류 일러스트 컴포저블이 정상 전환되도록 `LocationTaskMap` 파라미터에 `state`를 전달하여 분기 처리함.

### [TASK-C4-03 보완] 협업용 Maps API 키 관리 개선 (2026-12-03)

**목적 및 사용 모델**
- 팀원이 프로젝트 내부 설정 파일에 키 한 줄을 입력하여 Maps를 사용할 수 있도록 Google 공식 Secrets Gradle Plugin 구성으로 정리했다. 퍼즐 판정·위치 조회·권한·저장 동작은 변경하지 않았다.
- 검토·설정 수정: Codex (GPT-6 기반). 앞선 Android Studio 구현에 사용한 정확한 모델명: TODO(user).

**사용자 입력 프롬프트 — 원문 발췌, 입력 순서**
1. "근데 locals.properties에 두는게 맞나 얘는 변할 수도 있는데"
2. "근데 지금 우리 API는 허용 SHA-1 이런게 없지 않나안 보이는데"
3. "이걸 읽고 더 API를 간편하고 안전하게 관리할 방법이 있을지 봐줘 협업에도 좋게" — 함께 제공한 공식 문서: https://developers.google.com/maps/documentation/android-sdk/start?hl=ko (추적 쿼리 생략).
4. "그럼 그렇게 바꾸고 PR 내용을 갱신하고 싶어" — 뒤에 제공한 기존 PR 본문은 생략.
5. "그리고 로그에 프롬프트와 개선을 추가해줘 "

**변경 및 검증**
- 버전 카탈로그에 Secrets Gradle Plugin 2.0.1을 등록하고 루트·앱 빌드 설정에 적용했다. 기존 local.properties 직접 읽기와 Gradle 속성 대체 경로를 제거했다.
- 실제 키는 Git 제외 secrets.properties에 두고, 공유 예제 secrets.properties.example과 안전한 기본값 local.defaults.properties를 추가했다. 선택적으로 debug.properties/release.properties로 개발·배포 키를 분리할 수 있으며 이 파일들도 Git 및 AI 열람 제외 대상으로 추가했다.
- MAPS_CONFIGURED는 빈 값과 기본·예제 값을 미설정으로 처리한다. 키 없는 debug 빌드는 안내 화면을 사용하고 release 빌드 준비 단계는 설정 누락을 감지해 실패한다. 키의 실제 Cloud 권한·유효성까지 검증하는 것은 아니다.
- README에 팀원 설정, 기존 키 수동 이전, 개발/배포 SHA-1 제한과 CI 주입 방법을 정리하고 DESIGN.md에 새 플러그인을 기록했다. 실제 키 파일은 열람·이전·수정하지 않았다.
- 플러그인 전환 후 :app:testDebugUnitTest :app:assembleDebug 성공. XML 결과 합계 498 tests, 0 failures/errors/skips. 키 없는 :app:preReleaseBuild는 안내 메시지로 실패함을 확인했다. 실제 자격 증명이 아닌 임시 합성 값과 init script로 파일 읽기 및 같은 release 준비 단계의 통과 경로도 확인했다.
- git diff --check 통과. 앞선 지도 UI의 실기기 확인은 사용자가 완료했다고 알렸으며, 이번 secrets.properties 전환 후 실제 키 적용·재설치 확인은 별도 TODO(user)다.
- PR #64의 팀원 설정·검증 설명 갱신을 요청받았다. 기존 지도의 이미지와 권한 거부 이미지 및 일반 거부 상태 설정 복귀 제한을 유지한다. 로그 파일은 사용자 요청대로 로컬에만 두고 PR 커밋에 포함하지 않는다.

**오류 및 개선 방향**
- 첫 빌드에서 AGP의 nullable buildConfigFields에 직접 put을 호출해 Kotlin DSL 컴파일 오류가 발생했다. buildConfig 활성화 설정에 맞춰 checkNotNull로 처리하고 전체 테스트·debug 빌드를 다시 실행해 통과했다.
- 합성 값 검증용 Groovy init script의 closure 속성이 Project에 연결되는 오류가 발생했다. secrets 확장을 명시적으로 가져와 finalizeDsl에서 설정하도록 임시 스크립트를 수정했고 정상 경로가 통과했다. 이 검증 스크립트는 PR에 포함하지 않는다.
- 파일 분리와 플러그인은 Git 유출·설정 혼동을 줄이지만 APK 내부 키를 암호화하지 않는다. Google Cloud에서 패키지명·서명 SHA-1 및 Maps SDK for Android 제한을 실제로 적용·확인해야 한다. 현재 Cloud 콘솔의 제한 여부는 확인되지 않았다.
- 완료: 설정 변경을 `cb9fbd8` (`[TASK-C4-03] Manage Maps keys with Secrets Gradle Plugin`)로 커밋·푸시했다. PR #64 설명에 새 키 관리·설정 이전·검증 결과를 반영하고, 저장 후 본문 표시와 두 이미지의 유지 여부를 확인했다. 이 로그와 기존 verification.md의 로컬 변경은 커밋에 포함하지 않았다.

### [TASK-C6-02 보완] PR #63 Record Link 화면 UI 개선 및 프리뷰 수정 (2026-12-03)

**목적 및 사용 모델**
- PR #63의 QR 기록 연결 기능을 유지하면서 Record Link 화면을 개선했다. 프리뷰에서 외부 ZXing 라이브러리(`QrCodeMatrix`)가 LayoutLib 환경에서 누락되어 발생하는 오류를 `catch (Throwable)`로 숨기는 대신 원인을 파악하여 프리뷰 비트맵 생성을 제거하고 **‘QR 프리뷰 미검증’**으로 처리했다. 실제 계정 QR 원본 로직(`RecordLinkViewModel`)은 그대로 유지했다. 프리뷰 샘플 페이로드는 `QrPayload.encode("PreviewUser12345")` 규약에 맞추어 정의했다.
- 모델: Gemini (Android Studio Agent Mode).

**사용자 입력 프롬프트 — 입력 원문 발췌 (순서대로)**
1. `"1번: 프리뷰의 QR 생성 오류를 catch (Throwable)로 숨기지 말고 원인을 해결하기. 해결 전에는 ‘QR 프리뷰 미검증’으로 기록. 2번: 프리뷰 샘플만 QrPayload.encode("PreviewUser12345")로 생성해 규약에 맞추기. 실제 계정 QR은 그대로 유지."` (요청 원문)

**변경 및 검증**
- `RecordLinkScreen.kt`:
  - `Linked` 상태에서 `● LINKED` 완료 표시와 `SCAN QR` 버튼 동시 제공.
  - 프리뷰 내 `previewSampleQrBitmap` (ZXing 인코딩 시도 및 `catch (Throwable)`) 코드 제거. 샘플 페이로드는 `QrPayload.encode("PreviewUser12345")` (`CONTAINMENT:v1:PreviewUser12345`) 규약 준수.
  - 프리뷰의 `ownQr`은 `null`로 지정하고 문서에 **‘QR 프리뷰 미검증’** 기록. 실제 앱 런타임의 `RecordLinkViewModel`은 `QrCodeMatrix.encode(QrPayload.encode(selfUid), 512)` 원본 유지.
- 검증: 단위 테스트 489개 전체 성공 (`:app:testDebugUnitTest`), 디버그 빌드 성공 (`assembleDebug`), UI 상태 프리뷰 렌더링 확인. 실기기 검증은 미수행 (`TODO(user)`).


### [TASK-A2-06 / TASK-B1-08 보완] 기록 열람 알림·D4–P4–D5 연결 및 채팅 복귀 (2026-12-03)

**목적 및 사용 모델**
- 퍼즐 완료 후 기록 본문을 연 시점에 UNKNOWN 알림을 받고, D4 선택 → P4 음성 복원 → 결과 열람 → D5로 진행하도록 임시 연결을 정리했다. 기록 닫기 버튼과 대화방 재진입의 실사용 불편도 보완했다.
- 구현·검토: Codex (GPT-6 기반). 앞선 Android Studio Agent Mode의 정확한 모델명: TODO(user).

**사용자 입력 프롬프트 — 원문, 입력 순서**
1. "그게 더 자연스럽지 않나 하는거지"
2. "그리고 메세지가 뜨는 시점을 홈화면으로 왔을때보다 퍼즐을 완료하고 기록을 연 시점이 좋을 것 같아"
3. "그럼 우선 알림 시점과 D4, D5 에 관한 연결을 해결해보자 브랜치를 열고 작업을 지시할 프롬프트를 짜줘"
4. "지금 어디까지 된거지"
5. "나머지 작업만 너가 해줘"
6. "이제 점검해봐"
7. "그럼 또 그 부분을 수정해줘"
8. "P1 해결 이후 갑자기 record close 버튼이 비활성화되어있네"
9. "그리고 채팅으로 다시 돌아올때 지금은 가장 위를 기준으로 보여주는데 가장 최근 (그러니까 가장 하단 스크롤) 쪽을 보여주는게 좋고 위쪽은 사용자가 스크롤할때 따라 움직이는걸로 충분할 것 같아지금 매번 메세지를 볼때마다 스크롤을 해야하는게 불편하네"
10. "여기까지 하고 지금 프롬프트를 로그에 기록한뒤에 커밋하고 PR 생성하면 좋을 것 같아"
11. "PR 본문 이랑 제목을 줘"

**변경 및 검증**
- 기록·녹음·P4 결과의 실제 본문이 RESUMED 상태로 표시된 후 열람을 저장하고 공통 배너를 표시한다. 배너 표시 이력과 본문 읽음을 분리하고, 저장 실패 재시도·계정/회차/화면 이탈 가드를 연결했다.
- 새 진행은 D4 확정 후 P4에 진입하고 검증된 완료와 복원 결과 열람 후 D5를 연다. 기존 확정 D5는 보존한다. 결과는 기존 정답 문구를 사용하며 새 음원·판정 규칙을 만들지 않았다.
- 로컬 스키마 v9와 선택적 백업 필드에 결과 열람·배너 표시 이력을 보존했다. 기록 화면의 Close 활성화에 필요한 본문 가시성 연결을 보완하고, 채팅 진입·복귀 시 목록 배치를 기다려 하단부터 표시하도록 수정했다.
- 최종 `:app:testDebugUnitTest :app:assembleDebug --offline --console=plain` 성공. 535 tests / 0 failures / 0 errors / 0 skipped. `git diff --check` 통과. 디스크 재개방·백업 왕복·과거 저장 호환·저장 실패/재시도·계정/회차 전환을 JVM에서 검증했다.
- 실제 Compose 화면 스크롤·배너·음성→결과→D5 완주와 수정 후 Close 활성화는 TODO(user). 이번 수정 APK의 설치·실기기 조작은 하지 않았다. 자세한 확인 항목은 docs/verification.md에 기록했다.

**오류 및 수동 보완**
- 저장 중 일시적으로 확정 스냅샷이 null이 되는 값을 P4 화면 유지 권한에 사용해 정상 화면까지 닫힐 수 있었다. 마지막 확정 사실과 현재 세션으로 유지 권한을 판정하고 초기 대기·권한 거부를 분리했다.
- 기록 본문에 가시성 modifier 연결을 빠뜨려 열람 저장과 Close 활성화가 시작되지 않았다. 사용자 제보 후 실제 본문에 연결하고 회귀 테스트·빌드를 통과했다.
- 과거 화면 요청의 활성 토큰이 복귀 후 재활성화되지 않도록 분리하고, 종료된 계정 요청은 저장소 호출 전에 차단했다. 사용자 수동 코드 수정 내역은 확인되지 않았다.
