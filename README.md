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
2. Copy `secrets.properties.example` to `secrets.properties` in the project root and replace the placeholder without quotes:

   ```properties
   MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
   ```

3. Sync Gradle, rebuild and reinstall the app. Open Maps from the game home screen to check map rendering.

Secrets Gradle Plugin reads `secrets.properties` and supplies the key to the manifest. This file is ignored by Git; each teammate configures their own copy. `local.defaults.properties` contains a safe placeholder so debug builds work without a key and show the map configuration guidance. Release builds reject blank/example/default keys. A configured key still requires valid API, billing and signing restrictions to load the map; the build does not verify those settings.

Migration: manually move your `MAPS_API_KEY` setting from `local.properties` or user Gradle properties to `secrets.properties`. Keep SDK paths in `local.properties`; the Maps setup no longer reads keys from that file or Gradle properties. Do not commit or paste actual keys into documentation.

For separate development and distribution keys, use the plugin's optional Git-ignored `debug.properties` and `release.properties` in the project root. A build-type file overrides `secrets.properties`. Restrict the development key to the team's debug signing SHA-1 fingerprints and the release key to the distribution certificate; restrict both to Maps SDK for Android. For Google Play distribution, use the Play app signing certificate fingerprint. Signing keystores and passwords must be managed separately. CI can create these ignored properties files from its secret store before building; do not print their contents.

## Development rules
- Project code is written only with Android Studio Agent Mode (Gemini). No other coding agents are used.
- Work on a `feature/<task-id>-<slug>` branch and merge into `main` through a PR reviewed by one other member.
- Review every agent change before accepting it. Anyone on the team must be able to explain the submitted code.
- Never commit secrets (local.properties, keystores, API keys or tokens).

## Example Gemini prompts
- "Do TASK-C2-01. Show me the plan first, based on the card in docs/tasks/C.md."
- "@puzzle-judge Add tests for the P3 ring judgment."
- "@agent-log Log the task I just finished."
