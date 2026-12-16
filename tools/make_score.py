#!/usr/bin/env python3
"""Synthesizes the ORIGINAL ~120 s 'Celestial Genesis' score (five movements matching the cinematic).
Pure numpy synthesis (detuned-saw string pads, brass-like motif, timpani, arpeggios) -> OGG Vorbis via ffmpeg.
Composed and generated for this mod; no samples or third-party recordings are used."""
import numpy as np, subprocess, os, wave
SR = 44100; DUR = 121.0; N = int(SR * DUR)
L = np.zeros(N); Rr = np.zeros(N)
rng = np.random.default_rng(2026)
def hz(n): return 440.0 * 2 ** ((n - 69) / 12)
def _unused_lowpass(x, a):
    y = np.empty_like(x); acc = 0.0
    # vectorised one-pole via lfilter-like cumulative approach (chunked loop for speed)
    out = np.zeros_like(x); s = 0.0
    for i in range(0, len(x), 4096):
        seg = x[i:i+4096]; o = np.empty_like(seg)
        for j, v in enumerate(seg):
            s += a * (v - s); o[j] = s
        out[i:i+4096] = o
    return out
def env(n, a, r, sustain=1.0):
    e = np.ones(n) * sustain; ai = min(n, int(a * SR)); ri = min(n, int(r * SR))
    if ai: e[:ai] = np.linspace(0, sustain, ai)
    if ri: e[-ri:] *= np.linspace(1, 0, ri)
    return e
def saw(f, n, det=0.0):
    t = np.arange(n) / SR; ph = (t * f * (1 + det)) % 1.0
    return 2 * ph - 1
def add(sig, start, pan=0.0, gain=1.0):
    i = int(start * SR); j = min(N, i + len(sig)); sig = sig[:j - i] * gain
    L[i:j] += sig * (1 - pan) * 0.5 ** 0.5 * 1.2; Rr[i:j] += sig * (1 + pan) * 0.5 ** 0.5 * 1.2
def pad(notes, start, dur, gain=0.12, bright=0.04):
    n = int(dur * SR); s = np.zeros(n)
    for k, note in enumerate(notes):
        f = hz(note)
        for d in (-0.004, 0.0, 0.005):
            s += saw(f, n, d)
    s = s / (3 * len(notes))
    t = np.arange(n) / SR
    s = s * (0.85 + 0.15 * np.sin(2 * np.pi * 0.2 * t))
    s = np.convolve(s, np.ones(int(SR * bright * 0.01) or 1) / max(1, int(SR * bright * 0.01)), mode='same')
    add(s * env(n, dur * 0.35, dur * 0.35), start, 0.0, gain)
def drone(note, start, dur, gain=0.18):
    n = int(dur * SR); t = np.arange(n) / SR; f = hz(note)
    s = np.sin(2*np.pi*f*t) + 0.5*np.sin(2*np.pi*2*f*t + 0.3) + 0.25*np.sin(2*np.pi*3.01*f*t)
    add(s * env(n, dur * 0.4, dur * 0.3) * gain, start)
def horn(note, start, dur, gain=0.16, pan=0.0):
    n = int(dur * SR); t = np.arange(n) / SR; f = hz(note)
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5 * t) * np.clip(t - 0.3, 0, 1)
    s = sum(np.sin(2 * np.pi * f * h * np.cumsum(vib) / SR) / h ** 1.2 for h in range(1, 7))
    add(s * env(n, 0.18, min(0.6, dur * 0.4)) * gain, start, pan)
def timp(start, note=38, gain=0.5):
    n = int(1.6 * SR); t = np.arange(n) / SR; f = hz(note)
    s = np.sin(2 * np.pi * f * t * (1 + 0.15 * np.exp(-t * 20))) * np.exp(-t * 3.5)
    s += rng.standard_normal(n) * np.exp(-t * 30) * 0.3
    add(s * gain, start)
def pluck(note, start, gain=0.10, pan=0.0):
    n = int(1.2 * SR); t = np.arange(n) / SR; f = hz(note)
    s = (np.sin(2*np.pi*f*t) + 0.4*np.sin(2*np.pi*2*f*t)) * np.exp(-t * 4)
    add(s * gain, start, pan)
