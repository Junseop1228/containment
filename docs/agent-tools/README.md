# Agent tools

Shared team tools, following the course's Agent Usage Supplement.

- Agent: Android Studio Agent Mode (Gemini) only. Other coding agents must not be used for project code.
- `AGENTS.md` (root): team rules included in every prompt. Android Studio stores project Rules in `.idea/`, which `.gitignore` excludes, so the team rules live only in `AGENTS.md`.
- `.agents/skills/`: task procedures loaded only when needed. They can be called directly with `@` in the chat input.
- `.aiexclude`: files Gemini must not read (secrets).
- MCP: the actual settings stay in each member's Android Studio settings. When a server is added, put a copy with every token replaced by `<REDACTED>` in `mcp.redacted.json`. A local copy with tokens, if needed, goes in `mcp.local.json`, which is listed in both `.aiexclude` and `.gitignore`.
- Personal deliverables: weekly agent logs in `docs/agent-log/<github-id>/agent-log-wN.md`, and each member's final `retrospective.md`.
