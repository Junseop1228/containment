# Agent tools

과목 Agent 사용 보충 규정에 따른 팀 공유 도구 목록.

- 에이전트: Android Studio Agent Mode(Gemini)만 사용. 다른 코딩 에이전트는 프로젝트 코드에 사용 금지.
- `AGENTS.md`(루트): 모든 프롬프트에 자동 포함되는 팀 규칙. Android Studio의 프로젝트 Rules는 `.idea/`에 저장되어 `.gitignore`에서 제외되므로, 팀 규칙은 `AGENTS.md`에만 둔다.
- `.agents/skills/`: 필요할 때만 불러오는 작업 절차. 채팅 입력창에서 `@`로 직접 호출할 수 있다.
- `.aiexclude`: Gemini가 읽지 못하게 할 파일(비밀값).
- MCP: 실제 설정은 각자 Android Studio 설정에 둔다. 서버를 추가하면 토큰을 `<REDACTED>`로 바꾼 사본을 `mcp.redacted.json`에 반영한다. 토큰이 들어간 로컬 사본이 필요하면 `mcp.local.json`으로 두며 이 파일은 `.aiexclude`·`.gitignore` 대상이다.
- 개인 산출물: 주간 Agent Log는 `docs/agent-log/<github-id>/agent-log-wN.md`, 최종 회고는 각자 `retrospective.md`.