def shimmer(start, dur, gain=0.03):
    n = int(dur * SR); t = np.arange(n) / SR
    s = sum(np.sin(2*np.pi*hz(n0)*t + i) for i, n0 in enumerate((86, 93, 98)))
    add(s * env(n, dur * 0.5, dur * 0.4) * (0.5 + 0.5*np.sin(2*np.pi*0.7*t)) * gain, start, 0.3)

D = 50  # D3
# I. The Cosmic Void (0-20)
drone(26, 0, 21, 0.22); drone(33, 4, 17, 0.12); shimmer(2, 18)
for i, (nt, st) in enumerate([(D, 11), (D + 7, 12.5), (D + 3, 14), (D + 2, 15.5), (D, 17)]):
    horn(nt - 12, st, 1.8, 0.13)
# II. Celestial Creation (20-45)
prog = [(D-12, [D, D+3, D+7]), (D-16, [D-2, D+2, D+5]), (D-9, [D+3, D+7, D+10]), (D-14, [D, D+5, D+9])]
for k in range(6):
    root, ch = prog[k % 4]
    pad(ch, 20 + k * 4.2, 5.0, 0.11 + k * 0.01); drone(root - 12, 20 + k * 4.2, 4.6, 0.12)
for b in np.arange(30, 45, 2.0): timp(b, 38, 0.35 + (b - 30) * 0.02)
for i, nt in enumerate([D, D+7, D+10, D+12, D+10, D+7, D+5, D+3]): horn(nt, 33 + i * 1.4, 1.5, 0.11, -0.2)
# III. The Living Planet (45-70)
prog2 = [(D-9, [D+3, D+7, D+12]), (D-14, [D+2, D+5, D+9]), (D-12, [D, D+3, D+7]), (D-16, [D-2, D+2, D+5])]
for k in range(6):
    root, ch = prog2[k % 4]
    pad(ch, 45 + k * 4.2, 5.0, 0.12); drone(root - 12, 45 + k * 4.2, 4.6, 0.10)
    for s in range(8): pluck(ch[s % 3] + 12 + (12 if s % 4 == 3 else 0), 45 + k * 4.2 + s * 0.5, 0.07, 0.4 * (-1) ** s)
shimmer(50, 18, 0.025)
# IV. The Age of Humanity (70-95)
for k in range(6):
    root, ch = prog[k % 4]
    pad(ch, 70 + k * 4.2, 5.0, 0.12); drone(root - 12, 70 + k * 4.2, 4.6, 0.12)
for b in np.arange(70, 95, 0.5): pluck((D - 12) if int(b * 2) % 2 == 0 else (D - 5), b, 0.09)
for b in np.arange(72, 95, 2.0): timp(b, 38, 0.4); timp(b + 1.0, 45, 0.22)
for i, nt in enumerate([D, D+7, D+3, D+2, D, D+7, D+10, D+12]): horn(nt, 78 + i * 1.6, 1.6, 0.13, 0.15)
# V. Earth 2026 (95-120): resolve to D major
for k, ch in enumerate([[D-2, D+2, D+5], [D, D+4, D+7], [D+2, D+5, D+9], [D, D+4, D+7, D+12]]):
    pad(ch, 95 + k * 4.5, 6.0 if k < 3 else 13.0, 0.13 + 0.02 * k)
drone(26, 95, 24, 0.2)
for i, nt in enumerate([D, D+7, D+4, D+2, D, D+12]): horn(nt, 100 + i * 1.6, 2.0 if i < 5 else 5.0, 0.15)
timp(108.5, 38, 0.6); timp(112.0, 38, 0.8); shimmer(104, 15, 0.035)

mix = np.stack([L, Rr], 1)
mix = np.tanh(mix / (np.abs(mix).max() * 0.85) * 1.2) * 0.92
fade = np.ones(N); fi = int(4 * SR); fade[-fi:] = np.linspace(1, 0, fi); mix *= fade[:, None]
pcm = (mix * 32767).astype(np.int16)
wav = '/tmp/celestial_genesis.wav'
with wave.open(wav, 'wb') as w:
    w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
out = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/zmf_omniverse/sounds/music')
os.makedirs(out, exist_ok=True)
subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4', os.path.join(out, 'celestial_genesis.ogg')], check=True)
print('score written', DUR, 's')
