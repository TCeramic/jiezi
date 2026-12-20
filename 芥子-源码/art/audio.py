"""《芥子》全部声音：numpy 合成，无任何采样。输出 48k ogg。"""
import numpy as np, subprocess, os, sys, wave
SR = 48000
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'jiezi', 'sounds')
TMP = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'wav')
os.makedirs(OUT, exist_ok=True); os.makedirs(TMP, exist_ok=True)
rng = np.random.default_rng(64)
T = lambda d: np.arange(int(d * SR)) / SR
TAU = 2 * np.pi
# 调式：D 宫五声，低沉处以 D1 为地
D = 36.708
def note(semi, octv=0): return D * 2 ** (semi / 12 + octv)
PENTA = [0, 2, 4, 7, 9]

def noise(n): return rng.standard_normal(n)
def spec(n, shape, loop=True):
    """按频谱形状生成噪声；天然首尾相接。"""
    f = np.fft.rfftfreq(n, 1 / SR); s = shape(np.maximum(f, 1.0)); ph = rng.uniform(0, TAU, len(f)); x = np.fft.irfft(s * np.exp(1j * ph), n); return x / (np.std(x) + 1e-12)
def band(lo, hi, tilt=0.0, soft=.35):
    def g(f):
        a = 1 / (1 + np.exp(-(np.log2(f / lo)) / soft * 2)); b = 1 / (1 + np.exp((np.log2(f / hi)) / soft * 2)); return a * b * f ** tilt
    return g
