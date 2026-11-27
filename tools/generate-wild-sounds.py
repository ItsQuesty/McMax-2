"""Synthesize clean, natural, mono 44.1 kHz OGG Vorbis audio assets for McMax 2 wildlife,
abyssal bosses, hydrothermal vents, and weather, plus generate assets/mcmax2/sounds.json."""
from pathlib import Path
import json
import numpy as np
from scipy.signal import butter, filtfilt, lfilter
import soundfile as sf

ROOT = Path(__file__).resolve().parents[1]
SOUNDS_DIR = ROOT / "src/main/resources/assets/mcmax2/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/mcmax2/sounds.json"
SR = 44100


def bandpass(x, lo, hi, order=3):
    nyq = SR * 0.5
    b, a = butter(order, [max(0.0005, lo / nyq), min(0.99, hi / nyq)], btype="band")
    return filtfilt(b, a, x)


def lowpass(x, cutoff, order=3):
    b, a = butter(order, min(0.99, cutoff / (SR * 0.5)), btype="low")
    return filtfilt(b, a, x)


def highpass(x, cutoff, order=3):
    b, a = butter(order, max(0.0005, cutoff / (SR * 0.5)), btype="high")
    return filtfilt(b, a, x)


def fade(x, fade_in=0.025, fade_out=0.06):
    n = len(x)
    out = x.copy()
    fi = min(n // 2, int(SR * fade_in))
    fo = min(n // 2, int(SR * fade_out))
    if fi > 1:
        out[:fi] *= np.linspace(0.0, 1.0, fi) ** 1.5
    if fo > 1:
        out[-fo:] *= np.linspace(1.0, 0.0, fo) ** 1.5
    return out


def normalize(x, peak=0.72):
    m = np.max(np.abs(x)) + 1e-9
    return np.clip((x / m) * peak, -0.95, 0.95).astype(np.float32)


def add_reverb(x, delays_ms=(38, 79, 134, 211), decays=(0.24, 0.16, 0.10, 0.06)):
    pad = int(SR * (max(delays_ms) / 1000.0 + 0.15))
    y = np.pad(x, (0, pad))
    for d_ms, dec in zip(delays_ms, decays):
        d = int(SR * d_ms / 1000.0)
        y[d:d + len(x)] += x * dec
    return lowpass(y, 7500)


def pink_noise(n, rng):
    white = rng.standard_normal(n)
    b = [0.049922035, -0.095993537, 0.050612699, -0.004408786]
    a = [1.0, -2.494956002, 2.017265875, -0.522189400]
    return lfilter(b, a, white)


def harmonic_tone(freq_curve, harmonics, rng, breath=0.06):
    phase = 2.0 * np.pi * np.cumsum(freq_curve) / SR
    sig = np.zeros_like(phase)
    for mult, amp in harmonics:
        sig += amp * np.sin(mult * phase)
    if breath > 0:
        sig += breath * bandpass(rng.standard_normal(len(freq_curve)), 400, 3200)
    return sig


def save_ogg(rel_path, samples, peak=0.68):
    path = SOUNDS_DIR / f"{rel_path}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    y = normalize(fade(samples), peak=peak)
    sf.write(str(path), y, SR, format="OGG", subtype="VORBIS")


# ------------------------------------------------------------------
# NATURAL WILDLIFE, BOSS & ENVIRONMENT SYNTHESIS
# ------------------------------------------------------------------
def make_wolf_howl(variant=0):
    rng = np.random.default_rng(100 + variant)
    dur = 2.15 + variant * 0.25
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    base = 310.0 + variant * 35.0
    # Classic wolf howl: rise -> sustained vibrato peak -> mournful fall
    f = np.interp(t, [0.0, 0.35, 1.35, dur], [base * 0.68, base * 1.28, base * 1.18, base * 0.78])
    f += 6.5 * np.sin(2 * np.pi * 5.2 * t) * np.clip((t - 0.3) * 2.0, 0, 1)
    env = np.sin(np.pi * np.clip(t / dur, 0, 1)) ** 0.7
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.38), (3, 0.14), (4, 0.05)], rng, breath=0.05) * env
    return add_reverb(bandpass(raw, 180, 2600), delays_ms=(65, 140, 230), decays=(0.28, 0.18, 0.10))


def make_elk_bugle(variant=0):
    rng = np.random.default_rng(110 + variant)
    dur = 1.15 + variant * 0.2
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Warm deer/elk resonant low call with brief nasal sweep (gentle, never screaming!)
    f = np.interp(t, [0.0, 0.25, 0.72, dur], [185, 360 + variant * 40, 310, 165])
    env = np.sin(np.pi * (t / dur)) ** 0.85
    raw = harmonic_tone(f, [(1, 0.9), (2, 0.55), (3, 0.28), (4, 0.12)], rng, breath=0.08) * env
    return add_reverb(bandpass(raw, 140, 2200))


