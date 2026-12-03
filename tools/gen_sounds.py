"""Sintetiza los sonidos de La Madriguera (mono, OGG Vorbis) con numpy: nada grabado, todo filtrado por FFT.

La tormenta se oye "a traves de varios metros de tierra": paso-bajo muy fuerte (casi solo graves), cola de reverberacion
sorda y nada de agudos. Es lo que oye alguien escondido bajo tierra, no alguien en mitad de la tormenta.
Uso: python tools/gen_sounds.py   (necesita numpy y soundfile)
"""
import os

import numpy as np
import soundfile as sf

SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'madriguera', 'sounds')
rng = np.random.default_rng(7)


def T(dur):
    return np.arange(int(dur * SR)) / SR


def spec(x, H):
    f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(np.fft.rfft(x) * H(np.maximum(f, 1e-3)), len(x))


def lp(x, fc, order=2):
    return spec(x, lambda f: 1 / np.sqrt(1 + (f / fc) ** (2 * order)))


def hp(x, fc, order=2):
    return spec(x, lambda f: 1 / np.sqrt(1 + (fc / f) ** (2 * order)))


def bp(x, lo, hi, order=2):
    return hp(lp(x, hi, order), lo, order)


def reson(x, f0, q):
    return spec(x, lambda f: 1 / np.sqrt(1 + q * q * (f / f0 - f0 / f) ** 2))


