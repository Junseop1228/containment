# TASK-B2-05 — P2 receiver asset draft

2026-11-11. 사용자 제공 이미지의 장비 윤곽과 종이 매뉴얼 분위기를 참고한 신규 벡터 에셋. 기존 검정/시안 UI 유지. **에셋 제작 범위이며 앱 연결·진동·정답 판정·진행 이벤트는 미구현이다.**

## Assets

All receiver layers share a transparent 640×320 canvas at 30 fps. Render overlays at exactly the same bounds; do not independently crop them.

| File | Playback |
|---|---|
| `p2_receiver_idle_loop.json` | Damaged receiver, frames 0–120, loop |
| `p2_receiver_receiving_loop.json` | Receiver with ambient waveform, frames 0–120, loop; replaces idle |
| `p2_receiver_restore.json` | Overlay. Scrub to frames 0/30/60/90 for 0/1/2/3 decoded letters; hold final frame |
| `p2_signal_on.json` | Static overlay. Show ONLY while shared Morse playback state is ON; hide during gaps |
| `p2_receiver_success.json` | Overlay, 3 seconds, once after confirmed success; decorative only |
| `p2_manual_paper.json` | Static 640×860 paper backing; Compose controls move/scale/rotation and scrollable text |

Do not play restoration on a timer. No animation completion is a puzzle success event (AC-B2-02). Ambient waveform is not Morse data. Inactive/pause/exit must stop playback and hide the signal overlay. Restore segments reflect confirmed letters, independent of signal state. The SVG preview demonstrates composition, not gameplay or haptic synchronization.

## UI handoff (TASK-B2-03, not implemented here)

- Horizontal receiver; three letters E → A → R. Actual input and judgment remain outside Lottie.
- Paper document expands to center. Render alphabet A–Z, numbers 0–9 and examples as readable native text. Small screens scroll instead of shrinking the chart. Examples: A (`·—`), D (`—··`), CAT (`—·—· / ·— / —`). Do not print puzzle answers in examples.
- In debug builds, receiver-area taps advance preview animation states. Document and input interactions must remain usable. Release must not contain the debug advance path.
- Required real-device checks: Android Lottie parsing, clipping, small-screen layout, performance, lifecycle pause, shared light/vibration timing. No such checks have been performed by this asset task.

## Verification

The six source JSON files match their Android copies byte for byte. Actual lottie-web SVG rendering in headless Edge passed: all assets loaded, animation captures at frames 0 and 30 differed, and no browser page errors occurred. Receiver composition and paper captures were visually inspected; an initial shape stacking issue was corrected and rendering was repeated successfully. See `previews/verification.json` and PNG captures. Temporary authoring/verification scripts are not included, per the requested assets-and-README-only scope. No app dependencies changed. Android compatibility remains unverified. The full screen AC is not completed by an asset-only change.
