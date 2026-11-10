"""Generate three overlapping, soft violet ripple bands for P1."""
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def fixed(value):
    return {"a": 0, "k": value}


def animated(values):
    keys = []
    for frame, value in enumerate(values):
        key = {"t": frame, "s": value}
        if frame < len(values) - 1:
            key.update(e=values[frame + 1], o={"x": [.333333], "y": [.333333]},
                       i={"x": [.666667], "y": [.666667]})
        keys.append(key)
    return {"a": 1, "k": keys}


layers = []
for index in range(3):
    phases = [((frame + index * 40) % 120) / 120 for frame in range(121)]
    shapes = []
    # Nested translucent strokes approximate a feathered band without blur effects.
    for width in range(96, 3, -4):
        shapes.append({"ty": "gr", "nm": f"Ripple / Soft band {width}", "it": [
            {"ty": "el", "p": fixed([0, 0]), "s": fixed([176, 176]), "d": 1,
             "nm": "Ripple / Circle"},
            {"ty": "st", "nm": "Ripple / Violet glow", "c": fixed([.58, .46, 1, 1]),
             "o": fixed(4.5), "w": fixed(width), "lc": 2, "lj": 2},
            {"ty": "tr", "p": fixed([0, 0]), "a": fixed([0, 0]),
             "s": fixed([100, 100]), "r": fixed(0), "o": fixed(100)},
        ]})
    layers.append({"ddd": 0, "ty": 4, "ind": index + 1,
        "nm": f"Ripple / Soft expanding band {index + 1} / Violet", "sr": 1,
        "ip": 0, "op": 120, "st": 0, "ao": 0,
        "ks": {"o": animated([[round(90 * math.sin(math.pi * p) ** .85, 4)] for p in phases]),
               "r": fixed(0), "p": fixed([240, 150, 0]), "a": fixed([0, 0, 0]),
               "s": animated([[round(p * 110, 4), round(p * 110, 4), 100] for p in phases])},
        "shapes": shapes})

asset = {"v": "5.12.2", "fr": 30, "ip": 0, "op": 120, "w": 480, "h": 300,
         "nm": "P1 / Three soft violet ripple bands", "ddd": 0, "assets": [],
         "layers": layers, "markers": [{"tm": 0, "cm": "loop", "dr": 120}]}
for layer in layers:
    for prop in ["o", "s"]:
        assert layer["ks"][prop]["k"][0]["s"] == layer["ks"][prop]["k"][-1]["s"]
serialized = json.dumps(asset, separators=(",", ":")) + "\n"
for target in [ROOT / "p1_ripple_loop.json",
               ROOT.parents[2] / "app/src/main/assets/lottie/p1_ripple_loop.json"]:
    target.write_text(serialized, encoding="utf-8")
print(f"Generated three ripple bands: {len(serialized)} bytes")
