# CONTAINMENT — Agent Rules

Use **Android Studio Agent Mode only** for project coding. Record the model used in your individual agent log.

## Sources
- `DESIGN.md`: UI flow, visual style, and component guidance derived from Figma.
- Approved project requirements: functional behavior and acceptance criteria. Do not infer approval from a proposal or old Figma screen.
- Existing source code: inspect before editing; it may not match the latest requirements.
- If sources conflict or information is missing, explain the issue instead of inventing a rule.

## Editing
1. Inspect relevant files and reusable components before changing code.
2. Make the smallest change needed; avoid unrelated refactoring and duplicate components.
3. Preserve public interfaces and other team members' work unless a coordinated change is approved.
4. Keep sensor/puzzle judgments separate from Compose rendering. Never treat an animation completing as gameplay success.
5. Do not change the global theme, fonts, or navigation behavior without approval.
6. Do not add a dependency, permission, or Android feature without explaining the need.

## Figma and tools
- Reuse the design described in `DESIGN.md`. Use Figma/MCP only when available; **MCP is optional**.
- Without MCP, use the documented design values and supplied screenshots/assets. State what could not be verified.
- Never claim to have inspected a Figma node or run a test unless actually done.

## Review and safety
- Before proposing acceptance, report changed files, reasons, checks performed, and remaining issues.
- All generated changes require human review. The team must be able to explain submitted code.
- Never commit secrets, tokens, keystores, or machine-local configuration.