def make_duck_quack(variant=0):
    rng = np.random.default_rng(120 + variant)
    dur = 0.78
    out = np.zeros(int(SR * dur))
    bursts = [(0.04, 0.19, 340 + variant * 25), (0.31, 0.21, 315 + variant * 20)]
    for start, blen, f0 in bursts:
        i0 = int(start * SR)
        n = int(blen * SR)
        t = np.linspace(0, blen, n, endpoint=False)
        f = f0 * (1.08 - 0.32 * (t / blen))
        env = np.sin(np.pi * (t / blen)) ** 0.65
        q = harmonic_tone(f, [(1, 0.6), (2, 0.9), (3, 0.85), (4, 0.55), (5, 0.35), (6, 0.18)], rng, breath=0.06)
        q = bandpass(q, 520, 2600) * env
        out[i0:i0 + n] += q
    return out


def make_owl_hoot(variant=0):
    rng = np.random.default_rng(130 + variant)
    dur = 1.45
    out = np.zeros(int(SR * dur))
    f_base = 355.0 - variant * 22.0
    # Great Horned Owl: soft hollow "hoo ... hoo-hoo"
    notes = [(0.05, 0.24, f_base), (0.48, 0.18, f_base * 1.03), (0.76, 0.42, f_base * 0.95)]
    for start, nlen, freq in notes:
        i0 = int(start * SR)
        n = int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        fc = freq * (1.0 - 0.045 * (t / nlen))
        env = np.sin(np.pi * (t / nlen)) ** 0.9
        h = harmonic_tone(fc, [(1, 1.0), (2, 0.12)], rng, breath=0.04) * env
        out[i0:i0 + n] += lowpass(h, 950)
    return add_reverb(out, delays_ms=(75, 160), decays=(0.25, 0.12))


def make_eagle_cry(variant=0):
    rng = np.random.default_rng(140 + variant)
    dur = 1.05
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # High alpine raptor descending whistle-cry
    f = np.interp(t, [0.0, 0.14, 0.68, dur], [2450 + variant * 180, 2720 + variant * 150, 1750, 1280])
    f += 42.0 * np.sin(2 * np.pi * 24.0 * t)
    env = (1.0 - np.exp(-t * 28.0)) * np.exp(-np.maximum(0, t - 0.25) * 2.8)
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.35), (3, 0.12)], rng, breath=0.07) * env
    return add_reverb(bandpass(raw, 900, 6200))


def make_seagull_call(variant=0):
    rng = np.random.default_rng(150 + variant)
    dur = 0.95
    out = np.zeros(int(SR * dur))
    notes = [(0.04, 0.26, 1550 + variant * 120), (0.40, 0.32, 1320 + variant * 90)]
    for start, nlen, f0 in notes:
        i0 = int(start * SR)
        n = int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        f = f0 * (1.0 + 0.14 * np.sin(np.pi * t / nlen) - 0.28 * (t / nlen))
        env = np.sin(np.pi * (t / nlen)) ** 0.7
        s = harmonic_tone(f, [(1, 0.9), (2, 0.55), (3, 0.22)], rng, breath=0.06) * env
        out[i0:i0 + n] += bandpass(s, 750, 4800)
    return add_reverb(out)


def make_ptarmigan_cluck(variant=0):
    rng = np.random.default_rng(160 + variant)
    dur = 0.62
    out = np.zeros(int(SR * dur))
    for k in range(3):
        start = 0.04 + k * 0.17
        nlen = 0.11
        i0, n = int(start * SR), int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        f = (460 + variant * 40 - k * 35) * (1.0 + 0.18 * np.sin(2 * np.pi * 16 * t))
        env = np.sin(np.pi * (t / nlen)) ** 0.75
        out[i0:i0 + n] += bandpass(harmonic_tone(f, [(1, 1.0), (2, 0.45)], rng, breath=0.05), 320, 2200) * env
    return out


def make_bigcat_growl(variant=0):
    rng = np.random.default_rng(170 + variant)
    dur = 0.95 + variant * 0.15
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f = np.interp(t, [0.0, 0.3, dur], [98 - variant * 12, 82 - variant * 8, 62])
    gravel = 0.55 + 0.45 * np.sin(2 * np.pi * (28 + variant * 4) * t)
    env = np.sin(np.pi * (t / dur)) ** 0.7
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.65), (3, 0.42), (4, 0.25)], rng, breath=0.22) * gravel * env
    return lowpass(raw, 1200)


def make_bear_roar(variant=0):
    rng = np.random.default_rng(180 + variant)
    dur = 1.25
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f = np.interp(t, [0.0, 0.22, 0.75, dur], [115, 148 - variant * 14, 102, 72])
    rough = 0.6 + 0.4 * np.sin(2 * np.pi * 23.0 * t)
    env = (1.0 - np.exp(-t * 16.0)) * np.exp(-np.maximum(0, t - 0.35) * 2.2)
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.75), (3, 0.5), (4, 0.32), (5, 0.18)], rng, breath=0.28) * rough * env
    return add_reverb(bandpass(raw, 65, 1450))


def make_croc_bellow(variant=0):
    rng = np.random.default_rng(190 + variant)
    dur = 1.35
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f = np.interp(t, [0.0, 0.4, dur], [62 - variant * 6, 54, 44])
    pulse = 0.65 + 0.35 * np.sin(2 * np.pi * 14.0 * t)
    env = np.sin(np.pi * (t / dur)) ** 0.75
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.7), (3, 0.35)], rng, breath=0.14) * pulse * env
    return lowpass(raw, 480)


