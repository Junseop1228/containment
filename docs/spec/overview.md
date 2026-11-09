# Game Overview and Scenario

Basis: the 11/05 meeting decisions and the Notion task document. If they differ, the original wins, and this file is updated with it.

## 1. Progression structure
- The game proceeds in phases: intro → tutorial → phase 1 → phase 2 … → final choice → ending
- One phase is one cycle: puzzle → record view → UNKNOWN message received → next phase
- Messages arrive in the in-game virtual Messages app. The screens belong to UI (Junu); the trigger conditions and order belong to progression (Minji)

## 2. Confirmed sections
1. Intro: buy a used phone and explore its unfinished reset → tap to continue the reset → reset error (ERROR CODE 07-114-C)
2. Tutorial (diagnostic): practice device recovery actions. The current UI prototype is a three-step guide advanced with a Next button and no sensor judgment; the Group C shake judgment will be connected
3. First contact: show the UNKNOWN first-message banner over the home screen once → tapping it opens the UNKNOWN conversation in the Messages app. Dismissing the banner keeps the unread badge, and returning home does not show the banner again
4. Home exploration and P1 unlock: reading the first UNKNOWN message unlocks the `Containment` app (P1) on the home screen, which can then be opened
5. P1 tilt signal alignment: solve the three-stage signal alignment puzzle → the unlocked record (`SUBJECT-03 RECORD`) opens automatically
6. Home exploration: Messages, Settings, Device Info, Security, Storage, Device Care. Photos, notes and management records are in Storage/Archive

WIP required route: new game → intro (story/error) → tutorial → messages → home → P1 with real sensors → record unlocked

## 3. Undecided or unassigned (as of 11/05)
- Puzzle set and order from phase 2 on (undecided proposals: P2/P3/P4 puzzles, QR record recovery)
- Final choice (face down = reset, rotate = release) and the two endings
- Owners for items from the professor's feedback (real notifications, QR)
- When owners are assigned, update this section and `docs/tasks/` together

## 4. Input summary
- Tutorial shake: shake at the right intensity, then hold still (Group C connection pending)
- P1 tilt: tilt left and right to match the signal to the target range and hold it, three stages
- Unassigned proposals (P3 rotation, P4 sorting, final choice, QR): `docs/spec/c-sensor-judge.md`

## 5. Real Android features vs simulated features
- Real: sensors (gravity, linear acceleration), local storage, lifecycle handling. Vibration, camera (QR) and notifications have no owner yet
- Simulated: the home screen, in-game apps such as Messages, and their content
- The game never reads the real device's photos, contacts or messages

## 6. Schedule
- Week 2, 11/02–11/08: WIP demo route
- WIP interviews 11/09–11/13: 1–2 page summary (Completed / Incomplete / Roles / Ongoing issues) + live demo or short video, everyone in person
- Week 5, 11/23–11/29: verification, feature freeze / Week 6: defect fixes, presentation materials submitted 12/06
- Personal agent logs: w1 11/13, w2 11/20, w3 11/27, w4 12/04
