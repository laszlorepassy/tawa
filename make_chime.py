"""Synthesizes the chime of the sittings, a small singing bowl, into app/src/main/res/raw/chime.wav."""
import math
import struct
import wave
from pathlib import Path

TARGET = Path(__file__).resolve().parent / "app/src/main/res/raw/chime.wav"
RATE = 22050
SECONDS = 5.5
ATTACK = 0.012
FADE_OUT = 0.6
PEAK = 0.8
BASE = 330.0
# Of each partial: its multiple of the base (a bowl's are not whole numbers), its loudness, the seconds in which
# it falls to about a third, and the slow beat, in Hz, of the two close tones it is made of.
PARTIALS = [
    (1.0, 1.0, 1.9, 0.7),
    (2.76, 0.55, 1.2, 1.1),
    (5.18, 0.22, 0.6, 1.7),
    (8.16, 0.08, 0.25, 0.0),
]


def loudness(time):
    """The soft stroke at the start, and silence reached without a click at the end."""
    return min(1.0, time / ATTACK, (SECONDS - time) / FADE_OUT)


def sample(time):
    total = 0.0
    for multiple, level, decay, beat in PARTIALS:
        tone = 2 * math.pi * BASE * multiple * time
        pair = 0.65 * math.sin(tone) + 0.35 * math.sin(tone + 2 * math.pi * beat * time)
        total += level * math.exp(-time / decay) * pair
    return total * loudness(time)


def main():
    samples = [sample(n / RATE) for n in range(int(RATE * SECONDS))]
    scale = PEAK * 32767 / max(abs(value) for value in samples)
    with wave.open(str(TARGET), "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(RATE)
        file.writeframes(b"".join(struct.pack("<h", round(value * scale)) for value in samples))
    print(TARGET)


if __name__ == "__main__":
    main()