def make_rattlesnake_rattle(variant=0):
    rng = np.random.default_rng(200 + variant)
    dur = 0.72
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    # Rapid dry click train (~48 Hz rattle beads) through crisp high-bandpass resonance
    rate = 46.0 + variant * 6.0
    clicks = np.maximum(0.0, np.sin(2 * np.pi * rate * t)) ** 6
    noise = rng.standard_normal(n) * clicks
    rattle = bandpass(noise, 2600, 8200, order=4)
    env = np.sin(np.pi * (t / dur)) ** 0.45
    return rattle * env


def make_beaver_slap():
    rng = np.random.default_rng(210)
    dur = 0.72
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    # Sharp flat-tail impact pop + water splash spray
    thump = np.sin(2 * np.pi * (140 * np.exp(-t * 18) + 48) * t) * np.exp(-t * 16.0)
    splash = bandpass(rng.standard_normal(n), 450, 4800) * np.exp(-np.maximum(0, t - 0.03) * 5.2) * (t >= 0.02)
    return thump * 0.95 + splash * 0.75


def make_otter_chirp(variant=0):
    rng = np.random.default_rng(220 + variant)
    dur = 0.45
    out = np.zeros(int(SR * dur))
    for k, (st, f0) in enumerate([(0.03, 1450 + variant * 140), (0.21, 1680 + variant * 120)]):
        nlen = 0.11
        i0, n = int(st * SR), int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        f = f0 * (1.0 + 0.25 * np.sin(np.pi * t / nlen))
        env = np.sin(np.pi * (t / nlen)) ** 0.8
        out[i0:i0 + n] += bandpass(harmonic_tone(f, [(1, 1.0), (2, 0.25)], rng, breath=0.02), 800, 4200) * env
    return out


def make_seal_bark(variant=0):
    rng = np.random.default_rng(230 + variant)
    dur = 0.75
    out = np.zeros(int(SR * dur))
    for st, f0 in [(0.05, 290 + variant * 30), (0.36, 265 + variant * 25)]:
        nlen = 0.20
        i0, n = int(st * SR), int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        f = f0 * (1.18 - 0.35 * (t / nlen))
        env = np.sin(np.pi * (t / nlen)) ** 0.65
        b = harmonic_tone(f, [(1, 0.9), (2, 0.75), (3, 0.45), (4, 0.2)], rng, breath=0.12) * env
        out[i0:i0 + n] += bandpass(b, 180, 1800)
    return out


def make_boar_grunt(variant=0):
    rng = np.random.default_rng(240 + variant)
    dur = 0.52
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f = (118 - variant * 14) * (1.0 + 0.15 * np.sin(np.pi * t / dur))
    flutter = 0.6 + 0.4 * np.sin(2 * np.pi * 30.0 * t)
    env = np.sin(np.pi * (t / dur)) ** 0.8
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.65), (3, 0.38)], rng, breath=0.16) * flutter * env
    return bandpass(raw, 80, 1100)


def make_leviathan_roar(variant=0):
    rng = np.random.default_rng(250 + variant)
    dur = 2.4
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Colossal sub-aquatic whale-dragon resonant horn
    f = np.interp(t, [0.0, 0.45, 1.5, dur], [88 - variant * 10, 118 - variant * 12, 74, 48])
    f += 3.5 * np.sin(2 * np.pi * 3.8 * t)
    env = np.sin(np.pi * (t / dur)) ** 0.65
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.65), (3, 0.35), (4, 0.18), (0.5, 0.55)], rng, breath=0.18) * env
    return add_reverb(lowpass(raw, 820), delays_ms=(95, 190, 310), decays=(0.35, 0.24, 0.15))


def make_leviathan_shockwave():
    rng = np.random.default_rng(260)
    dur = 1.45
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    sweep = np.sin(2 * np.pi * (160 * np.exp(-t * 4.5) + 34) * t) * np.exp(-t * 2.2)
    rush = lowpass(pink_noise(n, rng), 650) * np.exp(-t * 2.6)
    return add_reverb(sweep * 0.95 + rush * 0.55)


def make_kraken_call(variant=0):
    rng = np.random.default_rng(270 + variant)
    dur = 1.9
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f = np.interp(t, [0.0, 0.5, 1.2, dur], [76 + variant * 12, 108, 66, 46])
    wobble = 0.65 + 0.35 * np.sin(2 * np.pi * 6.5 * t)
    env = np.sin(np.pi * (t / dur)) ** 0.7
    raw = harmonic_tone(f, [(1, 1.0), (1.5, 0.45), (2, 0.42), (3, 0.2)], rng, breath=0.16) * wobble * env
    return add_reverb(lowpass(raw, 720), delays_ms=(85, 175, 290), decays=(0.34, 0.22, 0.14))


