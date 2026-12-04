"""Build the self-contained P4 restored voice animation (30 fps, three seconds)."""

import json
import math
from pathlib import Path

CYAN = [0, 229 / 255, 1, 1]


def fixed(value):
    return {"a": 0, "k": value}


def animated(keys):
    return {"a": 1, "k": [
        {"t": time, "s": value, "o": {"x": 0.33, "y": 0}, "i": {"x": 0.67, "y": 1}}
        for time, value in keys
    ]}


def layer(index, name, position, shapes, scale=None, opacity=None):
    return {
        "ddd": 0, "ind": index, "ty": 4, "nm": name, "sr": 1,
        "ip": 0, "op": 90, "st": 0, "ao": 0,
        "ks": {"o": opacity or fixed(100), "r": fixed(0), "p": position,
               "a": fixed([0, 0, 0]), "s": scale or fixed([100, 100, 100])},
        "shapes": shapes,
    }


def rectangle(width, height, radius=0):
    return [
        {"ty": "rc", "d": 1, "s": fixed([width, height]), "p": fixed([0, 0]), "r": fixed(radius)},
        {"ty": "fl", "c": fixed(CYAN), "o": fixed(100), "r": 1},
    ]


def main():
    layers = []
    # A faint sweep resolves left to right, then disappears before the final pose.
    layers.append(layer(1, "Restored / resolving sweep",
                        animated([(0, [12, 48, 0]), (60, [348, 48, 0]), (89, [348, 48, 0])]),
                        rectangle(2, 76, 1), opacity=animated([(0, [0]), (12, [28]), (55, [20]), (65, [0]), (89, [0])])))
    for index in range(36):
        norm = (index - 17.5) / 17.5
        envelope = max(0.12, 1 - norm * norm)
        harmonic = abs(math.sin(index * 0.45) * 0.7 + math.sin(index * 0.85) * 0.3)
        height = round(8 + 58 * envelope * harmonic, 3)
        # Small irregular fragments converge into a stable, fully visible waveform.
        keys = [(0, [100, 28 + index % 5 * 8, 100]),
                (12, [100, 70 + index % 4 * 7, 100]),
                (27, [100, 52 + index % 3 * 11, 100]),
                (45, [100, 110, 100]), (63, [100, 100, 100]), (89, [100, 100, 100])]
        layers.append(layer(index + 2, f"Restored / voice bar {index + 1:02}",
                            fixed([22.5 + index * 9, 48, 0]), rectangle(4, height, 2),
                            scale=animated(keys), opacity=animated([(0, [48]), (45, [100]), (89, [100])])))
    layers.append(layer(38, "Restored / signal baseline", fixed([180, 48, 0]),
                        rectangle(336, 0.6), opacity=fixed(14)))
    animation = {
        "v": "5.7.4", "fr": 30, "ip": 0, "op": 90, "w": 360, "h": 96,
        "nm": "P4 / restored voice", "ddd": 0, "assets": [], "layers": layers,
        "markers": [{"tm": 63, "cm": "Signal stabilized", "dr": 27}],
    }
    path = Path(__file__).resolve().parents[1] / "app/src/main/assets/lottie/p4_voice_restored.json"
    path.write_text(json.dumps(animation, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"Generated {path.name}: 3s, {len(layers)} vector layers")


if __name__ == "__main__":
    main()