def filt(x, shape):
    n = len(x); m = 2 ** int(np.ceil(np.log2(n + SR // 4))); return np.fft.irfft(np.fft.rfft(x, m) * shape(np.maximum(np.fft.rfftfreq(m, 1 / SR), 1.0)), m)[:n]
def env(t, a, d, curve=1.0):
    e = np.minimum(1, t / max(a, 1e-5)); return e * e * (3 - 2 * e) * np.exp(-np.maximum(0, t - a) / d) ** curve
def ss(a, b, x): x = np.clip((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x)
def ir(d, lo, hi, pre=.012, seed=1):
    r = np.random.default_rng(seed); n = int(d * SR * 1.2); t = np.arange(n) / SR; x = r.standard_normal(n); out = np.zeros(n)
    for k, (a, b, dd) in enumerate([(lo, hi * .25, d), (hi * .2, hi * .6, d * .62), (hi * .5, hi, d * .34)]):
        out += filt(x * np.exp(-6.9 * t / dd), band(a, b)) * (1, .8, .6)[k]
    out *= ss(0, .03, t) * .85 + .15; out = np.concatenate([np.zeros(int(pre * SR)), out]); return out / np.sqrt(np.sum(out ** 2))
def conv(x, h): m = 2 ** int(np.ceil(np.log2(len(x) + len(h)))); return np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(h, m), m)[:len(x) + len(h)]
def verb(x, d=3., lo=90, hi=7000, wet=.5, seed=1, cut=None):
    y = conv(x, ir(d, lo, hi, seed=seed)); y = y * wet * 1.0; y[:len(x)] += x; n = len(y) if cut is None else int(cut * SR); y = y[:n]
    if len(y) < n: y = np.pad(y, (0, n - len(y)))
    f = int(.25 * SR); y[-f:] *= np.cos(np.linspace(0, np.pi / 2, f)) ** 2; return y
def vloop(x, d=3., lo=90, hi=7000, wet=.5, seed=1):
    """循环素材的混响：环形卷积，接缝处余音照样在。"""
    h = ir(d, lo, hi, seed=seed); n = len(x); k = np.zeros(n)
    for i in range(0, len(h), n): s = h[i:i + n]; k[:len(s)] += s
    return x + wet * np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(k), n)
def bell(t, f, dec=2.5, bright=1., parts=((1, 1, 1), (2.003, .55, .72), (2.76, .34, .5), (4.07, .25, .36), (5.40, .17, .25), (6.8, .10, .18), (8.93, .07, .12))):
    y = np.zeros_like(t)
    for r, a, d in parts:
        if f * r > 17000: continue
        y += a * bright ** (r - 1) * np.sin(TAU * f * r * t + r) * np.exp(-t / (dec * d))
    return y * np.minimum(1, t / .002)
def bowl(t, f, dec=6.):
    """磬：每个分音都是一对相近的频率，因而会缓缓拍动。"""
    y = np.zeros_like(t)
    for r, a, b in ((1, 1, .23), (2.71, .5, .41), (5.15, .22, .63), (8.1, .1, .9), (11.6, .05, 1.2)):
        y += a * .5 * (np.sin(TAU * f * r * t) + np.sin(TAU * (f * r + b) * t + 1)) * np.exp(-t * r ** .55 / dec)
    return y * np.minimum(1, t / .004)
def pluck(t, f, dec=1.2, br=.5):
    y = np.zeros_like(t)
    for k in range(1, 18):
        if f * k * 1.01 > 16000: break
        y += np.sin(TAU * f * k * (1 + .00018 * k * k) * t) * np.exp(-t / dec * (1 + br * k)) * np.sin(k * .37 * np.pi) / k
    return y * np.minimum(1, t / .0015)
def put(y, x, at, g=1.):
    i = int(at * SR); n = min(len(x), len(y) - i)
    if n > 0 and i >= 0: y[i:i + n] += x[:n] * g
def sweep(f): return np.sin(TAU * np.cumsum(f) / SR)
def shaped(x, centers, width, hop=1024):
    """随时间移动的带通（STFT），用于风声与坠落。"""
    N = 4096; w = np.hanning(N + 1)[:-1]; y = np.zeros(len(x) + N); g = np.zeros(len(x) + N); x = np.pad(x, (0, N)); f = np.maximum(np.fft.rfftfreq(N, 1 / SR), 1)
    for i in range(0, len(x) - N, hop):
        c = centers[min(i, len(centers) - 1)]; wd = width[min(i, len(width) - 1)] if np.ndim(width) else width
        m = np.exp(-.5 * (np.log2(f / c) / wd) ** 2); y[i:i + N] += np.fft.irfft(np.fft.rfft(x[i:i + N] * w) * m, N) * w; g[i:i + N] += w * w
    return (y / np.maximum(g, .3))[:len(x) - N]
def norm(x, peak): return x / (np.max(np.abs(x)) + 1e-9) * peak
def soft(x, k=1.5): return np.tanh(x * k) / np.tanh(k)
SMALL = dict(behind_you=.55, giant_step=.6, finger_fall=.45, colossus_fall=.45, finger_impact=.4, colossus_land=.4, giant_air=.35, grow=.22)
def save(name, x, peak=.8, loop=False, dc=True):
    x = np.atleast_2d(x)
    if name in SMALL:                                        # 小喇叭放不出大地的声音，就让它听见泛音
        x = np.stack([c + SMALL[name] * np.max(np.abs(c)) * (lambda h: np.fft.irfft(np.fft.rfft(h) * band(115, 620, -.35)(np.maximum(np.fft.rfftfreq(len(h), 1 / SR), 1.0)) * 5, len(h)))(np.tanh(c / np.max(np.abs(c)) * 4.5) * np.abs(c) ** .25 / np.max(np.abs(c)) ** .25) for c in x])
    if dc and not loop: x = np.stack([filt(c, lambda f: 1 / (1 + (18 / f) ** 4)) for c in x])
    x = norm(x, peak); p = os.path.join(TMP, name + '.wav')
    if not loop: f = int(.012 * SR); x[:, -f:] *= np.linspace(1, 0, f)
    with wave.open(p, 'wb') as w: w.setnchannels(len(x)); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x.T, -1, 1) * 32767).astype('<i2').tobytes())
    r = subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', p, '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')]); assert r.returncode == 0, name
    f = np.fft.rfftfreq(x.shape[1], 1 / SR); S = np.abs(np.fft.rfft(x.mean(0))) ** 2; c = (S * f).sum() / S.sum(); seam = abs(x[:, 0] - x[:, -1]).max()
    print(f'{name:15s} {x.shape[1] / SR:5.2f}s ch{len(x)} rms {20 * np.log10(np.sqrt((x ** 2).mean()) + 1e-9):6.1f} dB  centroid {c:7.0f} Hz' + (f'  seam {seam:.4f}' if loop else ''))