def make_kraken_maelstrom():
    rng = np.random.default_rng(280)
    dur = 2.0
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    swirl = 0.55 + 0.45 * np.sin(2 * np.pi * 2.2 * t)
    water = bandpass(pink_noise(n, rng), 110, 950) * swirl
    sub = np.sin(2 * np.pi * (55 + 14 * np.sin(2 * np.pi * 1.1 * t)) * t) * 0.35
    env = np.sin(np.pi * (t / dur)) ** 0.6
    return (water + sub) * env


def make_angler_snap():
    rng = np.random.default_rng(290)
    dur = 0.38
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    snap = bandpass(rng.standard_normal(n), 600, 3800) * np.exp(-t * 24.0)
    jaw = np.sin(2 * np.pi * (240 * np.exp(-t * 22) + 70) * t) * np.exp(-t * 18.0)
    return snap * 0.85 + jaw * 0.8


def make_jellyfish_pulse():
    rng = np.random.default_rng(300)
    dur = 0.85
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f = 620.0 + 90.0 * np.sin(np.pi * t / dur)
    env = np.sin(np.pi * (t / dur)) ** 1.1
    chime = harmonic_tone(f, [(1, 0.9), (2, 0.32), (3.02, 0.12)], rng, breath=0.01) * env
    return add_reverb(lowpass(chime, 2600), delays_ms=(60, 130), decays=(0.25, 0.12))


def make_hydrothermal_rumble():
    rng = np.random.default_rng(310)
    dur = 1.6
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    rumble = lowpass(pink_noise(n, rng), 260) * 0.8
    # Soft muffled underwater bubbles
    bubbles = np.zeros(n)
    for _ in range(9):
        st = rng.uniform(0.1, dur - 0.2)
        blen = 0.08
        i0, bn = int(st * SR), int(blen * SR)
        bt = np.linspace(0, blen, bn, endpoint=False)
        bf = rng.uniform(190, 340) * (1.0 + 1.1 * (bt / blen))
        bubbles[i0:i0 + bn] += np.sin(2 * np.pi * np.cumsum(bf) / SR) * np.sin(np.pi * bt / blen) * 0.25
    env = np.sin(np.pi * (t / dur)) ** 0.7
    return (rumble + bubbles) * env


def make_wind_gust(variant=0):
    rng = np.random.default_rng(320 + variant)
    dur = 3.2
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    # Soft, airy natural wind gust (NOT rain!)
    base = bandpass(pink_noise(n, rng), 140 + variant * 30, 620 + variant * 90, order=3)
    whistle = bandpass(pink_noise(n, rng), 420, 920, order=4) * 0.22
    env = np.sin(np.pi * (t / dur)) ** 1.3
    return (base + whistle) * env


def make_hail_patter():
    rng = np.random.default_rng(330)
    dur = 1.1
    n = int(SR * dur)
    out = np.zeros(n)
    for _ in range(16):
        i0 = int(rng.uniform(0.03, dur - 0.08) * SR)
        plen = int(0.035 * SR)
        pt = np.linspace(0, 0.035, plen, endpoint=False)
        tap = (np.sin(2 * np.pi * rng.uniform(1400, 2600) * pt) * 0.4 + rng.standard_normal(plen) * 0.6) * np.exp(-pt * 95.0)
        out[i0:i0 + plen] += bandpass(tap, 900, 6500) * rng.uniform(0.3, 0.9)
    return out


def make_tornado_roar(variant=0):
    """Deep freight-train sub-bass vortex roar + swirling turbulent air rush + debris crackle."""
    rng = np.random.default_rng(410 + variant)
    dur = 4.5
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    # Deep freight-train low-frequency vortex rumble (36..115 Hz) with swirling amplitude modulation
    swirl = 0.68 + 0.32 * np.sin(2 * np.pi * (0.48 + variant * 0.09) * t + variant)
    sub_noise = lowpass(pink_noise(n, rng), 115) * (1.2 + 0.35 * np.sin(2 * np.pi * 0.22 * t))
    sub_tone = (np.sin(2 * np.pi * (46 + variant * 4) * t + 1.5 * np.sin(2 * np.pi * 0.35 * t)) * 0.28
                + np.sin(2 * np.pi * (71 + variant * 5) * t) * 0.16)
    mid_vortex = bandpass(pink_noise(n, rng), 140, 680) * swirl * 0.95
    high_rush = bandpass(rng.standard_normal(n), 750, 2800) * (0.35 + 0.25 * np.sin(2 * np.pi * 0.72 * t)) * 0.26
    raw = sub_noise * 1.45 + sub_tone + mid_vortex + high_rush
    return fade(raw, fade_in=0.25, fade_out=0.35)


def make_hurricane_gale(variant=0):
    """Relentless surging eyewall wind howl + heavy sheets of wind-driven rain."""
    rng = np.random.default_rng(420 + variant)
    dur = 4.8
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    gust = 0.55 + 0.45 * np.sin(2 * np.pi * (0.28 + variant * 0.06) * t + 0.6) ** 2
    low_surf = lowpass(pink_noise(n, rng), 180) * (0.85 + 0.35 * gust)
    howl_f = 240 + 135 * gust + 45 * np.sin(2 * np.pi * 0.65 * t)
    howl = bandpass(pink_noise(n, rng), 210, 620) * gust * 1.05
    whistle = harmonic_tone(howl_f, [(1, 0.22), (1.5, 0.08)], rng, breath=0.08) * (gust ** 1.6)
    rain_wall = bandpass(rng.standard_normal(n), 900, 5200) * (0.32 + 0.22 * gust)
    raw = low_surf * 1.1 + howl + whistle * 0.55 + rain_wall * 0.42
    return fade(raw, fade_in=0.28, fade_out=0.38)


