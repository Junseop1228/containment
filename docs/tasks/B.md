# Group B Tasks — UI (owner: Junu Kim)

11/05 meeting: Junu owns the UI. A virtual Messages app screen is newly needed. Puzzle screens only display the judgment state they receive (`docs/spec/contracts.md` section 4).
The summary below was moved from the Notion task document. The owner refines and updates it.

## B1 App skeleton, intro and navigation
- TASK-B1-01 Compose project, package structure, common theme and run instructions in the README (created at this repository root, next to `AGENTS.md`)
- TASK-B1-02 Screen routes, arguments, back navigation and puzzle abort rules → `docs/spec/contracts.md` section 1
- TASK-B1-03 Intro and temporary puzzle screens, first route with a fake success event / B1-04 real connection of the WIP route / B1-05 navigation and return verification
- AC-B1-01 Another member can build and run the project they receive
- AC-B1-02 Complete the WIP route from a new game with real sensors
- AC-B1-03 No lock bypass or duplicate screens from repeated taps or back navigation

## B2 Puzzle screens and Lottie
- TASK-B2-01 Common puzzle frame / B2-02 P1 screen / B2-03 P2 and P3 screens / B2-04 P4 screen / B2-05 Lottie effects / B2-06 hint and fallback display verification
- AC-B2-01 Matching display for each injected state; abort events forwarded
- AC-B2-02 An animation ending alone never produces success
- AC-B2-03 No-progress hint; sound and vibration distinguishable during face-down

## B3 Final choice, endings and presentation
- TASK-B3-01 Choice screen / B3-02 choice result wiring / B3-03 endings and new game / B3-04 WIP materials / B3-05 English presentation / B3-06 final submission check
- AC-B3-01 Cancelling before confirmation continues exploration
- AC-B3-02 After replaying an ending, the result matches the saved state
- AC-B3-03 The presentation materials match the behavior of the submitted build

## Weekly goals
- Week 2: real WIP route, P1 screen, WIP materials / Week 3: P2 and P3 screens, basic choice and ending screens / Week 4: P4 screen, two endings / Week 5: effects and verification / Week 6: presentation submitted 12/06