def seed_drift():
    L = 12.; t = T(L); y = np.zeros_like(t); q = lambda f: round(f * L) / L
    for i, (s, o) in enumerate([(7, 5), (0, 6), (4, 6), (9, 6), (2, 7), (7, 7)]):
        f = q(note(s, o)); r = [2, 3, 5, 4, 7, 3][i]; a = .5 + .5 * np.sin(TAU * r * t / L + i * 1.9); y += a ** 3 * (np.sin(TAU * f * t + .6 * np.sin(TAU * round(4.2 * L) / L * t)) + .25 * np.sin(TAU * q(f * 2.76) * t)) * [.9, 1, .7, .55, .35, .25][i]
    for k in range(26):
        at = rng.uniform(0, L); f = note(PENTA[rng.integers(5)], 7 + rng.integers(2)); b = bell(T(1.6), f, .5, .7) * rng.uniform(.1, .34); i = int(at * SR); idx = (i + np.arange(len(b))) % len(y); np.add.at(y, idx, b)
    air = spec(len(t), band(2500, 9000, -.3)) * (.6 + .4 * np.sin(TAU * 2 * t / L)) * .10; save('seed_drift', vloop(y * .5 + air, 2.6, 400, 9000, .75, 3), .55, True)
def seed_land():
    t = T(1.2); y = np.zeros(int(4.6 * SR)); put(y, sweep(95 * np.exp(-t * 7) + 46) * np.exp(-t / .16), 0, 1.); put(y, filt(noise(len(t)), band(200, 1600)) * np.exp(-t / .05) * .5, 0)
    put(y, bowl(T(4.5), note(0, 3), 3.2), .02, .55)
    for i, s in enumerate([0, 4, 7, 12, 16]): put(y, bell(T(2.6), note(s, 5), 1.3, .6), .05 + i * .085, .20)
    save('seed_land', verb(y, 3.2, 120, 6000, .5, 5, 5.2), .8)
def grow():
    d = 10.6; t = T(d); e = ss(0, 1.2, t) * (1 - ss(8.4, 10.2, t)); y = filt(noise(len(t)), band(28, 130, -.2)) ; y = y / np.std(y) * e * (.30 + .08 * np.sin(TAU * 1.7 * t + 2 * np.sin(t)))
    f = 34 + 22 * ss(0, 9, t); y += soft(sweep(f) + .4 * sweep(f * 2.01), 1.3) * e * .55
    g = np.zeros_like(t)                                    # 石与石相磨：成千上万次细小的咬合
    for k in range(2300):
        at = rng.beta(1.5, 1.4) * 9.; w = T(rng.uniform(.004, .03)); g0 = filt(noise(len(w)), band(*(lambda c: (c * .7, c * 1.4))(rng.uniform(220, 2400)))) * np.exp(-w / (len(w) / SR * .3)); put(g, g0, at, rng.uniform(.1, 1) * (1 - .5 * at / 9))
    y += g / np.std(g) * .055
    for i, k in enumerate([1, 2, 3, 4, 5, 6, 8, 9, 10, 12]):      # 泛音列逐级点亮
        a = ss(.6 + i * .78, 2.6 + i * .78, t) * (1 - ss(8.8, 10.4, t)); y += a * np.sin(TAU * note(0, 1) * k * t + .4 * np.sin(TAU * .23 * t * (1 + i * .1))) * .20 / k ** .55
    z = np.zeros(int(14 * SR)); z[:len(y)] = y; put(z, bowl(T(5), note(0, 3), 4.2), 9.15, .55); put(z, bell(T(4), note(7, 4), 2.4, .5), 9.2, .22); save('grow', verb(z, 3.6, 60, 5000, .38, 7, 13.6), .85)
def bloom():
    d = 6.2; t = T(d); y = np.zeros(int(8.6 * SR))
    for i in range(10):                                      # 十瓣，每瓣一缕绸声
        w = T(1.5); c = 900 * 2 ** (1.6 * np.sin(w / 1.5 * np.pi)) * (1 + .05 * i); s = shaped(noise(len(w)), c, .55) * np.sin(w / 1.5 * np.pi) ** 2; put(y, s / (np.std(s) + 1e-9), .12 + i * .27 + rng.uniform(0, .08), .050)
    pad = np.zeros_like(t)
    for s, o, a in [(0, 2, 1), (7, 2, .8), (0, 3, .8), (4, 3, .7), (9, 3, .5), (2, 4, .42), (7, 4, .3)]:
        f = note(s, o)
        for dt in (-.9, 0, .8): pad += a * np.sin(TAU * f * 2 ** (dt * 5 / 1200) * t + rng.uniform(0, 6)) * (1 + .12 * np.sin(TAU * (4.1 + dt) * t)) / 3
    put(y, pad * ss(0, 2.6, t) * (1 - ss(3.2, 6.2, t)), 0, .20)
    for i, (s, o) in enumerate([(0, 4), (4, 4), (7, 4), (9, 4), (0, 5), (2, 5), (4, 5), (7, 5), (9, 5), (0, 6)]): put(y, pluck(T(2.2), note(s, o), 1.1, .45) + .3 * bell(T(2.2), note(s, o + 1), .9, .5), .35 + i * .262, .26 * (1 - .035 * i))
    put(y, bowl(T(4.4), note(0, 3), 3.6), 3.05, .34); save('bloom', verb(y, 4.2, 160, 8000, .62, 9, 9.6), .78)