def make_thunder_crack(variant=0):
    """Sharp overhead lightning whip-crack followed by massive rolling low-frequency thunder decay."""
    rng = np.random.default_rng(430 + variant)
    dur = 4.2 + variant * 0.4
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    # Initial sharp plasma crack (0..0.18s)
    crack_env = np.exp(-t * 28.0) * (t < 0.25)
    crack = bandpass(rng.standard_normal(n), 600, 6200) * crack_env * 1.8
    # Main booming shockwave + multi-peaked canyon thunder roll
    roll_env = (np.exp(-np.maximum(0, t - 0.04) * 0.85)
                * (0.65 + 0.35 * np.sin(2 * np.pi * (1.35 + variant * 0.3) * t + 0.5) ** 2))
    boom = lowpass(pink_noise(n, rng), 135) * roll_env * 2.2
    mid_rumble = bandpass(pink_noise(n, rng), 90, 420) * np.exp(-t * 1.45) * 0.95
    raw = crack + boom + mid_rumble
    return add_reverb(raw, delays_ms=(95, 210, 380, 590), decays=(0.34, 0.24, 0.16, 0.09))


def make_thunder_distant(variant=0):
    """Deep, low rolling thunder echoing across distant mountain valleys."""
    rng = np.random.default_rng(440 + variant)
    dur = 4.6
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    env = (np.sin(np.pi * np.clip(t / dur, 0, 1)) ** 0.9
           * (0.55 + 0.45 * np.sin(2 * np.pi * (0.75 + variant * 0.22) * t) ** 2))
    raw = lowpass(pink_noise(n, rng), 115) * env * 1.9 + bandpass(pink_noise(n, rng), 75, 260) * env * 0.55
    return fade(raw, fade_in=0.22, fade_out=0.55)


def make_blizzard_howl(variant=0):
    """Eerie whistling arctic wind sweeping across icefields and blowing snow."""
    rng = np.random.default_rng(450 + variant)
    dur = 4.4
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    swell = 0.45 + 0.55 * np.sin(np.pi * t / dur) ** 1.1
    f_whistle = 430 + 190 * np.sin(2 * np.pi * (0.24 + variant * 0.05) * t + variant) + 35 * np.sin(2 * np.pi * 1.1 * t)
    whistle = harmonic_tone(f_whistle, [(1, 0.34), (2, 0.09)], rng, breath=0.14) * swell
    snow_hiss = bandpass(rng.standard_normal(n), 1400, 6400) * (0.22 + 0.18 * swell)
    body = bandpass(pink_noise(n, rng), 160, 750) * swell * 0.85
    return fade(body + whistle * 0.55 + snow_hiss * 0.32, fade_in=0.3, fade_out=0.4)


def make_sandstorm_wind(variant=0):
    """Dry abrasive desert haboob wind with fine sand-grit hiss."""
    rng = np.random.default_rng(460 + variant)
    dur = 4.2
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    surge = 0.52 + 0.48 * np.sin(2 * np.pi * (0.31 + variant * 0.07) * t + 0.4) ** 2
    low_wind = bandpass(pink_noise(n, rng), 95, 420) * surge * 1.15
    grit = bandpass(rng.standard_normal(n), 1600, 7200) * (0.38 + 0.35 * surge) * 0.55
    return fade(low_wind + grit, fade_in=0.25, fade_out=0.35)


def make_rain_heavy(variant=0):
    """Rich torrential monsoon / downpour wash."""
    rng = np.random.default_rng(470 + variant)
    dur = 4.0
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    mod = 0.82 + 0.18 * np.sin(2 * np.pi * (0.35 + variant * 0.1) * t)
    wash = bandpass(pink_noise(n, rng), 320, 4800) * mod
    droplets = bandpass(rng.standard_normal(n), 2200, 7500) * 0.28 * mod
    return fade(wash + droplets, fade_in=0.22, fade_out=0.28)


def make_sleet_patter():
    """Crisp icy sleet and freezing-rain tick-patter."""
    rng = np.random.default_rng(480)
    dur = 2.2
    n = int(SR * dur)
    out = bandpass(pink_noise(n, rng), 600, 3800) * 0.16
    for _ in range(42):
        i0 = int(rng.uniform(0.02, dur - 0.06) * SR)
        plen = int(0.024 * SR)
        pt = np.linspace(0, 0.024, plen, endpoint=False)
        tick = (np.sin(2 * np.pi * rng.uniform(2200, 4400) * pt) * 0.35 + rng.standard_normal(plen) * 0.65) * np.exp(-pt * 140.0)
        out[i0:i0 + plen] += bandpass(tick, 1400, 7500) * rng.uniform(0.25, 0.75)
    return fade(out, fade_in=0.12, fade_out=0.18)