def varying_bp(x, fc, q, win=4096):
    """Paso-banda cuya frecuencia central cambia con el tiempo (overlap-add con ventanas de Hann)."""
    hop = win // 4
    out = np.zeros(len(x) + win)
    w = np.hanning(win)
    f = np.fft.rfftfreq(win, 1 / SR)
    f = np.maximum(f, 1e-3)
    pad = np.concatenate([x, np.zeros(win)])
    for i in range(0, len(x), hop):
        c = fc[min(i + win // 2, len(fc) - 1)]
        H = 1 / np.sqrt(1 + q * q * (f / c - c / f) ** 2)
        out[i:i + win] += np.fft.irfft(np.fft.rfft(pad[i:i + win] * w) * H, win) * w
    return out[:len(x)] / 1.5


def fade(x, a=0.01, b=0.05):
    n = len(x)
    e = np.ones(n)
    na, nb = int(a * SR), int(b * SR)
    if na:
        e[:na] = np.linspace(0, 1, na)
    if nb:
        e[-nb:] = np.linspace(1, 0, nb)
    return x * e


def norm(x, peak=0.9):
    return x / (np.abs(x).max() + 1e-9) * peak


def smooth_noise(n, rate):
    """Ruido lento (envolventes que respiran)."""
    k = max(2, int(n * rate / SR) + 2)
    pts = rng.random(k)
    return np.interp(np.linspace(0, k - 1, n), np.arange(k), pts)


# ---------------------------------------------------------------- tormenta

def wind():
    t = T(11.0)
    n = len(t)
    noise = rng.standard_normal(n)
    howl_f = 220 + 260 * smooth_noise(n, 0.5) + 60 * np.sin(2 * np.pi * 0.11 * t)
    howl = varying_bp(noise, howl_f, 6.0)
    body = lp(noise, 300) * 0.8
    gust = 0.35 + 0.65 * smooth_noise(n, 0.4) ** 1.5
    x = (howl * 0.9 + body * 1.3) * gust
    x = lp(x, 260, order=3)  # a traves de la tierra
    x = earth_room(x)
    return fade(norm(x, 0.7), 1.0, 1.0)


def rain():
    t = T(11.0)
    n = len(t)
    base = lp(rng.standard_normal(n), 700) * 0.6
    drops = np.zeros(n)
    idx = rng.integers(0, n - 2000, 7000)
    drops[idx] = rng.uniform(0.2, 1.0, len(idx)) * rng.choice([-1, 1], len(idx))
    kern = np.exp(-np.arange(300) / 40) * rng.standard_normal(300)
    drops = np.convolve(drops, kern, mode='same')
    x = lp(base + bp(drops, 200, 900) * 0.25, 380, order=3)
    x *= 0.8 + 0.2 * smooth_noise(n, 0.3)
    return fade(norm(earth_room(x), 0.55), 1.0, 1.0)


def thunder():
    """Trueno oido desde bajo tierra: chasquido apagado, estampido, y un retumbar largo que rueda a golpes.

    La tierra se come los agudos pero no los medios-graves (80-500 Hz): sin ellos solo queda un zumbido que no
    parece un trueno (asi sonaba antes, con paso-bajo a 170 Hz). Usa su propio generador para no cambiar los demas sonidos.
    """
    r = np.random.default_rng(11)
    t = T(9.0)
    n = len(t)

    def brown(fc):
        # ruido blanco en banda (no marron puro: el marron mete casi todo por debajo de 80 Hz y los altavoces no lo dan)
        b = np.cumsum(r.standard_normal(n))
        return norm(bp(r.standard_normal(n), 55, fc)) + 0.35 * norm(hp(lp(b - b.mean(), 120), 30))

    # 1. el rayo: varios chasquidos seguidos, rasgados, ya apagados por la tierra
    crack = np.zeros(n)
    for c in np.sort(r.uniform(0.12, 0.38, 6)):
        dt = t - c
        crack += r.uniform(0.4, 1.0) * r.standard_normal(n) * np.exp(-np.maximum(dt, 0) / r.uniform(0.012, 0.03)) * (dt > 0)
    crack = norm(lp(bp(crack, 60, 1400), 750))
    # 2. el estampido
    dt = t - 0.22
    boom_env = (1 - np.exp(-np.maximum(dt, 0) / 0.03)) * np.exp(-np.maximum(dt, 0) / 0.9) * (dt > 0)
    boom = brown(260) * boom_env
    # 3. el retumbar que rueda: rafagas cada vez mas flojas, con un temblor de 3-7 Hz
    roll_env = np.zeros(n)
    for c in np.sort(r.uniform(0.6, 6.8, 15)):
        dt = t - c
        rise, fall = r.uniform(0.04, 0.15), r.uniform(0.3, 1.0)
        roll_env += r.uniform(0.45, 1.0) * np.exp(-c / 3.6) * np.where(dt < 0, np.exp(-(dt / rise) ** 2), np.exp(-dt / fall))
    flutter = 0.72 + 0.28 * np.sin(2 * np.pi * np.cumsum(3.0 + 4.0 * smooth_noise(n, 1.5)) / SR)
    roll = brown(210) * roll_env * flutter
    # 4. la tierra del techo vibra: un poco de ruido medio que sigue a los golpes fuertes
    shake = boom_env * 0.9 + roll_env
    rattle = norm(bp(r.standard_normal(n), 300, 900)) * (shake / (shake.max() + 1e-9)) ** 1.5

    x = 0.5 * crack + 1.0 * norm(boom) + 0.9 * norm(roll) + 0.06 * rattle
    x = hp(lp(x, 620), 40)  # a traves de la tierra: sin agudos, con cuerpo
    x = earth_room(x, 1.6)
    x = np.tanh(1.6 * norm(x)) / np.tanh(1.6)  # algo comprimido: un trueno siempre "llena"
    return fade(norm(x, 0.92), 0.005, 1.5)


def earth_room(x, tail=0.9):
    """Cola de reverberacion sorda (ruido marron que decae), como un sotano: lo de fuera llega emborronado."""
    n = int(tail * SR)
    ir = np.cumsum(rng.standard_normal(n))
    ir = lp(ir - ir.mean(), 300) * np.exp(-np.arange(n) / (0.25 * SR))
    ir /= np.abs(ir).sum() + 1e-9
    wet = np.convolve(x, ir, mode='full')[:len(x)]
    return 0.55 * x / (np.abs(x).max() + 1e-9) + 0.45 * wet / (np.abs(wet).max() + 1e-9)


def creak():
    t = T(1.8)
    n = len(t)
    rate = 35 + 70 * np.sin(np.pi * t / 1.8) ** 2 + 15 * smooth_noise(n, 6)
    ph = np.cumsum(rate) / SR
    imp = np.zeros(n)
    imp[np.nonzero(np.diff(np.floor(ph)) > 0)[0]] = 1.0
    imp *= 0.6 + 0.4 * rng.random(n)
    x = reson(imp, 340, 18) + 0.7 * reson(imp, 810, 20) + 0.35 * reson(imp, 1650, 22)
    x *= np.sin(np.pi * t / 1.8) ** 0.8
    return fade(norm(lp(x, 2500), 0.8), 0.05, 0.2)


def dirt():
    t = T(2.2)
    n = len(t)
    density = 400 * np.exp(-t / 0.5) + 25
    grains = (rng.random(n) < density / SR).astype(float) * rng.uniform(0.2, 1.0, n)
    x = bp(grains, 700, 4500) + 0.15 * bp(rng.standard_normal(n), 400, 2500) * np.exp(-t / 0.6)
    for c in rng.uniform(0.05, 1.2, 4):
        k = (np.abs(t - c) < 0.002).astype(float)
        x += 0.6 * reson(k, rng.uniform(900, 1600), 12)
    return fade(norm(x, 0.7), 0.002, 0.3)


# ---------------------------------------------------------------- lo de despues

def step(seed):
    r = np.random.default_rng(seed)
    t = T(0.75)
    n = len(t)
    thud = np.sin(2 * np.pi * r.uniform(48, 60) * t) * np.exp(-t / 0.12)
    burst = lp(r.standard_normal(n), 220) * np.exp(-t / 0.06)
    crunch = bp(r.standard_normal(n), 300, 1400) * np.exp(-np.maximum(t - 0.02, 0) / 0.05) * 0.25
    x = norm(thud) + 0.8 * norm(burst) + crunch
    x = lp(x, 520)
    return fade(norm(x, 0.95), 0.002, 0.15)


def knock(seed):
    r = np.random.default_rng(seed)
    t = T(0.4)
    n = len(t)
    imp = np.zeros(n)
    imp[10] = 1.0
    imp[12] = -0.6
    x = reson(imp, r.uniform(170, 200), 9) + 0.6 * reson(imp, r.uniform(400, 440), 12) + 0.3 * reson(imp, 980, 15)
    x += 0.2 * bp(r.standard_normal(n), 1500, 5000) * np.exp(-t / 0.008)
    x *= np.exp(-t / 0.09)
    return fade(norm(x, 0.95), 0.0, 0.05)


def scratch():
    t = T(1.8)
    n = len(t)
    x = np.zeros(n)
    for start in (0.0, 0.45, 0.95, 1.3):
        seg = (t >= start) & (t < start + 0.38)
        local = t[seg] - start
        rate = rng.uniform(70, 130)
        am = 0.5 + 0.5 * np.sign(np.sin(2 * np.pi * rate * local))
        s = bp(rng.standard_normal(seg.sum()), 1800, 5500) * am * np.sin(np.pi * local / 0.38)
        x[seg] += s * rng.uniform(0.6, 1.0)
    x = x + 0.4 * reson(x, 900, 6)
    return fade(norm(lp(x, 3800), 0.85), 0.01, 0.1)


def mimic():
    """Una voz que intenta decir 'a-bue-lo... a-brid' con el tono equivocado, doblada y arrastrada."""
    t = T(2.6)
    n = len(t)
    f0 = 118 * np.exp(-t * 0.35) + 22 * np.sin(2 * np.pi * 0.6 * t) + 6 * np.sin(2 * np.pi * 7 * t)
    ph = 2 * np.pi * np.cumsum(f0) / SR
    glottal = np.sign(np.sin(ph)) * 0.3 + np.sin(ph) + 0.6 * np.sin(2 * ph) + 0.4 * np.sin(3 * ph)
    vowels = [(730, 1090), (300, 870), (530, 1840), (570, 840), (0, 0), (730, 1090), (270, 2290), (0, 0)]
    syl = len(t) // len(vowels)
    f1 = np.repeat([v[0] or 400 for v in vowels], syl + 1)[:n].astype(float)
    f2 = np.repeat([v[1] or 1200 for v in vowels], syl + 1)[:n].astype(float)
    k = 2000
    f1 = np.convolve(f1, np.ones(k) / k, mode='same')
    f2 = np.convolve(f2, np.ones(k) / k, mode='same')
    voice = varying_bp(glottal, f1, 5.0) + 0.7 * varying_bp(glottal, f2, 7.0)
    gaps = np.repeat([0.0 if v[0] == 0 else 1.0 for v in vowels], syl + 1)[:n]
    gaps = np.convolve(gaps, np.ones(1500) / 1500, mode='same')
    voice *= gaps
    # el doble desafinado que lo hace inquietante
    shift = np.interp(np.arange(n) * 0.94, np.arange(n), voice)
    x = voice + 0.6 * shift
    x *= 0.7 + 0.3 * np.sin(2 * np.pi * 31 * t)  # modulacion en anillo leve
    tail = rng.standard_normal(int(0.35 * SR)) * np.exp(-np.arange(int(0.35 * SR)) / (0.09 * SR))
    x = x + 0.35 * np.convolve(x, tail / np.abs(tail).sum() * 40, mode='same')
    x = lp(x, 2400)  # al otro lado de la puerta
    return fade(norm(x, 0.85), 0.05, 0.4)


def omen():
    t = T(8.0)
    n = len(t)
    drone = np.sin(2 * np.pi * 49 * t) + np.sin(2 * np.pi * 51.7 * t) + 0.5 * np.sin(2 * np.pi * 98.3 * t)
    whine = 0.12 * np.sin(2 * np.pi * np.cumsum(300 + 130 * t / 8.0) / SR) * np.sin(np.pi * t / 8.0)
    air = 0.3 * lp(rng.standard_normal(n), 250) * smooth_noise(n, 0.7)
    x = drone * (0.6 + 0.4 * np.sin(2 * np.pi * 0.25 * t)) + whine + air
    return fade(norm(x, 0.7), 2.0, 2.5)


def radio():
    """Radio de onda corta: estatica, crujidos, un silbido que se sintoniza y se pierde."""
    t = T(3.0)
    n = len(t)
    hiss = bp(rng.standard_normal(n), 400, 3200) * (0.5 + 0.5 * smooth_noise(n, 3))
    crackle = (rng.random(n) < 0.004).astype(float) * rng.uniform(-1, 1, n)
    crackle = bp(np.convolve(crackle, np.exp(-np.arange(60) / 8), mode='same'), 600, 5000)
    f = 900 + 700 * np.sin(2 * np.pi * 0.3 * t) ** 2
    whistle = 0.18 * np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-((t - 1.4) / 0.6) ** 2)
    x = hiss + 1.6 * crackle + whistle
    x *= 0.7 + 0.3 * np.sign(np.sin(2 * np.pi * 7.3 * t)) * 0.2
    return fade(norm(x, 0.6), 0.05, 0.4)


def write(name, x):
    x = np.asarray(x, dtype=np.float64)
    assert x.ndim == 1 and np.isfinite(x).all() and np.abs(x).max() <= 1.0, name
    p = os.path.join(OUT, name + '.ogg')
    sf.write(p, x.astype(np.float32), SR, format='OGG', subtype='VORBIS')
    back, sr = sf.read(p)
    assert sr == SR and back.ndim == 1 and abs(len(back) - len(x)) < SR // 10, name


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    write('tormenta_viento', wind())
    write('tormenta_lluvia', rain())
    write('tormenta_trueno', thunder())
    write('crujido', creak())
    write('tierra_cae', dirt())
    for i in range(3):
        write('paso%d' % (i + 1), step(30 + i))
    for i in range(2):
        write('golpe_puerta%d' % (i + 1), knock(40 + i))
    write('aranazo', scratch())
    write('imitacion', mimic())
    write('presagio', omen())
    write('radio', radio())
    print('ok', len(os.listdir(OUT)), 'ficheros')