def fold():
    y = np.zeros(int(4.6 * SR))
    for i in range(7): w = T(1.2); s = shaped(noise(len(w)), 1500 * 2 ** (-1.4 * w), .6) * np.sin(w / 1.2 * np.pi) ** 2; put(y, s / np.std(s), i * .2, .06)
    for i, s in enumerate([12, 9, 7, 4, 2, 0]): put(y, pluck(T(1.8), note(s, 4), .9, .5), .2 + i * .24, .22)
    put(y, bowl(T(3), note(0, 2), 2.2), 1.7, .3); save('fold', verb(y, 3.2, 120, 5000, .5, 11, 5.4), .6)
def lotus_loop():
    L = 24.; t = T(L); q = lambda f: round(f * L) / L; y = np.zeros_like(t)
    for s, o, a, r, p in [(0, 1, .75, 2, 0), (0, 2, 1, 3, 1), (7, 2, .62, 2, 2.2), (0, 3, .5, 5, .7), (4, 3, .30, 3, 3.1), (9, 3, .20, 4, 4.4), (2, 4, .12, 5, 5.2), (7, 4, .10, 7, 1.4)]:
        f = note(s, o); m = .55 + .45 * np.sin(TAU * r * t / L + p); y += a * m * .5 * (np.sin(TAU * q(f) * t + p) + np.sin(TAU * q(f + .21 + .08 * o) * t))
    for at, s, o, g in [(1.5, 0, 3, .5), (7.2, 7, 3, .34), (12.8, 4, 3, .3), (18.1, 9, 2, .42)]:
        b = bowl(T(11), note(s, o), 4.6) * g; np.add.at(y, (int(at * SR) + np.arange(len(b))) % len(y), b)
    air = spec(len(t), band(300, 1600, -.6)) * (.5 + .5 * np.sin(TAU * 4 * t / L - 1)) ** 2 * .16; save('lotus_loop', vloop(y * .5 + air, 4.5, 80, 4200, .55, 13), .6, True)
def mini_air():
    L = 20.; n = int(L * SR); t = T(L); w = spec(n, band(1400, 5200, -.5)) * (.35 + .65 * (.5 + .5 * np.sin(TAU * 3 * t / L + 1.1 * np.sin(TAU * 2 * t / L))) ** 2) * .20; y = w
    def chirp(kind):                                         # 小得像针尖的鸟
        d = {0: .07, 1: .16, 2: .05}[kind]; x = T(d); u = x / d; f = {0: 6200 + 2600 * np.sin(u * np.pi), 1: 5200 + 900 * np.sin(u * 22) + 1400 * u, 2: 8200 - 3000 * u}[kind]; return sweep(f) * np.sin(u * np.pi) ** 1.5
    for k in range(17):
        at = rng.uniform(0, L); kd = int(rng.integers(3)); pit = rng.uniform(.8, 1.15); g = rng.uniform(.05, .2)
        for j in range(int(rng.integers(2, 6))): c = chirp(kd); i = int((at + j * rng.uniform(.10, .17)) * SR); np.add.at(y, (i + np.arange(len(c))) % n, c * g)
    for k in range(520):                                     # 比雨点还小的溪流
        x = T(.012); f = rng.uniform(1800, 5200); b = np.sin(TAU * (f * x + f * 14 * x * x)) * np.exp(-x / .003); i = int(rng.uniform(0, L) * SR); np.add.at(y, (i + np.arange(len(b))) % n, b * rng.uniform(.01, .06))
    save('mini_air', vloop(y, 1.4, 900, 11000, .35, 15), .5, True)
