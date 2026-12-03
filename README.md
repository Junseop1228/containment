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

## Google Maps setup (TASK-C4-03)

1. Enable Maps SDK for Android in the team's billing-enabled Google Cloud project and obtain an API key. Restrict it to Maps SDK for Android and the Android package `com.example.containment`; register each developer's signing certificate SHA-1.
2. In the project root's `local.properties`, keep the existing SDK settings and add this line without quotes:

   ```properties
   MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
   ```

3. Sync Gradle, rebuild and reinstall the app. Open Maps from the game home screen to check map rendering.

`local.properties` is already ignored by Git. Each teammate configures their own local copy; do not commit or paste actual keys into documentation. A nonblank project-local key takes priority over the existing `MAPS_API_KEY` Gradle property fallback. Without either setting, the screen shows its map configuration guidance and keeps Open in Maps available. A configured key still requires valid API, billing and signing restrictions to load the map.

## Development rules
- Project code is written only with Android Studio Agent Mode (Gemini). No other coding agents are used.
- Work on a `feature/<task-id>-<slug>` branch and merge into `main` through a PR reviewed by one other member.
- Review every agent change before accepting it. Anyone on the team must be able to explain the submitted code.
- Never commit secrets (local.properties, keystores, API keys or tokens).

## Example Gemini prompts
- "Do TASK-C2-01. Show me the plan first, based on the card in docs/tasks/C.md."
- "@puzzle-judge Add tests for the P3 ring judgment."
- "@agent-log Log the task I just finished."
