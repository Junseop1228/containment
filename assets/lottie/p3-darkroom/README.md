# TASK-B2-05 — P3 Remember Our Days

사진을 현상하면서 UNKNOWN의 잊힌 추억을 복원하는 벡터 Lottie 시안. 문구는 **REMEMBER / OUR / DAYS**. 벤치에 남은 가방, 두 잔, 창가의 책, 함께 걷던 길을 표현한다. 실제 사진이나 개인정보는 사용하지 않는다.

## 단계별 에셋

| 단계 | 노출 에셋 | 사진 / 조각 | 프레임 중심 |
| --- | --- | --- | --- |
| 1 | `p3_darkroom_remember_exposure.json` | 4장: RE / MEM / BE / R | 15 / 45 / 75 / 105 |
| 2 | `p3_darkroom_our_exposure.json` | 2장: O / UR | 30 / 90 |
| 3 | `p3_darkroom_days_exposure.json` | 3장: D / A / YS | 20 / 60 / 100 |

각 단계의 `_idle.json`은 같은 사진 배치에서 글자만 숨긴 대기 에셋이다. `p3_darkroom_idle.json`은 첫 단계의 4장 배치다. `p3_darkroom_success.json`은 세 사진에 REMEMBER / OUR / DAYS 전체 문구를 순차적으로 드러낸다.

모두 투명 배경 720×900, 30fps, 프레임 0–120(op=121). 외부 폰트·이미지·효과 없이 shape layer만 사용한다. 4장은 2×2, 2장은 크게 위아래, 3장은 세로로 엇갈린 구성이다. 비율을 유지하여 표시한다.

## 노출과 판정

- 노출 에셋은 자동 재생하지 않고 실제 센서 입력에 대응하는 progress로 scrub한다.
- 중심 ±6 프레임은 글자가 완전히 보이는 구간, ±14 바깥에서는 숨겨진다. 0과 120에서는 모두 숨겨진다.
- marker `photo_01_exposure` 등은 각 사진의 중심 프레임을 가리킨다. 프레임은 lux가 아니다.
- 사진 발견 순서는 자유롭다. 4개의 조도 영역을 실제 기기에서 안정적으로 구분할 수 있는지는 별도 검증이 필요하다. 이 파일이 센서 임계값을 확정하지 않는다.
- 수집 유지 시간, 정답 판정, 완료 이벤트와 저장은 앱 코드의 책임이다. Lottie 재생 종료로 성공을 판정하지 않는다.
- 완료 연출은 확정된 성공 후 한 번 재생하고 마지막 프레임을 유지한다.

## 앱 연결 인계 — 아직 미구현

현재 Kotlin 화면/judge의 기존 VERITAS/LUX/MEA 및 3장 고정 구성을 위 표에 맞게 변경해야 한다. 이번 작업은 에셋만 변경했으며 센서/judge/story/navigation/UI 코드는 수정하지 않았다. 기존 `veritas/lux/mea` 노출 파일은 현재 앱 참조를 깨뜨리지 않도록 보존한 구버전이며 새 프리뷰에는 포함하지 않는다. 공통 idle/success는 새 콘셉트로 갱신되었으므로 현재 앱에는 신구 콘텐츠가 혼재할 수 있다. 앱 연결 완료 전 게임 플레이 검증 완료로 간주하지 않는다.

단계가 바뀌면 Photo 01, 수집 상태, 입력, 유지 시간을 해당 단계로 갱신한다. 단계별 idle을 사용한다. 하단에는 한 단어 전체의 자리를 고정하고 발견한 부분만 표시하며 연속된 밑줄 하나를 사용한다. 사진 선택 버튼, 밑줄, 입력 필드는 Compose에서 구현한다. 밝은 시안 버튼에는 어두운 글자와 아이콘을 사용한다.

## 미리보기 및 재생성

`preview.html`은 자체 포함된 웹 미리보기이며 갤러리 진입 화면을 제안한다. 실제 앱 내 갤러리 연결은 포함하지 않는다. 노출 슬라이더와 수동 조각 표시 버튼은 검토용 시뮬레이션이다. 센서나 정답 판정은 없다. 단계 변경 시 첫 사진 구간으로 돌아가고 수집 표시가 초기화된다.

- `python assets/lottie/p3-darkroom/generate.py`
- `python assets/lottie/p3-darkroom/build_preview.py`
- `node assets/lottie/p3-darkroom/verify.cjs <playwright module absolute path>`

## 검증 (2026-11-13)

8개 에셋 lottie-web SVG / headless Edge 로드 성공, page error 0. 소스와 Android assets 사본의 바이트 일치 및 노출 프레임 차이를 확인했다. 360×640, 390×844 미리보기에서 컨테이너 넘침 없음. 4/2/3장 및 전체 문구 완료 화면을 직접 이미지로 확인했다. 결과는 `previews/verification.json`에 기록했다.

Android Lottie 렌더링, 실기기 조도 보정과 4개 영역 구분, Compose 화면 및 실제 게임 진행은 TODO(user). 이번 에셋 변경에서는 Android 빌드/단위 테스트를 실행하지 않았다.
