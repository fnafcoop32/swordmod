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
    if style == "shortsword":  # средний, плотный свист и глухой «чок»
        if kind == "swing": return mix((whoosh(rng, .2, 500*k, 3000*k), 1, 0), (ring(rng, .25, 1500*k, 14), .12, .07))
        if kind == "heavy": return mix((whoosh(rng, .42, 300*k, 3600*k, .5), 1, 0), (ring(rng, .6, 1100*k, 6), .25, .16))
        if kind == "hit": return mix((thud(rng, .22, 160*k), .9, 0), (ring(rng, .35, 1400*k, 12), .4, 0))
        return mix((thud(rng, .45, 100*k), 1, 0), (ring(rng, .8, 950*k, 5), .5, 0), (whoosh(rng, .2, 900, 3500), .3, 0))
    if style == "twinblades":  # частый двойной звон
        if kind == "swing": return mix((whoosh(rng, .13, 2200*k, 6500*k, .4, 2.5), 1, 0), (ring(rng, .2, 3800*k, 20), .15, .05))
        if kind == "heavy": return mix((whoosh(rng, .5, 1200*k, 6500*k, .5, 2.5), 1, 0), (whoosh(rng, .4, 1500*k, 6000*k, .6, 2.5), .7, .1), (ring(rng, .5, 3000*k, 8), .25, .2))
        if kind == "hit": return mix((thud(rng, .12, 300*k), .6, 0), (ring(rng, .22, 3900*k, 22), .45, 0), (ring(rng, .2, 4700*k, 25), .25, .04))
        return mix((thud(rng, .3, 200*k), .9, 0), (ring(rng, .5, 3100*k, 9), .55, 0), (ring(rng, .4, 4200*k, 12), .35, .05))
    if style in ("longsword", "zangetsu"):  # низкий тяжёлый гул и лязг
        if kind == "swing": return mix((whoosh(rng, .38, 200*k, 1500*k, .5, 1.6), 1, 0))
        if kind == "heavy": return mix((whoosh(rng, .7, 120*k, 1700*k, .55, 1.8), 1, 0), (ring(rng, .7, 520*k, 6), .15, .32))
        if kind == "hit": return mix((thud(rng, .3, 130*k), 1, 0), (ring(rng, .5, 780*k, 9), .45, 0))
        return mix((thud(rng, .55, 80*k), 1, 0), (ring(rng, 1.1, 430*k, 3.5), .7, 0), (thud(rng, .3, 55), .7, .06))
    # рапира: короткий хлёсткий свист и лёгкий звон
    if kind == "swing": return mix((whoosh(rng, .15, 1800*k, 6000*k, .4, 3), 1, 0))
    if kind == "heavy": return mix((whoosh(rng, .32, 900*k, 6500*k, .6, 3), 1, 0), (ring(rng, .45, 3300*k, 9), .25, .15))
    if kind == "hit": return mix((thud(rng, .14, 260*k), .7, 0), (ring(rng, .25, 3500*k, 18), .4, 0))
    return mix((thud(rng, .3, 170*k), .9, 0), (ring(rng, .6, 2900*k, 7), .6, 0))

def extra(name, rng):
    k = rng.uniform(.95, 1.05)
    if name == "parry":  return mix((thud(rng, .12, 400), .5, 0), (ring(rng, .7, 1750*k, 9), 1, 0), (ring(rng, .5, 2900*k, 14), .6, 0), (whoosh(rng, .1, 3000, 7000), .5, 0))
    if name == "dodge":  return mix((whoosh(rng, .3, 250*k, 1400*k, .35, 1.3), 1, 0), (whoosh(rng, .22, 800, 2400, .4, 1.5), .35, .03))
    if name == "dash_strike": return mix((whoosh(rng, .28, 700*k, 6200*k, .43, 2.8), 1, 0),
        (whoosh(rng, .19, 1800*k, 6800*k, .55, 3.2), .55, .045),
        (ring(rng, .22, 2450*k, 18), .22, .09))
    if name == "ground_slam": return mix((thud(rng, .65, 72*k), 1, 0),
        (thud(rng, .3, 115*k), .68, .035),
        (whoosh(rng, .48, 90*k, 1250*k, .5, 1.4), .75, .02),
        (ring(rng, .75, 390*k, 4.5), .45, .08))
    if name == "draw_katana":     return mix((whoosh(rng, .38, 1800, 7000, .75, 3), 1, 0), (ring(rng, .8, 2700*k, 4.5), .45, .12))
    if name == "sheathe_katana":  return mix((whoosh(rng, .3, 6500, 1800, .3, 3), .8, 0), (ring(rng, .2, 1900*k, 25), .5, .3), (thud(rng, .08, 500), .6, .31))
    if name in ("draw_longsword", "draw_zangetsu"):  return mix((whoosh(rng, .5, 700, 2600, .7, 2), 1, 0), (ring(rng, .9, 640*k, 4), .4, .3))
    if name in ("sheathe_longsword", "sheathe_zangetsu"): return mix((whoosh(rng, .4, 2400, 700, .3, 2), .9, 0), (thud(rng, .18, 150), .7, .38), (ring(rng, .3, 800*k, 14), .3, .38))

if __name__ == "__main__":
    os.makedirs(os.path.join(ROOT, "sounds"), exist_ok=True)
    rng = np.random.default_rng(7); events = {}; demo = []
    for style in ("katana", "shortsword", "longsword", "zangetsu", "rapier", "twinblades"):
        for kind in ("swing", "heavy", "hit", "heavy_hit"):
            names = []
            for v in range(3):
                name = f"{style}_{kind}_{v}"; data = build(style, kind, rng)
                sf.write(os.path.join(ROOT, "sounds", name + ".ogg"), data, SR, format="OGG", subtype="VORBIS")
                names.append("bladecraft:" + name)
                if v == 0: demo += [data, np.zeros(SR // 2)]
            events[f"{style}_{kind}"] = {"subtitle": "subtitles.bladecraft." + ("hit" if "hit" in kind else "swing"), "sounds": names}
        demo.append(np.zeros(SR))
    for name in ("parry", "dodge", "dash_strike", "ground_slam", "draw_katana", "sheathe_katana", "draw_longsword", "sheathe_longsword", "draw_zangetsu", "sheathe_zangetsu"):
        names = []
        for v in range(1 if name.startswith(("draw", "sheathe")) else 3):
            data = extra(name, rng); fn = f"{name}_{v}"
            sf.write(os.path.join(ROOT, "sounds", fn + ".ogg"), data, SR, format="OGG", subtype="VORBIS"); names.append("bladecraft:" + fn)
            if v == 0: demo += [data, np.zeros(SR // 2)]
        sub = "parry" if name == "parry" else "dodge" if name == "dodge" else name.split("_")[0]
        events[name] = {"subtitle": "subtitles.bladecraft." + sub, "sounds": names}
    with open(os.path.join(ROOT, "sounds.json"), "w") as f: json.dump(events, f, indent=1)
    os.makedirs("concept", exist_ok=True)
    sf.write("concept/sounds_demo.wav", np.concatenate(demo), SR, subtype="PCM_16")
