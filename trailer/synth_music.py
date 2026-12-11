"""Synthesise the short's music bed: an original 140 BPM chiptune loop, 18 bars, A minor.

Everything is generated here from sine, square and noise, so there are no rights to clear.
Usage: python synth_music.py out.wav
"""

import sys
import wave

import numpy as np

SR = 44100
BPM = 140.0
BEAT = 60.0 / BPM
BAR = 4 * BEAT
BARS = 18
N = int(round(BARS * BAR * SR)) + SR  # one second of tail
rng = np.random.default_rng(7)
mix = np.zeros(N)


def add(sig, t0, gain=1.0):
    i = int(round(t0 * SR))
    j = min(N, i + len(sig))
    if i < N:
        mix[i:j] += gain * sig[: j - i]


def env(n, attack=0.002, decay=8.0):
    t = np.arange(n) / SR
    return np.minimum(1.0, t / attack) * np.exp(-decay * t)


def kick():
    n = int(0.28 * SR)
    t = np.arange(n) / SR
    f = 45 + 110 * np.exp(-30 * t)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-11 * t)


def snare():
    n = int(0.2 * SR)
    t = np.arange(n) / SR
    noise = rng.uniform(-1, 1, n)
    return (0.7 * noise + 0.4 * np.sin(2 * np.pi * 185 * t)) * np.exp(-22 * t)


def hat(decay=70.0):
    n = int(0.06 * SR)
    noise = np.diff(rng.uniform(-1, 1, n + 1))  # crude high-pass
    return noise * np.exp(-decay * np.arange(n) / SR)


def square(freq, dur, duty=0.5, decay=4.0):
    n = int(dur * SR)
    t = np.arange(n) / SR
    s = np.where((t * freq) % 1.0 < duty, 1.0, -1.0)
    k = 6  # short moving average takes the edge off the aliasing
    s = np.convolve(s, np.ones(k) / k, mode="same")
    return s * env(n, 0.003, decay)


def note(semitones_from_a2):
    return 110.0 * 2 ** (semitones_from_a2 / 12.0)


# Am  F  C  G, one chord per bar: (bass root, arp tones), semitones from A2
CHORDS = [(0, [12, 15, 19, 24]), (-4, [8, 12, 15, 20]), (3, [15, 19, 22, 27]), (-2, [10, 14, 17, 22])]
LEAD = [24, 27, 31, 27, 29, 27, 24, 22]  # eighth notes, repeated per bar over the peak

for bar in range(BARS):
    t0 = bar * BAR
    root, tones = CHORDS[bar % 4]
    intro, main, peak, outro = bar < 4, 4 <= bar < 12, 12 <= bar < 16, bar >= 16

    if outro:
        if bar == 16:  # final hit, then a held chord under the title
            add(kick(), t0, 1.0)
            add(rng.uniform(-1, 1, SR * 2) * np.exp(-3 * np.arange(SR * 2) / SR), t0, 0.25)
            for s in (0, 12, 15, 19):
                add(square(note(s), 2 * BAR, 0.5, 0.9), t0, 0.16)
        continue

    # bass: held in the intro, driving eighths after the drop
    if intro:
        add(square(note(root - 12), BAR, 0.5, 0.8), t0, 0.30)
    else:
        for e in range(8):
            add(square(note(root - 12), BEAT / 2 * 0.9, 0.5, 9.0), t0 + e * BEAT / 2, 0.42)

    # arpeggio in sixteenths
    for s in range(16):
        tone = tones[s % 4] + (12 if (s // 4) % 2 and not intro else 0)
        add(square(note(tone), BEAT / 4, 0.25, 14.0), t0 + s * BEAT / 4, 0.10 if intro else 0.17)

    if intro:
        if bar >= 2:  # a soft pulse so the beat is already there before the drop
            for b in range(4):
                add(kick(), t0 + b * BEAT, 0.35)
        if bar == 3:  # noise riser into the drop
            n = int(BAR * SR)
            add(np.diff(rng.uniform(-1, 1, n + 1)) * np.linspace(0, 1, n) ** 2, t0, 0.30)
        continue

    for b in range(4):
        add(kick(), t0 + b * BEAT, 0.95)
        if b in (1, 3):
            add(snare(), t0 + b * BEAT, 0.55)
    for h in range(16 if peak else 8):
        step = BEAT / 4 if peak else BEAT / 2
        add(hat(), t0 + h * step, 0.22 if h % 2 == 0 else 0.13)
    if peak:
        for e in range(8):
            add(square(note(LEAD[e] + (CHORDS[bar % 4][0] if e == 0 else 0) * 0), BEAT / 2 * 0.95, 0.5, 5.0),
                t0 + e * BEAT / 2, 0.20)

mix = np.tanh(1.4 * mix)
mix *= 0.89 / np.max(np.abs(mix))
fade = int(0.8 * SR)
mix[-fade:] *= np.linspace(1, 0, fade)

with wave.open(sys.argv[1], "wb") as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes((mix * 32767).astype("<i2").tobytes())
print(f"wrote {sys.argv[1]}: {len(mix) / SR:.2f}s at {BPM:.0f} BPM")
