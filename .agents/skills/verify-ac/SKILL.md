---
name: verify-ac
description: Verify a finished task against its acceptance criteria, run unit tests, and record real-device checks. Use when the user asks to verify, test, or check a task before a pull request.
---

# Verify acceptance criteria

## Steps
1. Read the task card in `docs/tasks/<group>.md` and list its AC IDs.
2. Run the unit tests for the touched module and report pass/fail per test.
3. Map each AC to the tests that cover it. Mark any AC with no test as "manual".
4. For manual or device AC, write exact steps the user should perform on the connected device. If the agent can deploy and read Logcat, run the steps and report what was observed.
5. Append one row per checked AC to the table in `docs/verification.md`. Leave "result" as `TODO(user)` for checks the user has not confirmed.

## Rules
- Never mark an AC as passed without a test result or a user-confirmed device check.
- Sensor behaviour must be confirmed on a real device, not only on the emulator.