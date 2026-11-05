# CONTAINMENT

Sensor-driven SF mystery game — SeoulTech Mobile Programming 2026-2, Team 8 (김준우·홍민지·김준섭)

## 레포 구조
- `AGENTS.md` — Gemini Agent Mode 팀 규칙 (모든 프롬프트에 자동 포함)
- `DESIGN.md` — 화면 흐름·디자인 시스템·아키텍처 (팀 제출물)
- `.agents/skills/` — 필요 시 불러오는 작업 절차: `agent-log`, `puzzle-judge`, `sensor-input`, `verify-ac`
- `.aiexclude` — Gemini가 읽지 않을 비밀 파일 목록
- `docs/spec/` — 시나리오, 군 간 규약, C군 센서·판정 명세
- `docs/tasks/` — A·B·C군 Task 카드와 AC
- `docs/verification.md` — 실기기 검증 기록
- `docs/agent-tools/` — 공유용 MCP 설정 사본과 도구 설명
- `docs/agent-log/` — 개인 주간 Agent Log (`<github-id>/agent-log-wN.md`)
- Android 프로젝트 — TASK-B1-01에서 Android Studio New Project로 이 레포 루트에 생성

## 개발 규칙
- 프로젝트 코드는 Android Studio Agent Mode(Gemini)로만 작성한다. 다른 코딩 에이전트는 사용하지 않는다.
- 작업은 `feature/<task-id>-<slug>` 브랜치에서 하고 PR로 `main`에 합친다. 다른 팀원 1명이 리뷰한다.
- 에이전트 변경은 모두 검토 후 수락한다. 제출 코드는 누구든 설명할 수 있어야 한다.
- 비밀값(local.properties, 키스토어, API 키·토큰)은 커밋하지 않는다.

## Gemini 사용 예
- "TASK-C2-01 해줘. docs/tasks/C.md 카드 기준으로 계획부터 보여줘"
- "@puzzle-judge P3 링 판정 테스트 추가해줘"
- "@agent-log 방금 작업 로그 남겨줘"