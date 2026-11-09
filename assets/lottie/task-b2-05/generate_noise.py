"""Rebuild only the tutorial's deterministic vector TV static asset."""
import json
import math
from pathlib import Path
import random

ROOT = Path(__file__).resolve().parent
randomizer = random.Random(20510)
CELL = 2.5
RADIUS = 80.75
BUCKETS = 32


def fixed(value):
    return {"a": 0, "k": value}


groups = [[[] for _ in range(5)] for _ in range(BUCKETS)]
for row in range(68):
    for column in range(100):
        x, y = (column + .5) * CELL, (row + .5) * CELL
        radius = math.hypot(x - 125, y - 85) / RADIUS
        if radius >= 1:
            continue
        band = min(4, max(0, int((radius - .8) / .04) + 1)) if radius > .8 else 0
        groups[randomizer.randrange(BUCKETS)][band].append({
            "ty": "rc", "nm": "Noise / Pixel", "p": fixed([x, y]),
            "s": fixed([CELL, CELL]), "r": fixed(0), "d": 1,
        })

layers = []
for bucket, bands in enumerate(groups):
    colors = []
    for tick in range(45):
        roll = randomizer.random()
        value = randomizer.randrange(12, 28) if roll < .70 else (
            randomizer.randrange(45, 85) if roll < .95 else 160)
        colors.append([value / 255, value / 255, (value + (2 if value < 28 else 6)) / 255, 1])
    keys = [{"t": tick * 2, "s": color, "h": 1} for tick, color in enumerate(colors)]
    keys.append({"t": 90, "s": colors[0], "h": 1})
    shapes = []
    for band, pixels in enumerate(bands):
        if not pixels:
            continue
        shapes.append({"ty": "gr", "nm": f"Noise / Edge band {band}", "it": pixels + [
            {"ty": "fl", "nm": "Noise / Monochrome", "c": {"a": 1, "k": keys},
             "o": fixed([90, 79, 56, 34, 11][band]), "r": 1},
            {"ty": "tr", "p": fixed([0, 0]), "a": fixed([0, 0]),
             "s": fixed([100, 100]), "r": fixed(0), "o": fixed(100)},
        ]})
    layers.append({"ddd": 0, "ty": 4, "ind": bucket + 1,
        "nm": f"Noise / Pixel field {bucket + 1:02}", "sr": 1, "ip": 0, "op": 90, "st": 0,
        "ks": {"o": fixed(100), "r": fixed(0), "p": fixed([0, 0, 0]),
               "a": fixed([0, 0, 0]), "s": fixed([100, 100, 100])},
        "ao": 0, "shapes": shapes})

asset = {"v": "5.12.2", "fr": 30, "ip": 0, "op": 90, "w": 250, "h": 170,
         "nm": "Tutorial / Dense monochrome TV static", "ddd": 0, "assets": [],
         "layers": layers, "markers": [{"tm": 0, "cm": "loop", "dr": 90}]}
serialized = json.dumps(asset, separators=(",", ":")) + "\n"
for destination in [ROOT / "tutorial_noise_loop.json",
                    ROOT.parents[2] / "app/src/main/assets/lottie/tutorial_noise_loop.json"]:
    destination.write_text(serialized, encoding="utf-8")
print(f"Generated {sum(len(b) for g in groups for b in g)} pixels; {len(serialized)} bytes")
