---
name: agent-log
description: In Android Studio Agent Mode, record each task or follow-up prompt before starting work, then update its weekly feature entry after the work. Also use when the user explicitly requests an agent log update.
---

# Agent log entry

Follow `docs/agent-log/GUIDE.md` for the submission format and writing principles. Each student submits one file per week, with a week header and one entry per feature. Use `Goal` and the `Requests and prompts` table from `docs/agent-log/TEMPLATE.md`; examples in the guide are references, not the member's work.

## Steps
1. Resolve the current session user's GitHub ID from their explicit identification or verified account context. If identity is missing, conflicting, or ambiguous, ask for the GitHub ID before writing a personal log. Do not inspect credentials or tokens to identify the user.
2. Pick the week file from today's date:
   - up to 2026-11-13 → `agent-log-w1.md`
   - 2026-11-14 to 2026-11-20 → `agent-log-w2.md`
   - 2026-11-21 to 2026-11-27 → `agent-log-w3.md`
   - 2026-11-28 to 2026-12-04 → `agent-log-w4.md`
3. Open `docs/agent-log/<github-id>/<file>`. If it does not exist, create it from `docs/agent-log/TEMPLATE.md`. Fill in the week/date range, Name / Student ID, Model(s) used, and the member's changes to team Agent Tools. Keep unknown values as `TODO(user)`; application implementation is not an Agent Tools change.
4. Before task work in Android Studio Agent Mode, append the prompt to the relevant feature entry in the current week's file, or create the entry if needed. Keep one section per feature (task ID + title when assigned). Quote an exact key excerpt in its original language; never translate or paraphrase it as an actual prompt. Redact secrets as `<REDACTED>`. Mark outcomes as pending. Do not duplicate a prompt already recorded for the same request.
   - Record follow-up instructions before acting on them, including corrections and scope changes.
   - Preserve completed historical entries. Complete the current entry's pending results; add dated follow-up results when revisiting completed work.
   - If work spans weeks, record new requests and results in the current week's file and reference the earlier entry without moving it.
5. After work, complete the same entry from observed results in this conversation only:
   - Goal: why the agent was brought into the feature.
   - Requests and prompts: retain the columns `#`, `Request summary`, `Actual prompt (key part)`, and `Why it worked (or didn't)`.
   - Explain the context and outcome of meaningful requests. If the output was used as-is, explain why it was sufficient; if changed, describe the changes and distinguish agent revisions from manual edits.
   - Add concise changes/verification notes when useful, recording only checks actually performed. Add an Errors section only when errors occurred.
6. Record the model name shown in Android Studio.

## Rules
- Follow the current member's requested language for narrative explanations; always keep quoted prompts in their original language.
- Do not record success, test passes, or device checks in advance. If work stops, record what remains incomplete. Omit the errors section if there were no errors.
- Do not invent prompts, test results, or fixes. If something is unknown, write `TODO(user)` so the member fills it in.
- Keep each part to a few lines. The member reviews the entry before committing.