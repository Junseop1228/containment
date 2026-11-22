# TASK-B2-05 — P3 light reader asset draft

키워드: **Veritas Lux Mea**. 에셋 제작만 포함하며 P3 화면·센서·정답 판정·진행 연결은 포함하지 않는다. TASK-B2-03 화면 연결 전 검토용이다.

## Assets

All files are transparent 640 × 348, 30 fps, 120 frames (4 seconds). Each file is a complete reader, not an overlay. Replace the current asset at identical bounds. Letterforms use vector paths; no external fonts, images, masks, expressions, or effects are required.

| File | Display / playback |
|---|---|
| `p3_reader_idle_loop.json` | Neutral reader; loop while awaiting valid input |
| `p3_veritas_bright_loop.json` | `V _ R _ T _ S`; loop in bright state, stage 1 |
| `p3_veritas_dark_loop.json` | `_ E _ I _ A _`; loop in dark state, stage 1 |
| `p3_lux_bright_loop.json` | `L _ X`; loop in bright state, stage 2 |
| `p3_lux_dark_loop.json` | `_ U _`; loop in dark state, stage 2 |
| `p3_mea_bright_loop.json` | `M _ A`; loop in bright state, stage 3 |
| `p3_mea_dark_loop.json` | `_ E _`; loop in dark state, stage 3 |
| `p3_reader_success.json` | Full phrase fades in; play once only after confirmed success, hold final frame |

Warm amber identifies bright exposure; violet identifies dark exposure; cyan identifies idle and success. Character slots keep the same coordinates across exposure states. Breathing opacity and the scanning line are ambient decoration, not light measurements or timers.

## UI handoff

- Select the asset from the externally supplied stage and stable light state. Never alternate bright/dark automatically in gameplay.
- Stop playback when paused or off-screen. Use idle only for awaiting a valid reading, not to imply support on unsupported hardware.
- Native Compose supplies instructions, accessible text, collected clues, input and submit controls. Lottie contains no interactive hit targets.
- Success and stage changes must come from confirmed judgment events. Animation completion never grants success (AC-B2-02).
- Lux thresholds, sensor lifecycle and persistence are outside this asset change. Do not infer thresholds from animation timing.
- `preview.html` is a standalone desktop visual demo; its buttons simulate states and do not read a sensor.

## Reproduction and verification

Run `python assets/lottie/p3-light/generate.py` from the repository root to regenerate the eight source files and identical Android asset copies.

Run `node verify.cjs <absolute playwright module path> <absolute lottie-web 5.12.2 player script path>` to render the source assets in headless Edge.

Verified: all eight assets loaded in lottie-web 5.12.2 SVG; no page errors; frames 0 and 30 differ; source and Android copies match byte for byte. The contact sheet was visually inspected for letter placement and clipping. See `previews/verification.json` and `previews/p3-states.png`.

Still required: actual Android Lottie parsing/rendering, small-screen readability, performance and lifecycle checks after integration. Full B2 acceptance criteria are not completed by this asset-only draft. No real-device test was performed.
