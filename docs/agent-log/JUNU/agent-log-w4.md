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