def make_brook_babble(variant=0):
    """Crystalline babbling mountain brook with resonant pebble-stream bubble pops."""
    rng = np.random.default_rng(800 + variant)
    dur = 3.2
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    swell = 0.78 + 0.22 * np.sin(2 * np.pi * (0.42 + variant * 0.11) * t + variant * 1.4)
    bed = bandpass(pink_noise(n, rng), 320, 2600) * 0.24 * swell
    bubbles = np.zeros(n)
    for _ in range(110):
        i0 = int(rng.integers(0, n - 1800))
        blen = int(rng.integers(320, 1200))
        bt = np.linspace(0, blen / SR, blen, endpoint=False)
        f0 = rng.uniform(620.0, 2100.0)
        f_curve = f0 * (1.0 + rng.uniform(0.18, 0.55) * (bt / (blen / SR)))
        env = np.sin(np.pi * bt / (blen / SR)) ** 0.7 * np.exp(-bt * rng.uniform(22.0, 52.0))
        phase = 2 * np.pi * np.cumsum(f_curve) / SR
        bubbles[i0:i0 + blen] += np.sin(phase) * env * rng.uniform(0.08, 0.28)
    raw = bed + bandpass(bubbles, 450, 4600) * 0.75
    return fade(raw, fade_in=0.22, fade_out=0.30)


def make_river_rush(variant=0):
    """Broad, warm rushing river current with gentle swell."""
    rng = np.random.default_rng(810 + variant)
    dur = 3.6
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    surge = 0.76 + 0.16 * np.sin(2 * np.pi * (0.28 + variant * 0.08) * t) + 0.08 * np.sin(2 * np.pi * 0.73 * t + 1.1)
    body = bandpass(pink_noise(n, rng), 110, 1450) * 0.58 * surge
    wash = bandpass(pink_noise(n, rng), 900, 3900) * 0.20 * (0.8 + 0.2 * np.sin(2 * np.pi * 0.55 * t + variant))
    return fade(body + wash, fade_in=0.26, fade_out=0.34)


def make_rapids_roar(variant=0):
    """Vigorous raging whitewater rapids with turbulent foam bursts."""
    rng = np.random.default_rng(820 + variant)
    dur = 3.4
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    churn = 0.70 + 0.20 * np.sin(2 * np.pi * (0.48 + variant * 0.12) * t) + 0.12 * np.sin(2 * np.pi * 1.15 * t + 0.7)
    roar = bandpass(pink_noise(n, rng), 95, 1100) * 0.62 * churn
    foam = bandpass(pink_noise(n, rng), 1100, 4800) * 0.36 * (0.65 + 0.35 * np.sin(2 * np.pi * 0.85 * t + variant * 2.0))
    splashes = np.zeros(n)
    for _ in range(42):
        i0 = int(rng.integers(0, n - 4400))
        slen = int(rng.integers(1400, 3800))
        st = np.linspace(0, slen / SR, slen, endpoint=False)
        burst = bandpass(rng.standard_normal(slen), 700, 4200) * np.sin(np.pi * st / (slen / SR)) * np.exp(-st * 7.5)
        splashes[i0:i0 + slen] += burst * rng.uniform(0.12, 0.34)
    raw = add_reverb(roar + foam + splashes * 0.55, delays_ms=(32, 68), decays=(0.20, 0.12))[:n]
    return fade(raw, fade_in=0.25, fade_out=0.35)


def make_waterfall_thunder(variant=0):
    """Deep canyon waterfall thunder, plunging sheet roar, and fine mist hiss."""
    rng = np.random.default_rng(830 + variant)
    dur = 4.0
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    heave = 0.84 + 0.12 * np.sin(2 * np.pi * (0.24 + variant * 0.07) * t) + 0.06 * np.sin(2 * np.pi * 0.61 * t + 1.8)
    sub = bandpass(pink_noise(n, rng), 48, 240) * 0.85 * heave
    sheet = bandpass(pink_noise(n, rng), 240, 1750) * 0.52 * heave
    mist = bandpass(pink_noise(n, rng), 1800, 5600) * 0.24
    raw = add_reverb(sub + sheet + mist, delays_ms=(52, 118, 195), decays=(0.30, 0.20, 0.11))[:n]
    return fade(raw, fade_in=0.32, fade_out=0.42)


def make_sail_billow(variant=0):
    """Heavy canvas sail snapping and billowing full in a fresh sea breeze."""
    rng = np.random.default_rng(840 + variant)
    dur = 1.9
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    snap = np.exp(-((t - 0.18) / 0.09) ** 2) * 0.9 + np.exp(-((t - 0.55) / 0.18) ** 2) * 0.55
    cloth = bandpass(pink_noise(n, rng), 120, 950) * (0.35 + 0.65 * snap)
    gust = bandpass(pink_noise(n, rng), 350, 2100) * np.sin(np.pi * t / dur) ** 0.8 * 0.35
    return fade(cloth + gust, fade_in=0.05, fade_out=0.28)


