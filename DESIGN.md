# CONTAINMENT — UI Design Guide

## 1. Screen flow and authority
- Recent start/ending Figma: `CONTAINMENT - start and ending` (node `35:18`).
- Main prototype Figma: `CONTAINMENT Prototype` (node `19:4`).
- Recent start: **Setup → Reset Error → Recovery Diagnostic → First Contact → Connection Blocked**.
- Recent final: **Required Records → Compare Outcomes → Ready → Physical Confirmation → Outcome**.
- The current approved functional requirements determine actual navigation, endings, gating, and sensor success. Legacy three-ending screens are **not** proof that a no-input ending exists.
- Avoid creating a second screen for a state that can be expressed by reusing an existing screen.

## 2. Visual identity
**The phone is both the controller and the game world.** The OS changes meaning from NORMAL → REPURPOSED → CONFLICT, without losing readability. Prefer text, thin borders, cards, values, dots, rings, and progress indicators. Avoid decorative horror fonts, gore, random glitches, heavy gradients, and 3D effects. **Repurposing, not random glitching.**

| UI meaning | Recent start/ending | Main prototype |
|---|---|---|
| Screen | `#09090B` | `#08080A` |
| Surface | `#111116` | `#111115` |
| Border | `#2A2A31` | `#1E1E24` |
| Primary text | `#F4F4F5` | `#EAEAEF` |
| Secondary text | `#8B8B95` | `#8A8A93` |
| Signal cyan | `#00E5FF` | `#00F0FF` |
| Error red | `#FF4040` | `#FF3B30` |

Additional observed states: caution `#FFB020`, ready `#35D07F`. Do not use colors as moral labels or as the only status indicator. Maintain the palette of the screen family being edited; do not silently unify the two systems.

## 3. Typography and layout
- Recent flow: **Roboto Mono**, line height **145%**; screen title 22 Bold, body 14 Regular, button 14 Bold, data 12–13, labels 11 Bold.
- Main prototype: **Geist Mono**; header 14 SemiBold, data 12, metadata 10–11. Older Newsreader Italic dialogue is a legacy pattern, not a default for new screens.
- Figma reference frame: **402 × 874**. Recent screen: 24 horizontal padding, top 18, bottom 22, common gap 16. Primary buttons: **354 × 52**, radius **10**; recent cards often radius **12**.
- These are **Figma observations, not direct dp/sp requirements**. Account for Compose system insets, font scaling, and device dimensions. Preserve existing alignment and spacing rather than applying global normalization.
- System voice uses structured technical labels; Unknown/SUBJECT-03 uses short, human sentences. Preserve approved copy and story ambiguity.

## 4. Components and states
Reuse existing patterns before creating new ones: Status Bar, Screen Header, Information Row, Warning Card, System/Unknown Notification, Sensor Visualization, Progress Bar, Archive Record, Action Stack.

- Figma remote button instances: Primary (`35:38`), Secondary (`35:124`), Danger (`35:178`): 354 × 52, radius 10, 14 Bold. Preserve instance usage when editing Figma; use exposed Label text. Do not assume all visual patterns are native components.
- New interaction states should generally extend existing patterns; verify whether disabled/loading states actually exist.
- Sensor visuals should correspond to input: tilt marker, rotation ring, shake intensity, face-down progress. An unstable/paused input must not be represented as success.
- Animate sparingly (observed suggestion: 150–300ms); animation completion must never trigger puzzle completion.
- Final actions require explicit start; show cancellation and no automatic selection unless approved requirements say otherwise.

## 5. Implementation and review
- Kotlin + Jetpack Compose. Prefer reusable composables, Material 3 theming where consistent with the Figma screen, and explicit UI states.
- When Figma access works, inspect the target screen/node and existing components. **When it fails, use this guide plus supplied exported images/assets; report unverified differences.**
- Before accepting UI changes, compare layout and text on an emulator/real device; check clipping, readability, navigation, state labels, and any mismatch with Figma.
- Do not alter core colors/fonts or detach Figma components without team approval. Document intentional differences.
