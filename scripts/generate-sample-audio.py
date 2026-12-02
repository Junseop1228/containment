"""Generate original, quiet mono PCM samples for the fictional in-game recorder."""

import math
import random
import struct
import wave
from pathlib import Path


RATE = 22050
DESTINATION = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"


def write_sample(name, seconds, kind):
    random_source = random.Random(kind)
    frames = bytearray()
    for index in range(RATE * seconds):
        time = index / RATE
        fade = min(1.0, time / 0.25, (seconds - time) / 0.4)
        noise = random_source.uniform(-1, 1)
        if kind == 1:
            # Short radio-carrier pulses, a low drone and soft static.
            gate = 1.0 if time % 1.4 < 0.16 or 0.36 < time % 1.4 < 0.72 else 0.0
            signal = 0.15 * gate * math.sin(2 * math.pi * 660 * time)
            signal += 0.035 * math.sin(2 * math.pi * 90 * time) + 0.025 * noise
        elif kind == 2:
            # Repeating diagnostic sweeps with a quiet acknowledgement tone.
            phase = time % 2
            signal = 0.12 * math.sin(2 * math.pi * (220 * phase + 110 * phase**2))
            signal *= min(1.0, phase / 0.04, (2 - phase) / 0.1)
            signal += 0.035 * math.sin(2 * math.pi * 880 * time) * (phase > 1.7)
        else:
            # A subdued unstable carrier and filtered-amplitude radio interference.
            signal = 0.05 * noise * (0.6 + 0.4 * math.sin(2 * math.pi * 0.6 * time))
            signal += 0.065 * math.sin(2 * math.pi * 73 * time)
            signal += 0.035 * math.sin(2 * math.pi * 241 * time + 2 * math.sin(time))
        frames.extend(struct.pack("<h", int(max(-1, min(1, signal * fade)) * 32767)))
    DESTINATION.mkdir(parents=True, exist_ok=True)
    with wave.open(str(DESTINATION / name), "wb") as output:
        output.setnchannels(1)
        output.setsampwidth(2)
        output.setframerate(RATE)
        output.writeframes(frames)


if __name__ == "__main__":
    write_sample("transmission_signal.wav", 12, 1)
    write_sample("system_diagnostic.wav", 10, 2)
    write_sample("unknown_interference.wav", 14, 3)