def behind_you():
    d = 7.; t = T(d); hit = 1.28; y = np.zeros_like(t); rise = ss(0, hit, t) ** 2 * (t < hit)
    y += sweep(24 + 22 * np.clip(t / hit, 0, 1) ** 2) * rise * .8; br = shaped(noise(len(t)), 180 * 2 ** (2.2 * np.clip(t / hit, 0, 1)), .7); y += br / np.std(br) * rise * .16           # 一口很深的吸气
    p = np.maximum(0, t - hit); on = t >= hit; y += on * (sweep(30 + 46 * np.exp(-p * 9)) * np.exp(-p / 1.5) * 1.25 + sweep(61 + 40 * np.exp(-p * 12)) * np.exp(-p / .7) * .5)
    g = np.zeros_like(t)                                     # 极远处的低吟：不和谐的五度
    for f, a in ((note(0, 1), 1), (note(6.6, 1), .7), (note(0, 2) * 1.01, .5), (note(13.2, 1), .34), (note(19, 1), .2)): g += a * np.sin(TAU * f * t + 2.5 * np.sin(TAU * .31 * t + f))
    y += on * g * ss(0, .7, p) * np.exp(-p / 1.9) * .30; c = filt(noise(len(t)), band(60, 420, -.4)); y += on * c / np.std(c) * np.exp(-p / .5) * .22; save('behind_you', verb(soft(y, 1.1), 5.5, 40, 2600, .55, 17, 8.8), .97)
def giant_step():
    d = 2.6; t = T(d); y = sweep(27 + 52 * np.exp(-t * 13)) * np.exp(-t / .42) * (1 - np.exp(-t / .004)) + .45 * sweep(52 + 60 * np.exp(-t * 18)) * np.exp(-t / .20); c = filt(noise(len(t)), band(50, 300, -.3)); y += c / np.std(c) * env(t, .02, .22) * .30
    g = np.zeros_like(t)
    for k in range(340): at = .02 + rng.exponential(.26); w = T(.02); put(g, filt(noise(len(w)), band(160, 900)) * np.exp(-w / .005), at, rng.uniform(.1, 1) * np.exp(-at / .5))
    y += g / np.std(g) * .05; y = soft(y, 1.4); e = np.zeros(int(5 * SR)); put(e, y, 0); put(e, filt(y, band(20, 260)), .62, .28); put(e, filt(y, band(20, 170)), 1.31, .13); save('giant_step', verb(e, 4.2, 30, 900, .45, 19, 5.6), .95)
def giant_air():
    L = 28.; n = int(L * SR); t = T(L); ch = []
    for c in range(2):
        a = spec(n, band(34, 150, -.55)) * (.55 + .45 * np.sin(TAU * 3 * t / L + c)); b = spec(n, band(160, 760, -.75)) * (.30 + .70 * (.5 + .5 * np.sin(TAU * 4 * t / L + 1.4 + c * .5)) ** 2) * .5
        br = spec(n, band(240, 560, -.2)) * (.5 + .5 * np.sin(TAU * 5 * t / L - 1.2)) ** 5 * .42                     # 有人在呼吸，一口要五六秒
        q = lambda f: round(f * L) / L; dr = sum(g * np.sin(TAU * q(note(s, o) + c * .06) * t + c) * (.6 + .4 * np.sin(TAU * r * t / L + s)) for s, o, g, r in ((0, 1, .5, 2), (7, 1, .28, 3), (0, 2, .16, 5))); ch.append(a * .9 + b + br + dr * .9)
    save('giant_air', np.stack([vloop(c, 5, 30, 1500, .4, 21 + i) for i, c in enumerate(ch)]), .7, True)
def falling(name, d, lo, hi, body, seed):
    t = T(d + .22); u = np.clip(t / d, 0, 1); a = u ** 2.6 * (1 - ss(d - .01, d + .16, t)); c = hi * 2 ** (-np.log2(hi / lo) * u ** 1.6); w1 = shaped(noise(len(t)), c, .42); w2 = shaped(noise(len(t)), c * 3.1, .7); fl = 1 + .3 * np.sin(TAU * np.cumsum(5 + 9 * u) / SR)
    y = (w1 / np.std(w1) * .9 + w2 / np.std(w2) * .22 * (1 - u * .5)) * fl * a; y += soft(sweep(body * 2 ** (-1.3 * u)) + .5 * sweep(body * 1.498 * 2 ** (-1.3 * u)), 1.2) * a * .55; b = filt(noise(len(t)), band(26, 110, -.3)); y += b / np.std(b) * a * .7; save(name, verb(y, 1.6, 50, 3000, .2, seed, d + .9), .85)
