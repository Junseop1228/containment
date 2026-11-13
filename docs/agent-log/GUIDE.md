# Agent Log Guide

> This document records how you used the coding agent (Android Studio Agent Mode) in each project week.
> **Individual submission:** every student writes and submits their own agent log, even in a team project.
> Record agent use **per feature**. Repeat the entry format below once for each feature you worked on.
> You don't need to record every interaction. Pick the **meaningful** ones.
> Keep one file per week: `agent-log-w2.md`, `agent-log-w3.md`, …

---

## Writing principles

- Write only about **your own** agent use. Don't copy a teammate's log or record their prompts as yours. If a teammate's work affected your feature, mention it briefly.
- Copy prompts exactly as you used them (in the language you actually used), and explain the context around them.
- If you used the agent's output as-is, say so honestly and explain **why** it was good enough.
- If you changed the agent's output, describe the change specifically.
- Never paste secrets (API keys, tokens, passwords) into prompts or into this log. Replace them with `<REDACTED>`.
- If there were no errors, leave out the Errors section.

---

## Week header (once at the top of each weekly file)

```
# Agent Log – Week N (MM/DD – MM/DD)

- Name / Student ID:
- Model(s) used: e.g., the default Gemini model, or another model selected in Android Studio
- My changes to the team's Agent Tools this week: e.g., added two rules to AGENTS.md, added the skill `sensor-debug-overlay` (the files themselves are team files; record only what you changed and why)
```

## Entry format (repeat for each feature)

```
## [Feature name]

**Goal**
Why you brought the agent into this feature.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | | | |
| 2 | | | |



```

### Examples

---

## Favorite Toggle

**Goal**
I wanted the heart-icon toggle logic for the place list quickly, so I could spend my time on the detail screen.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Favorite toggle | "Add a heart IconButton to each place card in PlaceListScreen. Tapping it fills the heart; tapping it again empties it." | Short and clear, so it worked on the first try. But it said nothing about when the state must survive. |
| 2 | Persist favorites | "Favorites must survive screen rotation, scrolling, and app restart. Move the state to PlaceViewModel and save the favorite IDs with DataStore Preferences." | Naming the exact survival conditions and the storage made the second attempt correct. |




---

## Shake to Refresh

**Goal**
I wanted a fun way to refresh the feed, and a quick start with SensorManager, which I had never used before.

**Requests and prompts**

| # | Request summary | Actual prompt (key part) | Why it worked (or didn't) |
|---|-----------------|--------------------------|---------------------------|
| 1 | Shake detection | "In FeedScreen, refresh the feed when the user shakes the phone. Use the accelerometer through SensorManager and show a 'Refreshing…' snackbar." | Naming the sensor and the expected feedback gave me a working draft. |
| 2 | Tuning from real data | "I shook the phone five times. Read the Logcat lines tagged SHAKE and suggest a threshold and a cooldown." | I gave the agent real numbers instead of asking it to guess. |
| 3 | Self-check | "Run the app on the emulator and check Logcat for errors after opening FeedScreen." | The agent deployed, read Logcat, and confirmed there were no exceptions. |



---
