"""Синтезирует звуки клинков (моно OGG, чтобы работала позиционность) и sounds.json."""
import json, os
import numpy as np
import soundfile as sf

SR = 44100
ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "bladecraft")

def t_(sec): return np.arange(int(sec * SR)) / SR
def bandpass(x, freq, q):
    low = band = 0.0; out = np.empty_like(x)
    f = 2 * np.sin(np.pi * np.minimum(freq, 7000) / SR)
    for i in range(len(x)):
        low += f[i] * band; high = x[i] - low - band / q; band += f[i] * high; out[i] = band
    return out
def whoosh(rng, dur, lo, hi, peak=0.45, q=2.0):
    t = t_(dur); p = t / dur
    bell = np.exp(-((p - peak) / 0.2) ** 2)
    env = bell * np.minimum(1, p * 20) * np.minimum(1, (1 - p) * 8)
    x = bandpass(rng.standard_normal(len(t)), lo + (hi - lo) * bell, q) * env
    return x / np.abs(x).max()
def ring(rng, dur, base, decay):
    t = t_(dur); out = np.zeros(len(t))
    for ratio, amp in ((1, 1), (1.51, .7), (2.32, .5), (3.07, .35), (4.21, .2)):
        f = base * ratio * rng.uniform(.99, 1.01)
        out += amp * np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * np.exp(-t * decay * ratio ** .5)
    out *= np.minimum(1, t * 800) * np.minimum(1, (dur - t) * 40)
    return out / np.abs(out).max()
def thud(rng, dur, freq):
    t = t_(dur)
    body = np.sin(2 * np.pi * (freq * t - freq * .8 * t * t)) * np.exp(-t * 22)
    crunch = bandpass(rng.standard_normal(len(t)), np.full(len(t), 1800.0), 1.0) * np.exp(-t * 45)
    x = body + crunch / np.abs(crunch).max() * .7
    return x * np.minimum(1, t * 1000) * np.minimum(1, (dur - t) * 40)
def mix(*parts):
    """parts: (сигнал, громкость, задержка в секундах)"""
    n = max(int(d * SR) + len(s) for s, _, d in parts); out = np.zeros(n)
    for s, g, d in parts:
        i = int(d * SR); out[i:i + len(s)] += s * g
    return out / np.abs(out).max() * .85

def build(style, kind, rng):
    k = rng.uniform(.93, 1.07)
    if style == "katana":     # звонкий свист и тонкий «шинг»
        if kind == "swing": return mix((whoosh(rng, .24, 900*k, 4200*k), 1, 0), (ring(rng, .3, 2600*k, 14), .18, .08))
        if kind == "heavy": return mix((whoosh(rng, .5, 500*k, 4800*k, .5), 1, 0), (ring(rng, .8, 1900*k, 5), .35, .18))
        if kind == "hit": return mix((thud(rng, .22, 190*k), .8, 0), (ring(rng, .35, 2300*k, 13), .5, 0))
        return mix((thud(rng, .4, 120*k), 1, 0), (ring(rng, .9, 1650*k, 5), .6, 0), (whoosh(rng, .2, 1500, 5000), .4, 0))
    if style == "longsword":  # низкий тяжёлый гул и лязг
        if kind == "swing": return mix((whoosh(rng, .38, 200*k, 1500*k, .5, 1.6), 1, 0))
        if kind == "heavy": return mix((whoosh(rng, .7, 120*k, 1700*k, .55, 1.8), 1, 0), (ring(rng, .7, 520*k, 6), .15, .32))
        if kind == "hit": return mix((thud(rng, .3, 130*k), 1, 0), (ring(rng, .5, 780*k, 9), .45, 0))
        return mix((thud(rng, .55, 80*k), 1, 0), (ring(rng, 1.1, 430*k, 3.5), .7, 0), (thud(rng, .3, 55), .7, .06))
    if style == "curved_blade":  # звонкая, быстрая дуга с металлической кромкой
        if kind == "swing": return mix((whoosh(rng, .22, 700*k, 3900*k, .46, 2.2), 1, 0), (ring(rng, .28, 1750*k, 15), .16, .04))
        if kind == "heavy": return mix((whoosh(rng, .42, 380*k, 4300*k, .52, 2.1), 1, 0), (ring(rng, .62, 1250*k, 6), .28, .12))
        if kind == "hit": return mix((thud(rng, .20, 180*k), .85, 0), (ring(rng, .34, 1900*k, 14), .48, 0))
        return mix((thud(rng, .38, 105*k), 1, 0), (ring(rng, .78, 1180*k, 5), .58, 0), (whoosh(rng, .18, 1100, 4400), .32, 0))
    # рапира: короткий хлёсткий свист и лёгкий звон
    if kind == "swing": return mix((whoosh(rng, .15, 1800*k, 6000*k, .4, 3), 1, 0))
    if kind == "heavy": return mix((whoosh(rng, .32, 900*k, 6500*k, .6, 3), 1, 0), (ring(rng, .45, 3300*k, 9), .25, .15))
    if kind == "hit": return mix((thud(rng, .14, 260*k), .7, 0), (ring(rng, .25, 3500*k, 18), .4, 0))
    return mix((thud(rng, .3, 170*k), .9, 0), (ring(rng, .6, 2900*k, 7), .6, 0))

if __name__ == "__main__":
    os.makedirs(os.path.join(ROOT, "sounds"), exist_ok=True)
    rng = np.random.default_rng(7); events = {}; demo = []
    for style in ("katana", "longsword", "rapier", "curved_blade"):
        for kind in ("swing", "heavy", "hit", "heavy_hit"):
            names = []
            for v in range(3):
                name = f"{style}_{kind}_{v}"; data = build(style, kind, rng)
                sf.write(os.path.join(ROOT, "sounds", name + ".ogg"), data, SR, format="OGG", subtype="VORBIS")
                names.append("bladecraft:" + name)
                if v == 0: demo += [data, np.zeros(SR // 2)]
            events[f"{style}_{kind}"] = {"subtitle": "subtitles.bladecraft." + ("hit" if "hit" in kind else "swing"), "sounds": names}
        demo.append(np.zeros(SR))
    with open(os.path.join(ROOT, "sounds.json"), "w") as f: json.dump(events, f, indent=1)
    os.makedirs("concept", exist_ok=True)
    sf.write("concept/sounds_demo.wav", np.concatenate(demo), SR, subtype="PCM_16")