def finger_impact():
    d = 3.2; t = T(d); y = 1.3 * sweep(25 + 95 * np.exp(-t * 16)) * np.exp(-t / .62) + .6 * sweep(48 + 130 * np.exp(-t * 22)) * np.exp(-t / .26); c = filt(noise(len(t)), band(60, 2400, -.45)); y += c / np.std(c) * np.exp(-t / .12) * .55
    g = np.zeros_like(t)                                     # 抛起的土石陆续落回
    for k in range(900): at = .12 + rng.gamma(2.2, .34); f = rng.uniform(150, 1900); w = T(.03); put(g, filt(noise(len(w)), band(f * .7, f * 1.5)) * np.exp(-w / .006), at, rng.uniform(.1, 1) ** 2 * np.exp(-at / 1.1))
    y += g / np.std(g) * .085; y = soft(y, 1.8); e = np.zeros(int(5.8 * SR)); put(e, y, 0); put(e, filt(y, band(24, 420)), .84, .26); put(e, filt(y, band(24, 260)), 1.72, .12); save('finger_impact', verb(e, 4.6, 36, 1800, .42, 23, 6.6), .97)
def finger_tap():
    t = T(.9); y = sweep(170 * np.exp(-t * 30) + 92) * np.exp(-t / .035) + filt(noise(len(t)), band(600, 3800)) * np.exp(-t / .007) * .5 + bell(t, note(7, 6), .34, .5) * .16 + bell(t, note(0, 7), .24, .4) * .09; save('finger_tap', verb(y, 1.1, 300, 8000, .35, 25, 1.7), .7)
def pinch():
    t = T(.5); s = shaped(noise(len(t)), 1300 * 2 ** (1.4 * t / .5), .5) * np.sin(np.clip(t / .3, 0, 1) * np.pi) ** 1.4; y = s / np.std(s) * .18 + sweep(240 + 320 * t) * np.exp(-((t - .12) / .06) ** 2) * .30; put(y, pluck(T(.36), note(4, 5), .2, .6), .12, .35); save('pinch', verb(y, 1., 300, 7000, .35, 27, 1.3), .62)
def release():
    t = T(.9); s = shaped(noise(len(t)), 2100 * 2 ** (-1.7 * t / .9), .6) * env(t, .06, .2); y = s / np.std(s) * .2; put(y, pluck(T(.7), note(0, 5), .4, .5), .02, .35); put(y, pluck(T(.7), note(7, 4), .4, .5), .1, .25); save('release', verb(y, 1.4, 250, 7000, .4, 29, 1.8), .6)
def pour():
    d = 3.; t = T(d); y = np.zeros_like(t); b = shaped(noise(len(t)), 1500 + 500 * np.sin(7 * t), .7); y += b / np.std(b) * .06 * np.sin(np.clip(t / 2.3, 0, 1) * np.pi) ** .6
    for k in range(760): at = rng.beta(1.6, 1.8) * 2.5; f = rng.uniform(420, 2600); w = T(rng.uniform(.015, .06)); put(y, np.sin(TAU * (f * w + f * rng.uniform(3, 9) * w * w)) * np.exp(-w / (len(w) / SR * .28)), at, rng.uniform(.02, .15))
    th = filt(noise(len(t)), band(30, 120, -.4)); y += th / np.std(th) * ss(1.2, 2.2, t) * np.exp(-np.maximum(0, t - 2.2) / .5) * .10; save('pour', verb(y, 2.2, 200, 7000, .35, 31, 4.4), .7)
def colossus_land():
    d = 3.8; t = T(d); y = 1.4 * sweep(23 + 74 * np.exp(-t * 11)) * np.exp(-t / .85) + .6 * sweep(41 + 90 * np.exp(-t * 15)) * np.exp(-t / .4)
    for f, a, dd in ((47.3, .35, 2.2), (81.9, .30, 1.7), (126.4, .22, 1.3), (203.1, .14, .9), (318.7, .09, .6)): y += a * np.sin(TAU * f * t + 3 * np.exp(-t * 4)) * np.exp(-t / dd)           # 庞然之物自身的鸣响
    c = filt(noise(len(t)), band(40, 1500, -.5)); y += c / np.std(c) * np.exp(-t / .22) * .6; g = np.zeros_like(t)
    for k in range(1200): at = .1 + rng.gamma(2.2, .5); f = rng.uniform(110, 1300); w = T(.04); put(g, filt(noise(len(w)), band(f * .7, f * 1.5)) * np.exp(-w / .008), at, rng.uniform(.1, 1) ** 2 * np.exp(-at / 1.6))
    y += g / np.std(g) * .09; y = soft(y, 1.7); e = np.zeros(int(6.6 * SR)); put(e, y, 0); put(e, filt(y, band(22, 300)), 1.02, .3); put(e, filt(y, band(22, 180)), 2.1, .14); save('colossus_land', verb(e, 5.2, 30, 1500, .42, 33, 7.6), .97)