def make_hull_creak(variant=0):
    """Deep oak ship timbers creaking and groaning gently on ocean swells."""
    rng = np.random.default_rng(850 + variant)
    dur = 2.4
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    f = np.interp(t, [0.0, 0.5, 1.3, dur], [92 + variant * 14, 128 + variant * 18, 84, 68])
    f += 4.5 * np.sin(2 * np.pi * 11.0 * t)
    env = np.sin(np.pi * t / dur) ** 1.1 * (0.65 + 0.35 * np.sin(2 * np.pi * 2.2 * t))
    groan = harmonic_tone(f, [(1, 1.0), (2, 0.52), (3, 0.28), (4, 0.12)], rng, breath=0.08) * env
    return add_reverb(bandpass(groan, 65, 920), delays_ms=(45, 95), decays=(0.24, 0.14))[:n]


def make_bow_wake(variant=0):
    """Crisp ocean bow wave slicing through open water with foaming wake wash."""
    rng = np.random.default_rng(860 + variant)
    dur = 3.2
    n = int(SR * dur)
    t = np.linspace(0, dur, n, endpoint=False)
    swell = 0.72 + 0.22 * np.sin(2 * np.pi * (0.36 + variant * 0.08) * t) + 0.08 * np.sin(2 * np.pi * 0.92 * t)
    hull_wash = bandpass(pink_noise(n, rng), 140, 1400) * 0.55 * swell
    spray = bandpass(pink_noise(n, rng), 1300, 4800) * 0.28 * (0.7 + 0.3 * np.sin(2 * np.pi * 0.65 * t + variant))
    return fade(hull_wash + spray, fade_in=0.25, fade_out=0.35)


def make_orca_call(variant=0):
    rng = np.random.default_rng(340 + variant)
    dur = 1.45
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Resonant oceanic whale-whistle sweep with crisp harmonic overtones
    f = np.interp(t, [0.0, 0.32, 0.85, dur], [760 + variant * 110, 1280 + variant * 140, 920, 620])
    f += 22.0 * np.sin(2 * np.pi * 7.5 * t)
    env = np.sin(np.pi * (t / dur)) ** 0.75
    raw = harmonic_tone(f, [(1, 1.0), (2, 0.45), (3, 0.16)], rng, breath=0.04) * env
    return add_reverb(bandpass(raw, 420, 4200), delays_ms=(85, 175), decays=(0.30, 0.16))


def make_mouse_squeak(variant=0):
    rng = np.random.default_rng(350 + variant)
    dur = 0.28
    out = np.zeros(int(SR * dur))
    for st, f0 in [(0.02, 3400 + variant * 280), (0.14, 3850 + variant * 220)]:
        nlen = 0.075
        i0, n = int(st * SR), int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        f = f0 * (1.0 + 0.18 * np.sin(np.pi * t / nlen))
        env = np.sin(np.pi * (t / nlen)) ** 0.8
        out[i0:i0 + n] += bandpass(harmonic_tone(f, [(1, 1.0), (2, 0.2)], rng, breath=0.01), 2200, 7500) * env
    return out


def make_raccoon_chitter(variant=0):
    rng = np.random.default_rng(360 + variant)
    dur = 0.65
    out = np.zeros(int(SR * dur))
    for k in range(4):
        st = 0.04 + k * 0.14
        nlen = 0.085
        i0, n = int(st * SR), int(nlen * SR)
        t = np.linspace(0, nlen, n, endpoint=False)
        f = (680 + variant * 70 + (k % 2) * 140) * (1.0 + 0.22 * np.sin(2 * np.pi * 24 * t))
        env = np.sin(np.pi * (t / nlen)) ** 0.7
        out[i0:i0 + n] += bandpass(harmonic_tone(f, [(1, 1.0), (2, 0.48), (3, 0.18)], rng, breath=0.05), 420, 3200) * env
    return out


