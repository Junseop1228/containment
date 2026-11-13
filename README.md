# CONTAINMENT

Sensor-driven SF mystery game — SeoulTech Mobile Programming 2026-2, Team 8 (Junu Kim, Minji Hong, Junseop Kim)

## Repository structure
- `AGENTS.md` — team rules for Gemini Agent Mode (included in every prompt automatically)
- `DESIGN.md` — screen flow, design system and architecture (team deliverable)
- `.agents/skills/` — task procedures loaded on demand: `agent-log`, `puzzle-judge`, `sensor-input`, `verify-ac`
- `.aiexclude` — secret files Gemini must not read
- `docs/spec/` — scenario, contracts between groups, and the Group C sensor and judgment spec
- `docs/tasks/` — task cards and acceptance criteria for Groups A, B and C
- `docs/verification.md` — real-device verification records
- `docs/agent-tools/` — shared copy of the MCP settings and tool notes
- `docs/agent-log/` — personal weekly agent logs (`<github-id>/agent-log-wN.md`)
- Android project — created at the repository root with Android Studio New Project in TASK-B1-01

## Development rules
- Project code is written only with Android Studio Agent Mode (Gemini). No other coding agents are used.
- Work on a `feature/<task-id>-<slug>` branch and merge into `main` through a PR reviewed by one other member.
- Review every agent change before accepting it. Anyone on the team must be able to explain the submitted code.
- Never commit secrets (local.properties, keystores, API keys or tokens).

## Example Gemini prompts
- "Do TASK-C2-01. Show me the plan first, based on the card in docs/tasks/C.md."
- "@puzzle-judge Add tests for the P3 ring judgment."
- "@agent-log Log the task I just finished."
