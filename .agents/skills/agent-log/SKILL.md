---
name: agent-log
description: In Android Studio Agent Mode, record each task or follow-up prompt before starting work, then update its weekly feature entry after the work. Also use when the user explicitly requests an agent log update.
---

# Agent log entry

Each student submits one log file per week. The course requires, per feature: purpose of agent use, key prompts, what the agent changed and verified, errors and manual fixes. The model used must be recorded.

## Steps
1. Resolve the current session user's GitHub ID from their explicit identification or verified account context. If identity is missing, conflicting, or ambiguous, ask for the GitHub ID before writing a personal log. Do not inspect credentials or tokens to identify the user.
2. Pick the week file from today's date:
   - up to 2026-11-13 → `agent-log-w1.md`
   - 2026-11-14 to 2026-11-20 → `agent-log-w2.md`
   - 2026-11-21 to 2026-11-27 → `agent-log-w3.md`
   - 2026-11-28 to 2026-12-04 → `agent-log-w4.md`
3. Open `docs/agent-log/<github-id>/<file>`. If it does not exist, create it from `docs/agent-log/TEMPLATE.md`.
4. Before task work in Android Studio Agent Mode, append the prompt to the relevant feature entry in the current week's file, or create the entry if needed. Keep one section per feature (task ID + title when assigned). Quote an exact key excerpt in its original language; never translate or paraphrase it as an actual prompt. Redact secrets as `<REDACTED>`. Mark outcomes as pending. Do not duplicate a prompt already recorded for the same request.
   - Record follow-up instructions before acting on them, including corrections and scope changes.
   - Preserve completed historical entries. Complete the current entry's pending results; add dated follow-up results when revisiting completed work.
   - If work spans weeks, record new requests and results in the current week's file and reference the earlier entry without moving it.
5. After work, complete the same entry from observed results in this conversation only:
   - Purpose: why the agent was used for this task.
   - Key prompts: the user's actual prompts, shortened, in order.
   - Changes and verification: files changed, tests run and their results, device checks actually done.
   - Errors and manual fixes: agent mistakes and what the user fixed by hand.
6. Record the model name shown in Android Studio.

## Rules
- Follow the current member's requested language for narrative explanations; always keep quoted prompts in their original language.
- Do not record success, test passes, or device checks in advance. If work stops, record what remains incomplete. Omit the errors section if there were no errors.
- Do not invent prompts, test results, or fixes. If something is unknown, write `TODO(user)` so the member fills it in.
- Keep each part to a few lines. The member reviews the entry before committing.