def risset(t, rate, f0=27.5, octs=9, center=4.2, width=1.55, rat=1.):
    """谢帕德–里塞滑音：永远在动，却哪里也不去。"""
    y = np.zeros_like(t); ph = np.cumsum(rate) / SR
    for k in range(octs): p = (k + ph) % octs; f = f0 * rat * 2 ** p; y += np.exp(-.5 * ((p - center) / width) ** 2) * np.sin(TAU * np.cumsum(f) / SR + k * 1.7) * np.sin(np.pi * np.clip(p / octs, 0, 1)) ** .5
    return y
def travel(name, inn, total, swap, seed):
    d = total / 20 + .3; t = T(d); u = t / (total / 20); sw = swap / 20; sg = -1 if inn else 1; rate = sg * (.16 + .62 * np.exp(-((t - sw) / 1.05) ** 2)); ch = []
    for c in range(2):
        e = ss(0, 1.1, t) * (1 - ss(total / 20 - 1.2, d, t)); g = risset(t, rate, rat=1 + c * .0016) * .34 + risset(t, rate, rat=1.498 * (1 - c * .0013)) * .20; y = g * e
        cen = (300 * 2 ** (3.0 * np.exp(-((t - sw) / .8) ** 2))); w = shaped(noise(len(t)), cen, .75); y += w / np.std(w) * np.exp(-((t - sw) / .72) ** 2) * .30; b = filt(noise(len(t)), band(28, 120, -.3)); y += b / np.std(b) * np.exp(-((t - sw) / .9) ** 2) * .30; y += sweep(np.full(len(t), 36.7)) * np.exp(-((t - sw) / .8) ** 2) * .35
        z = np.zeros(int((d + 3.6) * SR)); put(z, y, 0); end = total / 20 - .35
        for i, (s, o) in enumerate([(0, 2), (7, 2), (4, 3), (9, 3), (2, 4), (7, 4)] if inn else [(0, 3), (4, 3), (7, 3), (12, 3), (4, 5), (7, 5)]): put(z, bowl(T(3.6), note(s, o) * (1 + c * .0009), 2.4), end + i * .055 + c * .006, .17 / (1 + i * .22))
        ch.append(verb(z, 4.2, 90, 6500, .42, seed + c, d + 3.4))
    save(name, np.stack(ch), .82)
def thread():
    y = np.zeros(int(3.6 * SR))
    for i, s in enumerate([0, 4, 7, 9, 12, 16, 19, 21, 24, 28]): put(y, pluck(T(2.4), note(s, 4), 1.3, .30), i * .058, .3 * (.94 ** i))
    t = T(3.4); put(y, np.sin(TAU * note(0, 5) * t + 2 * np.sin(TAU * 5.1 * t)) * env(t, .5, .9) * .07, 0); save('thread', verb(y, 3.4, 250, 9000, .6, 37, 4.8), .62)
ALL = dict(seed_drift=seed_drift, seed_land=seed_land, grow=grow, bloom=bloom, fold=fold, lotus_loop=lotus_loop, mini_air=mini_air, behind_you=behind_you, giant_step=giant_step, giant_air=giant_air,
           finger_fall=lambda: falling('finger_fall', 2.3, 70, 520, 74, 41), finger_impact=finger_impact, finger_tap=finger_tap, pinch=pinch, release=release, pour=pour,
           colossus_fall=lambda: falling('colossus_fall', 2.9, 48, 620, 55, 43), colossus_land=colossus_land, travel_in=lambda: travel('travel_in', True, 112, 62, 45), travel_out=lambda: travel('travel_out', False, 104, 44, 47), thread=thread)
for k in (sys.argv[1:] or ALL): ALL[k]()