def main():
    SOUNDS_DIR.mkdir(parents=True, exist_ok=True)
    registry = {}

    def register(event_id, subtitle, clips, peak=0.66):
        names = []
        for idx, samples in enumerate(clips):
            rel = event_id.replace(".", "/") + (f"_{idx + 1}" if len(clips) > 1 else "")
            save_ogg(rel, samples, peak=peak)
            names.append(f"mcmax2:{rel}")
        registry[event_id] = {
            "subtitle": f"subtitles.mcmax2.{event_id}",
            "sounds": names,
        }

    register("entity.wolf.howl", "Wolf howls", [make_wolf_howl(0), make_wolf_howl(1)], peak=0.62)
    register("entity.deer.call", "Deer calls", [make_elk_bugle(0), make_elk_bugle(1)], peak=0.58)
    register("entity.duck.quack", "Mallard quacks", [make_duck_quack(0), make_duck_quack(1)], peak=0.56)
    register("entity.owl.hoot", "Owl hoots", [make_owl_hoot(0), make_owl_hoot(1)], peak=0.58)
    register("entity.eagle.cry", "Golden Eagle cries", [make_eagle_cry(0), make_eagle_cry(1)], peak=0.52)
    register("entity.seagull.call", "Seagull calls", [make_seagull_call(0), make_seagull_call(1)], peak=0.50)
    register("entity.ptarmigan.cluck", "Ptarmigan clucks", [make_ptarmigan_cluck(0), make_ptarmigan_cluck(1)], peak=0.48)
    register("entity.bigcat.growl", "Wild cat growls", [make_bigcat_growl(0), make_bigcat_growl(1)], peak=0.62)
    register("entity.bear.roar", "Grizzly Bear roars", [make_bear_roar(0), make_bear_roar(1)], peak=0.68)
    register("entity.crocodile.bellow", "Crocodile bellows", [make_croc_bellow(0), make_croc_bellow(1)], peak=0.62)
    register("entity.rattlesnake.rattle", "Rattlesnake rattles", [make_rattlesnake_rattle(0), make_rattlesnake_rattle(1)], peak=0.54)
    register("entity.beaver.slap", "Beaver slaps tail", [make_beaver_slap()], peak=0.70)
    register("entity.otter.chirp", "River creature chirps", [make_otter_chirp(0), make_otter_chirp(1)], peak=0.48)
    register("entity.seal.bark", "Harbor Seal barks", [make_seal_bark(0), make_seal_bark(1)], peak=0.54)
    register("entity.boar.grunt", "Wild Boar grunts", [make_boar_grunt(0), make_boar_grunt(1)], peak=0.56)
    register("entity.orca.call", "Orca calls", [make_orca_call(0), make_orca_call(1)], peak=0.58)
    register("entity.mouse.squeak", "Field Mouse squeaks", [make_mouse_squeak(0), make_mouse_squeak(1)], peak=0.40)
    register("entity.raccoon.chitter", "Raccoon chitters", [make_raccoon_chitter(0), make_raccoon_chitter(1)], peak=0.48)
    register("entity.leviathan.roar", "Abyssal Leviathan bellows", [make_leviathan_roar(0), make_leviathan_roar(1)], peak=0.72)
    register("entity.leviathan.shockwave", "Abyssal pressure wave", [make_leviathan_shockwave()], peak=0.72)
    register("entity.kraken.call", "Abyssal Kraken groans", [make_kraken_call(0), make_kraken_call(1)], peak=0.70)
    register("entity.kraken.maelstrom", "Kraken whirlpool surges", [make_kraken_maelstrom()], peak=0.68)
    register("entity.angler.snap", "Anglerfish snaps", [make_angler_snap()], peak=0.62)
    register("entity.jellyfish.pulse", "Jellyfish pulses", [make_jellyfish_pulse()], peak=0.42)
    register("block.hydrothermal.rumble", "Hydrothermal vent rumbles", [make_hydrothermal_rumble()], peak=0.50)
    register("weather.wind_gust", "Wind gusts", [make_wind_gust(0), make_wind_gust(1)], peak=0.44)
    register("weather.hail", "Hail patters", [make_hail_patter()], peak=0.44)
    register("weather.tornado_roar", "Tornado roars", [make_tornado_roar(0), make_tornado_roar(1)], peak=0.72)
    register("weather.hurricane_gale", "Hurricane gale howls", [make_hurricane_gale(0), make_hurricane_gale(1)], peak=0.66)
    register("weather.thunder_crack", "Thunder cracks overhead", [make_thunder_crack(0), make_thunder_crack(1)], peak=0.76)
    register("weather.thunder_distant", "Distant thunder rumbles", [make_thunder_distant(0), make_thunder_distant(1)], peak=0.62)
    register("weather.blizzard_howl", "Blizzard wind howls", [make_blizzard_howl(0), make_blizzard_howl(1)], peak=0.58)
    register("weather.sandstorm_wind", "Sandstorm wind whips", [make_sandstorm_wind(0), make_sandstorm_wind(1)], peak=0.56)
    register("weather.rain_heavy", "Torrential rain pours", [make_rain_heavy(0), make_rain_heavy(1)], peak=0.50)
    register("weather.sleet_patter", "Icy sleet patters", [make_sleet_patter()], peak=0.46)
    register("water.brook_babble", "Brook babbles", [make_brook_babble(0), make_brook_babble(1)], peak=0.44)
    register("water.river_rush", "River rushes", [make_river_rush(0), make_river_rush(1)], peak=0.52)
    register("water.rapids_roar", "Whitewater rapids roar", [make_rapids_roar(0), make_rapids_roar(1)], peak=0.60)
    register("water.waterfall_thunder", "Waterfall thunders", [make_waterfall_thunder(0), make_waterfall_thunder(1)], peak=0.68)
    register("nautical.sail_billow", "Sails snap and billow", [make_sail_billow(0), make_sail_billow(1)], peak=0.58)
    register("nautical.hull_creak", "Ship timbers creak", [make_hull_creak(0), make_hull_creak(1)], peak=0.46)
    register("nautical.bow_wake", "Bow slices through waves", [make_bow_wake(0), make_bow_wake(1)], peak=0.50)

    SOUNDS_JSON.write_text(json.dumps(registry, indent=2), encoding="utf-8")
    total_ogg = sum(len(v["sounds"]) for v in registry.values())
    print(f"Synthesized {len(registry)} sound events ({total_ogg} mono OGG Vorbis files) and wrote {SOUNDS_JSON.name}!")


if __name__ == "__main__":
    main()
