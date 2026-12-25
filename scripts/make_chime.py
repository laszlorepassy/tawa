"""Synthesizes the sounds a sitting can begin and end with into app/src/main/res/raw: see GongSound.kt."""
import math
import struct
import wave
from pathlib import Path
from typing import NamedTuple

TARGET = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
RATE = 22050


class Partial(NamedTuple):
    # Of the base; those of a bowl or a gong are not whole numbers.
    multiple: float
    loudness: float
    # The seconds in which it falls to about a third.
    decay: float
    # The slow beat, in Hz, of the two close tones it is made of.
    beat: float
    # The seconds in which it swells up after the stroke.
    swell: float = 0.0


class Sound(NamedTuple):
    base: float
    seconds: float
    # The softness of the stroke, in seconds.
    attack: float
    partials: list[Partial]
    fade_out: float = 0.6
    peak: float = 0.8


SOUNDS = {
    # A small singing bowl.
    "chime": Sound(330.0, 5.5, 0.012, [
        Partial(1.0, 1.0, 1.9, 0.7),
        Partial(2.76, 0.55, 1.2, 1.1),
        Partial(5.18, 0.22, 0.6, 1.7),
        Partial(8.16, 0.08, 0.25, 0.0),
    ]),
    # A large, deep singing bowl. The second partial is loud, as a phone hardly gives the first.
    "large_bowl": Sound(131.0, 8.0, 0.03, [
        Partial(1.0, 1.0, 3.6, 0.45),
        Partial(2.71, 0.75, 2.8, 0.8),
        Partial(5.05, 0.25, 1.4, 1.2),
        Partial(7.9, 0.07, 0.6, 1.6),
    ], fade_out=1.2),
    # A gong: many partials close to each other, the high ones swelling up after the stroke.
    "gong": Sound(98.0, 8.0, 0.008, [
        Partial(1.0, 0.8, 3.2, 0.5),
        Partial(1.52, 0.7, 2.8, 0.9),
        Partial(2.03, 0.8, 2.6, 1.3),
        Partial(2.68, 0.7, 2.3, 1.9, 0.08),
        Partial(3.41, 0.65, 2.0, 2.3, 0.15),
        Partial(4.27, 0.6, 1.8, 2.9, 0.22),
        Partial(5.36, 0.5, 1.5, 3.7, 0.3),
        Partial(6.61, 0.45, 1.3, 4.3, 0.36),
        Partial(8.23, 0.35, 1.1, 5.3, 0.4),
        Partial(10.4, 0.28, 0.9, 6.1, 0.42),
        Partial(13.1, 0.2, 0.7, 7.3, 0.42),
        Partial(16.7, 0.13, 0.55, 8.9, 0.4),
    ], fade_out=1.2),
    # A cast bell: hum, prime, minor third, fifth, octave and what is above them.
    "temple_bell": Sound(440.0, 6.5, 0.003, [
        Partial(0.5, 0.5, 3.2, 0.4),
        Partial(1.0, 0.7, 1.9, 0.6),
        Partial(1.2, 0.6, 1.6, 0.8),
        Partial(1.5, 0.3, 1.0, 0.0),
        Partial(2.0, 0.8, 1.3, 0.9),
        Partial(2.52, 0.25, 0.7, 0.0),
        Partial(3.01, 0.35, 0.6, 1.3),
        Partial(4.17, 0.25, 0.4, 0.0),
        Partial(5.43, 0.15, 0.25, 0.0),
    ], fade_out=1.0),
    # Tingsha: two small cymbals struck together, high, and beating quickly as the two are not quite alike.
    "tingsha": Sound(2093.0, 5.0, 0.002, [
        Partial(1.0, 1.0, 1.5, 5.5),
        Partial(1.52, 0.2, 0.7, 7.0),
        Partial(2.69, 0.4, 0.6, 9.0),
        Partial(4.13, 0.15, 0.2, 0.0),
    ], peak=0.6),
}


def loudness(sound, time):
    """The stroke at the start, and silence reached without a click at the end."""
    return min(1.0, time / sound.attack, (sound.seconds - time) / sound.fade_out)


def sample(sound, time):
    total = 0.0
    for multiple, level, decay, beat, swell in sound.partials:
        tone = 2 * math.pi * sound.base * multiple * time
        pair = 0.65 * math.sin(tone) + 0.35 * math.sin(tone + 2 * math.pi * beat * time)
        value = level * math.exp(-time / decay) * pair
        total += value * (1 - math.exp(-time / swell)) if swell else value
    return total * loudness(sound, time)


def write(name, sound):
    samples = [sample(sound, n / RATE) for n in range(int(RATE * sound.seconds))]
    scale = sound.peak * 32767 / max(abs(value) for value in samples)
    target = TARGET / f"{name}.wav"
    with wave.open(str(target), "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(RATE)
        file.writeframes(b"".join(struct.pack("<h", round(value * scale)) for value in samples))
    print(target)


def main():
    for name, sound in SOUNDS.items():
        write(name, sound)


if __name__ == "__main__":
    main()
