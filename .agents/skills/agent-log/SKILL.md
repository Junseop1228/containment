---
name: agent-log
description: Write or update the member's weekly agent log after a task is finished. Use when the user says "log this", "agent log", "에이전트 로그", or when a task from docs/tasks is completed.
---

# Agent log entry

Each student submits one log file per week. The course requires, per feature: purpose of agent use, key prompts, what the agent changed and verified, errors and manual fixes. The model used must be recorded.

## Steps
1. Ask for the member's GitHub ID if it is not known in this conversation.
2. Pick the week file from today's date:
   - up to 2026-11-13 → `agent-log-w1.md`
   - 2026-11-14 to 2026-11-20 → `agent-log-w2.md`
   - 2026-11-21 to 2026-11-27 → `agent-log-w3.md`
   - 2026-11-28 to 2026-12-04 → `agent-log-w4.md`
3. Open `docs/agent-log/<github-id>/<file>`. If it does not exist, create it from `docs/agent-log/TEMPLATE.md`.
4. Append one section per feature (task ID + title). Never rewrite earlier sections.
5. Fill the four required parts from this conversation only:
   - Purpose: why the agent was used for this task.
   - Key prompts: the user's actual prompts, shortened, in order.
   - Changes and verification: files changed, tests run and their results, device checks actually done.
   - Errors and manual fixes: agent mistakes and what the user fixed by hand.
6. Record the model name shown in Android Studio.

## Rules
- Do not invent prompts, test results, or fixes. If something is unknown, write `TODO(user)` so the member fills it in.
- Keep each part to a few lines. The member reviews the entry before committing.