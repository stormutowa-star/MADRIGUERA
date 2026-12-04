"""Genera texturas, modelos de bloque, blockstates, modelos de item, idioma y sounds.json de La Madriguera.

Uso: python tools/gen_assets.py   (desde la raiz del proyecto; necesita Pillow)
Las UV de la nutria deben coincidir con NutriaModel.createLayer() (espacio 64x64, textura x4 = 256).
"""
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'madriguera')
S = 4


def path(*p):
    f = os.path.join(ROOT, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f


def wjson(obj, *p):
    with open(path(*p), 'w', encoding='utf-8') as fh:
        json.dump(obj, fh, ensure_ascii=False, indent=2)


def clamp(v):
    return max(0, min(255, int(round(v))))


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))


def mul(c, f):
    return tuple(clamp(x * f) for x in c)


# ====================================================================== nutria

def faces(u, v, w, h, d):
    """Rectangulos (x0, y0, ancho, alto) en pixeles de textura de cada cara, convencion de ModelPart."""
    def r(x, y, ww, hh):
        return (int(round(x * S)), int(round(y * S)), max(1, int(round(ww * S))), max(1, int(round(hh * S))))
    return {
        'top': r(u + d, v, w, d),
        'bottom': r(u + d + w, v, w, d),
        'side_a': r(u, v + d, d, h),
        'front': r(u + d, v + d, w, h),
        'side_b': r(u + d + w, v + d, d, h),
        'back': r(u + 2 * d + w, v + d, w, h),
    }


class Painter:
    def __init__(self, seed):
        self.img = Image.new('RGBA', (64 * S, 64 * S), (0, 0, 0, 0))
        self.px = self.img.load()
        self.rng = random.Random(seed)
        # ruido de pelo: vetas verticales cortas
        self.grain = [[self.rng.random() for _ in range(64 * S)] for _ in range(64 * S)]

    def fill(self, rect, fn, fur=True):
        x0, y0, w, h = rect
        for py in range(h):
            for px in range(w):
                lx = (px + 0.5) / w
                ly = (py + 0.5) / h
                c = fn(lx, ly, px, py)
                if c is None:
                    continue
                if len(c) == 4:
                    self.px[x0 + px, y0 + py] = c
                    continue
                if fur:
                    g = self.grain[(y0 + py) // 2][x0 + px]
                    g2 = self.grain[(y0 + py)][(x0 + px) // 2]
                    c = mul(c, 0.9 + 0.12 * g + 0.06 * g2)
                self.px[x0 + px, y0 + py] = c + (255,)

    def box(self, u, v, w, h, d, fns, fur=True):
        f = faces(u, v, w, h, d)
        for name, rect in f.items():
            fn = fns.get(name, fns.get('all'))
            if fn is not None:
                self.fill(rect, fn, fur)


def otter(seed, base, dark, cream, extra):
    P = Painter(seed)
    nose = (38, 26, 22)
    paw = mul(dark, 0.75)

    def side_belly(lx, ly, *_):
        return base if ly < 0.6 else mix(base, cream, min(1, (ly - 0.6) / 0.4) * 0.45)

    # cuerpo
    P.box(0, 0, 7, 6, 12, {
        'top': lambda lx, ly, *_: mix(dark, base, min(1, abs(lx - 0.5) * 2.4)),
        'bottom': lambda *_: mix(base, cream, 0.45),
        'side_a': side_belly, 'side_b': side_belly,
        'front': lambda lx, ly, *_: mix(base, cream, 0.5) if ly > 0.4 else base,
        'back': lambda lx, ly, *_: mix(base, dark, 0.2),
    })

    # cuello
    def neck_side(lx, ly, *_):
        return base if ly < 0.45 else mix(base, cream, 0.85)
    P.box(38, 0, 5, 5, 4, {
        'top': lambda *_: base, 'bottom': lambda *_: cream,
        'side_a': neck_side, 'side_b': neck_side,
        'front': lambda lx, ly, *_: base if ly < 0.25 else cream,
        'back': lambda *_: base,
    })

    # bufanda (abuelo y cria)
    sc1, sc2 = extra.get('scarf', (base, base))

    def knit(lx, ly, px, py):
        band = (py // 6) % 2
        c = sc1 if band == 0 else sc2
        if (px + (py // 2)) % 4 == 0:
            c = mul(c, 0.85)
        return c
    P.box(38, 9, 5, 5, 4, {'all': knit}, fur=False)
    P.box(28, 43, 2, 3, 1, {'all': lambda lx, ly, px, py: (sc2 if ly > 0.8 and px % 2 == 0 else knit(lx, ly, px, py))}, fur=False)

    # cabeza
    eyes = []

    def head_front(lx, ly, px, py):
        w, h = 6 * S, 5 * S
        for ex in (1.45, 4.55):
            cx, cy = ex * S, 1.55 * S
            dd = math.hypot(px + 0.5 - cx, py + 0.5 - cy)
            ssj = extra.get('ssj_eye')
            if ssj and dd < 3.3:
                # super saiyajin: ojo cian sin pupila (#00FFFF de DMZ), entornado y con el ceno hacia la nariz
                inward = (px + 0.5 - cx) * (1 if ex < 3 else -1)
                lid = cy - 0.55 * S + inward * 0.32
                if py + 0.5 < lid:
                    return mul(dark, 0.8) + (255,) if py + 0.5 > lid - 1.6 else base + (255,)
                if dd < 2.7:
                    if math.hypot(px + 0.5 - (cx - 0.8), py + 0.5 - (cy + 0.2)) < 0.8:
                        return (235, 255, 255, 255)
                    return mix(ssj, (0, 120, 140), min(1.0, dd / 2.7) * 0.55) + (255,)
                return mul(dark, 0.75) + (255,)
            if dd < 2.7:
                if math.hypot(px + 0.5 - (cx - 0.9), py + 0.5 - (cy - 0.9)) < 0.9:
                    return (250, 250, 245, 255)
                return (18, 14, 12, 255)
            if dd < 3.3:
                return mul(base, 0.7) + (255,)
            # cejas blancas y pobladas del abuelo
            if extra.get('brows') and cy - 4.6 < py + 0.5 < cy - 3.0 and abs(px + 0.5 - cx) < 3.4:
                return extra['brows'] + (255,)
        if ly > 0.62:
            c = cream
            # coloretes
            if extra.get('blush') and ly > 0.66 and ly < 0.9 and (lx < 0.2 or lx > 0.8):
                c = mix(cream, extra['blush'], 0.5)
            return c
        return base
    P.box(0, 18, 6, 5, 5, {
        'top': lambda lx, ly, *_: mix(dark, base, min(1, abs(lx - 0.5) * 2.2)),
        'bottom': lambda *_: cream,
        'side_a': lambda lx, ly, *_: base if ly < 0.6 else cream,
        'side_b': lambda lx, ly, *_: base if ly < 0.6 else cream,
        'front': head_front,
        'back': lambda *_: base,
    })

    # hocico con puntitos de bigote
    muzzle = mix(base, cream, 0.75)

    def snout_front(lx, ly, px, py):
        if ly > 0.85:
            return mul(cream, 0.8)
        if (px % 4 == 1 and py % 4 == 2) and (lx < 0.3 or lx > 0.7):
            return mul(base, 0.6)
        return mix(cream, muzzle, ly)

    def snout_side(lx, ly, px, py):
        if (px % 4 == 1 and py % 4 == 2) and ly > 0.3:
            return mul(base, 0.6)
        return muzzle if ly > 0.35 else mix(base, cream, 0.4)
    P.box(22, 18, 4, 3, 3, {
        'top': lambda *_: mix(base, cream, 0.35), 'bottom': lambda *_: cream,
        'side_a': snout_side, 'side_b': snout_side, 'front': snout_front, 'back': lambda *_: base,
    })
    # nariz
    P.box(50, 18, 2, 1, 1, {'all': lambda lx, ly, *_: (70, 56, 52) if ly < 0.3 and 0.2 < lx < 0.6 else nose})
    # mandibula: por dentro rosa
    P.box(36, 18, 3.6, 1, 2.8, {
        'top': lambda *_: (150, 72, 72), 'all': lambda *_: cream,
        'back': lambda *_: (120, 50, 55),
    })
    # orejas
    P.box(56, 18, 1.5, 1.2, 1, {'all': lambda *_: base, 'front': lambda *_: mul(dark, 0.8)})
    # patas
    def limb(lx, ly, *_):
        return paw if ly > 0.8 else base
    P.box(0, 28, 2.5, 5, 2.5, {'all': limb, 'top': lambda *_: base, 'bottom': lambda lx, ly, *_: (205, 170, 160) if 0.3 < lx < 0.7 and ly < 0.5 else paw})
    P.box(10, 28, 3, 5, 3.5, {'all': limb, 'top': lambda *_: base, 'bottom': lambda lx, ly, *_: (205, 170, 160) if 0.3 < lx < 0.7 and 0.3 < ly < 0.7 else paw})
    # cola: se oscurece hacia la punta
    def tail_fn(k0, k1):
        def side(lx, ly, *_):
            return mix(base, dark, k0 + (k1 - k0) * lx)

        def top(lx, ly, *_):
            return mix(base, dark, k0 + (k1 - k0) * ly)
        return {'side_a': lambda lx, ly, *a: mix(base, dark, k0 + (k1 - k0) * (1 - lx)), 'side_b': side,
                'top': top, 'bottom': lambda lx, ly, *_: mix(mix(base, cream, 0.3), dark, k0 + (k1 - k0) * ly),
                'front': lambda *_: mix(base, dark, k0), 'back': lambda *_: mix(base, dark, k1)}
    P.box(23, 28, 4, 3, 5, tail_fn(0.1, 0.35))
    P.box(41, 28, 3, 2, 5, tail_fn(0.35, 0.6))
    P.box(0, 37, 2, 1.5, 4, tail_fn(0.6, 0.85))

    # bigotes: cajas finas de un solo color (zona libre 0..10 x 52..53)
    P.fill((0, 52 * S, 10 * S, S), lambda lx, ly, px, py: (240, 234, 222, 255), fur=False)

    # gafas de laton
    gold = extra.get('glasses')

    def glasses(lx, ly, px, py):
        if gold is None:
            return (0, 0, 0, 0)
        for cx in (1.45 * S, 4.55 * S):
            dd = math.hypot(px + 0.5 - cx, py + 0.5 - 1.0 * S)
            if 2.6 < dd < 3.6:
                return gold + (255,)
            if dd <= 2.6:
                return (235, 245, 250, 255) if (px - cx + 1.2 * S) ** 2 + (py - 0.5 * S) ** 2 < 0.5 * S * S else (0, 0, 0, 0)
        if 2.9 * S - 1 < px < 3.1 * S + 1 and 0.6 * S < py < 0.9 * S + 1:
            return gold + (255,)
        return (0, 0, 0, 0)
    # solo la cara de delante: con grosor 0, delante y detras son coplanares y parpadeaban (z-fighting)
    P.box(20, 37, 6, 2, 0, {'front': glasses}, fur=False)

    # panuelo de lunares y flor (mama)
    kr = extra.get('kerchief', (150, 40, 40))

    def dots(lx, ly, px, py):
        if (px % 8 in (3, 4)) and (py % 8 in (3, 4)):
            return (240, 235, 225)
        return kr
    P.box(0, 43, 6, 2, 5, {'all': dots}, fur=False)
    P.box(22, 43, 2, 2, 1, {'all': lambda *_: mul(kr, 0.85)}, fur=False)

    def flower(lx, ly, px, py):
        dx, dy = lx - 0.5, ly - 0.5
        r = math.hypot(dx, dy)
        if r < 0.16:
            return (240, 196, 60, 255)
        ang = math.atan2(dy, dx)
        if r < 0.42 + 0.08 * math.cos(ang * 5):
            return (252, 240, 248, 255) if r > 0.25 else (246, 206, 222, 255)
        return (0, 0, 0, 0)
    P.box(32, 37, 2, 2, 0, {'front': flower}, fur=False)

    # pelaje erizado (NutriaModel.fur, solo en la cinematica): zona libre 40..64 x 40..64 en tres franjas de 8 filas,
    # raiz (v 40), medio (v 48) y punta (v 56), cada una de un tono, que se aclara hacia la punta como el pelo de verdad.
    # Transformado (ssj_hair): dorado del super saiyajin de DMZ; si no, el propio pelo de la nutria (se eriza aun castano)
    hair = extra.get('ssj_hair')
    if hair:
        bands = (mix(base, hair, 0.35), hair, mix(hair, (255, 250, 228), 0.75))
    else:
        bands = (mix(base, dark, 0.3), base, mix(base, cream, 0.35))
    if extra.get('fur'):
        for i, c in enumerate(bands):
            P.fill((40 * S, (40 + 8 * i) * S, 24 * S, 8 * S), lambda lx, ly, px, py, c=c: c)
    return P.img


def otters():
    otter(1, (112, 94, 78), (74, 61, 50), (206, 198, 182),
          {'scarf': ((62, 118, 72), (214, 204, 172)), 'glasses': (201, 162, 58), 'brows': (236, 236, 230), 'fur': True}
          ).save(path('textures', 'entity', 'nutria_abuelo.png'))
    # el abuelo transformado: pelo #FFE89E y ojos #00FFFF (los colores del super saiyajin de DMZ); sin gafas (se las guarda)
    otter(1, (240, 206, 104), (212, 166, 62), (255, 240, 196),
          {'scarf': ((62, 118, 72), (214, 204, 172)), 'brows': (255, 232, 158), 'ssj_eye': (0, 255, 255), 'ssj_hair': (255, 232, 158),
           'fur': True}
          ).save(path('textures', 'entity', 'nutria_abuelo_ssj.png'))
    otter(2, (128, 82, 48), (86, 54, 32), (232, 208, 170),
          {'kerchief': (184, 58, 58), 'blush': (230, 120, 120)}
          ).save(path('textures', 'entity', 'nutria_madre.png'))
    otter(3, (146, 100, 60), (104, 70, 42), (242, 222, 190),
          {'scarf': ((226, 178, 50), (190, 62, 52)), 'blush': (235, 130, 120)}
          ).save(path('textures', 'entity', 'nutria_cria.png'))
    # Lia Pardo (capitulo 5): pardo grisaceo, como su apellido, y una bufanda azul que le queda grande
    otter(4, (124, 108, 92), (84, 72, 62), (218, 208, 190),
          {'scarf': ((58, 86, 150), (196, 188, 160)), 'blush': (214, 140, 132)}
          ).save(path('textures', 'entity', 'nutria_pardo.png'))


# ====================================================================== Nerea (MuchachaModel, misma tabla de UV)

def nerea(kiss=False):
    """kiss=True: la misma piel con los ojos cerrados (pestanas en arco) y mas rubor, para el beso del capitulo 3."""
    P = Painter(77)
    skin, skin_d, skin_l = (232, 196, 172), (206, 164, 140), (244, 214, 194)
    hair, hair_l, hair_d = (24, 22, 28), (62, 60, 74), (12, 11, 14)
    coat, coat_d, coat_l = (178, 40, 42), (126, 26, 30), (208, 70, 62)
    jean, jean_d, jean_l = (48, 64, 102), (34, 46, 76), (78, 98, 140)
    boot, sole = (58, 40, 30), (28, 20, 16)
    O = (0, 0, 0, 0)

    def hair_px(lx, ly, px, py):
        # mechones: vetas verticales y un brillo diagonal
        k = (px * 7 + (py // 3) * 3) % 11
        c = hair_l if k == 0 else hair_d if k in (5, 6) else hair
        if abs(lx - 0.35 - ly * 0.2) < 0.05:
            c = mix(c, hair_l, 0.6)
        return c

    # ---------- cabeza (0,0) 8x8x8: cara en 'front'
    def face(lx, ly, px, py):
        u, v = lx * 8, ly * 8
        if v < 2.2 or (v < 3.0 and (u < 1.2 or u > 6.8)):
            return hair_px(lx, ly, px, py)
        if u < 0.7 or u > 7.3:
            return hair_px(lx, ly, px, py)
        # cejas finas y arqueadas
        for ex in (2.2, 5.8):
            if abs(u - ex) < 1.05 and abs(v - (3.15 + (u - ex) ** 2 * 0.12)) < 0.17:
                return hair_d
        # ojos: blanco, iris castano, pupila, brillo, pestanas (cerrados: parpado y una linea de pestanas en arco)
        for ex in (2.2, 5.8):
            du, dv = u - ex, v - 4.1
            if kiss and abs(du) < 0.9 and -0.45 < dv < 0.45:
                arc = 0.12 - du * du * 0.18
                if abs(dv - arc) < 0.13:
                    return (24, 18, 20)
                return mix(skin_l, skin_d, 0.25) if dv < arc else skin
            if kiss:
                continue
            if abs(du) < 0.85 and -0.45 < dv < 0.4:
                if dv < -0.28:
                    return (20, 16, 18)
                if abs(du) < 0.5:
                    if du < -0.2 and dv < -0.05:
                        return (250, 248, 240)
                    return (40, 26, 20) if abs(du) < 0.22 else (96, 62, 40)
                return (246, 242, 236)
            if abs(du + (0.95 if ex < 4 else -0.95)) < 0.25 and -0.6 < dv < -0.3:
                return (20, 16, 18)
        # nariz: sombra suave
        if 3.75 < u < 4.25 and 4.9 < v < 5.6:
            return skin_d
        # labios
        if 3.25 < u < 4.75 - 0.0 and 6.1 < v < 6.7 and not (v < 6.25 and abs(u - 4) < 0.15):
            return (178, 82, 92) if v < 6.4 else (198, 108, 114)
        # coloretes
        if 5.0 < v < 5.8 and (1.2 < u < 2.4 or 5.6 < u < 6.8):
            return mix(skin, (232, 140, 140), 0.6 if kiss else 0.35)
        return skin_l if v < 3.6 else skin
    side_skin = lambda lx, ly, px, py: hair_px(lx, ly, px, py) if ly < 0.3 or lx > 0.45 else skin
    P.box(0, 0, 8, 8, 8, {'front': face, 'top': hair_px, 'back': hair_px, 'side_a': side_skin, 'side_b': side_skin,
                          'bottom': lambda *_: skin_d}, fur=False)

    # ---------- pelo por encima (32,0), inflado: flequillo y mechones a los lados de la cara
    def bangs(lx, ly, px, py):
        u, v = lx * 8, ly * 8
        edge = 2.4 + 0.5 * math.sin(u * 2.3) + (0.6 if u > 4.5 else 0.0)
        if v < edge or u < 0.9 or u > 7.1 or (v < 6.5 and (u < 1.3 or u > 6.7)):
            return hair_px(lx, ly, px, py) + (255,)
        return O
    P.box(32, 0, 8, 8, 8, {'front': bangs, 'top': hair_px, 'back': hair_px, 'side_a': hair_px, 'side_b': hair_px,
                           'bottom': lambda *_: O}, fur=False)

    # ---------- melena larga (0,16) 8.4 x 17 x 1.6: puntas desiguales abajo
    def mane(lx, ly, px, py):
        if ly > 0.9 and (px * 13 % 7) / 7.0 < (ly - 0.9) * 10:
            return O
        return hair_px(lx, ly, px, py)
    P.box(0, 16, 8.4, 17, 1.6, {'all': mane}, fur=False)

    # ---------- chubasquero
    def coat_px(lx, ly, px, py, shade=1.0):
        c = coat
        if (px + py * 3) % 9 == 0:
            c = mix(coat, coat_l, 0.35)
        if (px * 5 + py) % 13 == 0:
            c = mix(coat, coat_d, 0.35)
        return mul(c, shade)

    def chest_front(lx, ly, px, py):
        u, v = lx * 8, ly * 6
        if abs(u - 4) < 1.25 - v * 0.9 and v < 1.4:      # cuello en V con camiseta crema
            return (232, 224, 206)
        if abs(u - 4) < 0.13:                             # cremallera
            return (220, 210, 190)
        if v < 0.6 and abs(u - 4) < 2.6:                  # capucha doblada en el cuello
            return coat_d
        return coat_px(lx, ly, px, py, 1.0 - 0.08 * ly)
    P.box(20, 16, 8, 6, 4, {'front': chest_front, 'all': lambda lx, ly, px, py: coat_px(lx, ly, px, py, 0.95),
                            'top': lambda *a: coat_px(*a, 0.9)}, fur=False)

    # pecho: 3 capas por lado (mismas UV para los dos). Brillo radial: mas claro en el centro, sombra hacia los bordes y abajo
    def round_k(lx, ly, cy=0.55):
        return 1.12 - 0.5 * ((lx - 0.5) ** 2 + (ly - cy) ** 2) ** 0.5 - 0.12 * ly
    for (u, v, w, h, d) in ((44, 27, 3.4, 3.2, 2.2), (56, 27, 2.6, 2.4, 1.3), (58, 16, 1.6, 1.4, 0.8)):
        P.box(u, v, w, h, d, {'front': lambda lx, ly, px, py: coat_px(lx, ly, px, py, round_k(lx, ly)),
                              'bottom': lambda *a: coat_px(*a, 0.6), 'top': lambda *a: coat_px(*a, 0.95),
                              'all': lambda lx, ly, px, py: coat_px(lx, ly, px, py, 0.88 - 0.15 * ly)}, fur=False)

    def waist_px(lx, ly, px, py):
        if 0.55 < ly < 0.8:                               # cordon ajustado a la cintura
            return mul(coat_d, 0.9)
        if abs(lx - 0.5) < 0.02:
            return (220, 210, 190)
        return coat_px(lx, ly, px, py, 0.9)
    P.box(20, 26, 6, 3, 3, {'all': waist_px}, fur=False)

    # ---------- vaqueros
    def jean_px(lx, ly, px, py, shade=1.0):
        c = mix(jean, jean_l, 0.4) if (px * 3 + py * 7) % 17 == 0 else jean
        return mul(c, shade)

    def hips_px(lx, ly, px, py):
        if ly < 0.24:
            if abs(lx - 0.5) < 0.06 and ly < 0.2:
                return (200, 170, 92)                     # hebilla
            return (64, 42, 30)                           # cinturon
        return jean_px(lx, ly, px, py, 1.0 - 0.1 * ly)
    P.box(20, 33, 9, 3.3, 4.6, {'all': hips_px, 'top': lambda *_: (64, 42, 30)}, fur=False)

    # trasero: 3 capas por nalga (mismas UV para las dos), con el mismo brillo radial que el pecho
    for (u, v, w, h, d) in ((44, 16, 4.2, 3.6, 2.3), (44, 22, 3.4, 2.8, 1.4), (54, 22, 2.2, 1.8, 0.7)):
        P.box(u, v, w, h, d, {'back': lambda lx, ly, px, py: jean_px(lx, ly, px, py, round_k(lx, ly, 0.5) - 0.05),
                              'bottom': lambda *a: jean_px(*a, 0.6),
                              'all': lambda lx, ly, px, py: jean_px(lx, ly, px, py, 0.85 - 0.1 * ly)}, fur=False)

    # ---------- brazos: manga de chubasquero, puno y mano
    def arm_px(lx, ly, px, py):
        if ly > 0.88:
            return skin
        if 0.8 < ly <= 0.88:
            return coat_d
        return coat_px(lx, ly, px, py, 1.0 - 0.1 * ly)
    for u in (0, 12):
        P.box(u, 41, 3, 12, 3, {'all': arm_px, 'top': lambda *a: coat_px(*a, 0.9), 'bottom': lambda *_: skin_d}, fur=False)

    # ---------- piernas: vaqueros y botas
    def leg_px(lx, ly, px, py):
        if ly > 0.94:
            return sole
        if ly > 0.66:
            c = boot if ly > 0.7 else mul(boot, 1.25)
            return mul(c, 0.9) if (px + py) % 5 == 0 else c
        if abs(lx - 0.5) < 0.03:
            return jean_d                                  # costura
        return jean_px(lx, ly, px, py, 1.0 - 0.15 * ly)
    for u in (24, 40):
        P.box(u, 41, 4, 12, 4, {'all': leg_px, 'top': lambda *a: jean_px(*a, 0.8), 'bottom': lambda *_: sole}, fur=False)
    P.img.save(path('textures', 'entity', 'nerea_beso.png' if kiss else 'nerea.png'))


# ====================================================================== Iker (HumanoidModel de vanilla, capa ZOMBIE: piel 64x64)

def iker():
    """El hermano de Nerea: pelo rizado oscuro, barba de dias, chubasquero amarillo de pescador, gorro de lana, botas de agua."""
    P = Painter(91)
    skin, skin_d = (214, 168, 132), (184, 138, 106)
    hair, hair_l = (30, 22, 18), (60, 46, 36)
    oil, oil_d, oil_l = (222, 178, 40), (168, 128, 24), (240, 206, 90)
    wool, wool_d = (40, 56, 86), (28, 38, 60)
    pants, boot = (52, 52, 58), (34, 38, 34)
    O = (0, 0, 0, 0)

    def curls(lx, ly, px, py):
        return hair_l if (px * 5 + py * 3) % 7 == 0 else hair

    def face(lx, ly, px, py):
        u, v = lx * 8, ly * 8
        if v < 1.6 or u < 0.6 or u > 7.4:
            return curls(lx, ly, px, py)
        if abs(v - 3.0) < 0.18 and (1.3 < u < 3.1 or 4.9 < u < 6.7):
            return hair                                             # cejas pobladas
        for ex in (2.2, 5.8):
            if abs(u - ex) < 0.6 and 3.5 < v < 4.3:
                return (36, 30, 26) if abs(u - ex) < 0.3 else (240, 236, 228)
        if 3.7 < u < 4.3 and 4.6 < v < 5.5:
            return skin_d                                           # nariz
        if 3.0 < u < 5.0 and 6.0 < v < 6.4:
            return (150, 84, 76)                                    # boca
        if v > 5.2 and (px + py) % 2 == 0:
            return mix(skin, hair, 0.45)                            # barba de dias
        return skin
    P.box(0, 0, 8, 8, 8, {'front': face, 'all': lambda lx, ly, px, py: curls(lx, ly, px, py) if ly < 0.55 or lx > 0.6 else skin,
                          'top': curls, 'back': curls, 'bottom': lambda *_: skin_d}, fur=False)

    def beanie(lx, ly, px, py):
        if ly > 0.42:
            return O
        c = wool_d if ly > 0.32 else wool                           # vuelta del gorro
        return mul(c, 0.88) if px % 4 == 0 else c
    P.box(32, 0, 8, 8, 8, {'all': lambda lx, ly, px, py: beanie(lx, ly, px, py) + (255,) if beanie(lx, ly, px, py) != O else O,
                           'top': lambda *_: wool + (255,), 'bottom': lambda *_: O}, fur=False)

    def coat(lx, ly, px, py, shade=1.0):
        c = oil_l if (px * 7 + py) % 19 == 0 else oil_d if (px + py * 5) % 23 == 0 else oil
        return mul(c, shade)

    def body_front(lx, ly, px, py):
        if abs(lx - 0.5) < 0.04:
            return (90, 70, 20)                                     # botones a presion
        if ly < 0.12 and abs(lx - 0.5) < 0.3:
            return (230, 224, 210)                                  # jersey de cuello alto
        if 0.55 < ly < 0.62:
            return oil_d
        return coat(lx, ly, px, py, 1.0 - 0.12 * ly)
    P.box(16, 16, 8, 12, 4, {'front': body_front, 'all': lambda *a: coat(*a, 0.92)}, fur=False)

    def arm(lx, ly, px, py):
        if ly > 0.85:
            return skin
        return coat(lx, ly, px, py, 1.0 - 0.1 * ly)
    P.box(40, 16, 4, 12, 4, {'all': arm, 'top': lambda *a: coat(*a, 0.9), 'bottom': lambda *_: skin_d}, fur=False)

    def leg(lx, ly, px, py):
        if ly > 0.92:
            return (20, 22, 20)
        if ly > 0.55:
            return mul(boot, 1.15) if ly < 0.6 else boot            # botas de agua
        return mul(pants, 1.0 - 0.15 * ly)
    P.box(0, 16, 4, 12, 4, {'all': leg, 'top': lambda *_: pants, 'bottom': lambda *_: (20, 22, 20)}, fur=False)
    P.img.save(path('textures', 'entity', 'iker.png'))


# ====================================================================== Anselmo (AnselmoModel, misma tabla de UV)

def anselmo():
    """El farero: piel curtida con arrugas, barba y bigote blancos, gorra de patron con ancla, chaqueton azul marino
    con botones de laton, jersey de cuello alto crema, pantalon de pana gris, botas de agua negras, pipa y farol."""
    P = Painter(131)
    skin, skin_d, skin_l = (198, 150, 120), (166, 118, 92), (214, 170, 140)
    beard, beard_d, beard_l = (222, 220, 214), (176, 172, 166), (244, 242, 238)
    navy, navy_d, navy_l = (34, 42, 66), (22, 28, 46), (54, 64, 94)
    brass = (196, 156, 72)
    cream = (226, 214, 188)
    cord, cord_d = (88, 86, 84), (64, 62, 60)
    boot, sole = (28, 28, 30), (14, 14, 16)
    O = (0, 0, 0, 0)

    def wool(lx, ly, px, py, base=navy, shade=1.0):
        c = base
        if (px * 3 + py * 7) % 11 == 0:
            c = mix(base, navy_l, 0.5)
        elif (px + py * 5) % 13 == 0:
            c = mix(base, navy_d, 0.6)
        return mul(c, shade)

    def strands(lx, ly, px, py, shade=1.0):
        k = (px * 5 + (py // 4) * 3) % 9
        c = beard_l if k == 0 else beard_d if k in (4, 5) else beard
        return mul(c, shade)

    # ---------- cabeza: cara curtida, cejas blancas pobladas, ojos pequenos y claros, arrugas, orejas grandes
    def face(lx, ly, px, py):
        u, v = lx * 8, ly * 8
        if v < 1.0:
            return mul(navy, 0.8)                                       # sombra de la gorra
        for ex in (2.2, 5.8):
            if abs(u - ex) < 1.2 and abs(v - (3.0 - (u - ex) * 0.12 * (1 if ex < 4 else -1))) < 0.32:
                return strands(lx, ly, px, py)                          # cejas
            du, dv = u - ex, v - 4.0
            if abs(du) < 0.65 and abs(dv) < 0.32:
                if abs(du) < 0.25:
                    return (60, 96, 120) if abs(du) > 0.1 or dv > 0 else (20, 24, 28)
                return (232, 228, 218)
            if abs(du) < 0.9 and 0.4 < dv < 0.55:
                return skin_d                                           # ojeras
            if abs(du + (1.1 if ex < 4 else -1.1)) < 0.35 and abs(dv) < 0.4 and (px + py) % 2 == 0:
                return skin_d                                           # patas de gallo
        if 1.4 < v < 2.2 and (px * 3 + py) % 5 == 0:
            return skin_d                                               # arrugas de la frente
        if v > 5.0:
            return strands(lx, ly, px, py)                              # la barba empieza en las mejillas
        if 3.4 < v < 5.0 and (u < 1.6 or u > 6.4):
            return mix(skin, (210, 120, 110), 0.25)                     # mejillas rojas del viento
        return skin_l if v < 2.4 else skin

    def side(lx, ly, px, py):
        u, v = lx * 8, ly * 8
        if v < 1.0:
            return mul(navy, 0.8)
        if 3.0 < v < 5.4 and 3.0 < u < 4.6:
            return skin_d if (px + py) % 3 == 0 else mix(skin, skin_d, 0.4)   # oreja
        if v > 5.0 and u < 3.0:
            return strands(lx, ly, px, py)
        if v < 3.0 or u > 5.0:
            return strands(lx, ly, px, py, 0.9)                         # pelo blanco por los lados y la nuca
        return skin
    P.box(0, 0, 8, 8, 8, {'front': face, 'side_a': side, 'side_b': side, 'back': lambda *a: strands(*a, 0.9),
                          'top': lambda *_: navy, 'bottom': lambda *a: strands(*a, 0.85)}, fur=False)

    # ---------- gorra de patron con cinta y ancla bordada
    def cap(lx, ly, px, py):
        if ly > 0.62:
            return mul(navy_d, 0.9)                                     # cinta
        return wool(lx, ly, px, py, navy, 1.0 - 0.1 * ly)

    def cap_front(lx, ly, px, py):
        u, v = lx * 8, ly * 2
        if abs(u - 4) < 0.18 and 0.2 < v < 1.4 or abs(v - 1.2) < 0.14 and abs(u - 4) < 0.7 or abs(v - 0.45) < 0.12 and abs(u - 4) < 0.45:
            return brass                                                # ancla
        return cap(lx, ly, px, py)
    P.box(32, 0, 8, 2, 8, {'front': cap_front, 'all': cap, 'top': lambda *a: wool(*a), 'bottom': lambda *_: navy_d}, fur=False)
    P.box(32, 10, 6, 0.5, 3, {'all': lambda *_: (18, 18, 22), 'top': lambda lx, ly, *_: mix((30, 30, 34), (60, 60, 66), ly)}, fur=False)

    # ---------- bigote, barba, nariz
    P.box(50, 10, 6, 1.2, 1, {'all': lambda *a: strands(*a), 'bottom': lambda *a: strands(*a, 0.8)}, fur=False)

    def beard_px(lx, ly, px, py):
        if ly > 0.88 and (px * 7 % 5) / 5.0 < (ly - 0.88) * 8:
            return O                                                    # puntas desiguales
        return strands(lx, ly, px, py, 1.0 - 0.15 * ly)
    P.box(0, 16, 7, 6, 3, {'front': beard_px, 'all': lambda *a: strands(*a, 0.9), 'top': lambda *a: strands(*a, 0.95)}, fur=False)
    P.box(52, 43, 1.4, 2, 1, {'all': lambda lx, ly, *_: mix(skin, (200, 110, 100), 0.35 + 0.3 * ly)}, fur=False)

    # ---------- pipa de brezo y farol
    P.box(34, 43, 1, 1, 3, {'all': lambda *_: (52, 34, 24)}, fur=False)
    P.box(44, 43, 1.4, 1.6, 1.4, {'all': lambda lx, ly, *_: (82, 50, 32) if ly > 0.2 else (40, 28, 22), 'top': lambda *_: (30, 20, 16)}, fur=False)

    def lantern(lx, ly, px, py):
        if ly < 0.18 or ly > 0.86 or lx < 0.15 or lx > 0.85:
            return (46, 42, 38)                                         # armazon de hierro
        k = 1.0 - abs(lx - 0.5) * 0.8
        return mix((255, 176, 70), (255, 236, 170), k * (1.0 - abs(ly - 0.52) * 1.4))
    P.box(20, 43, 3, 4, 3, {'all': lantern, 'top': lambda *_: (46, 42, 38), 'bottom': lambda *_: (46, 42, 38)}, fur=False)

    # ---------- chaqueton marinero cruzado con dos filas de botones
    def coat_front(lx, ly, px, py):
        u, v = lx * 8.4, ly * 12
        if v < 1.6 and abs(u - 4.2) < 2.0:
            return cream if (px + py) % 3 else mul(cream, 0.9)          # cuello alto del jersey
        if v < 3.2 and abs(u - 4.2) > 1.9 and abs(u - 4.2) < 3.3:
            return mul(navy, 1.25)                                      # solapas
        for bx in (2.7, 5.7):
            for by in (4.0, 6.5, 9.0):
                if (u - bx) ** 2 + (v - by) ** 2 < 0.22:
                    return brass if (u - bx) < 0 else mul(brass, 0.8)
        if abs(u - 5.0) < 0.1 and v > 2.5:
            return navy_d                                               # cruce del chaqueton
        if 8.6 < v < 9.4 and (u < 2.0 or u > 6.4):
            return navy_d                                               # bolsillos
        return wool(lx, ly, px, py, navy, 1.0 - 0.1 * ly)
    P.box(16, 25, 8.4, 12, 4.4, {'front': coat_front, 'all': lambda lx, ly, px, py: wool(lx, ly, px, py, navy, 0.92 - 0.08 * ly),
                                 'top': lambda *_: cream, 'bottom': lambda *_: navy_d}, fur=False)

    def arm(lx, ly, px, py):
        if ly > 0.86:
            return skin if (px + py) % 4 else skin_d                   # mano nudosa
        if ly > 0.76:
            return brass if abs(lx - 0.5) < 0.06 else mul(navy, 0.8)   # puno con boton
        return wool(lx, ly, px, py, navy, 1.0 - 0.1 * ly)
    P.box(42, 25, 4, 12, 4, {'all': arm, 'top': lambda *a: wool(*a), 'bottom': lambda *_: skin_d}, fur=False)

    def leg(lx, ly, px, py):
        if ly > 0.93:
            return sole
        if ly > 0.6:
            c = mul(boot, 1.35) if ly < 0.64 else boot                  # botas de agua con vuelta
            return mul(c, 1.25) if abs(lx - 0.3) < 0.05 else c          # brillo de goma
        if ly < 0.2:
            return wool(lx, ly, px, py, navy, 0.85)                     # el faldon del chaqueton
        return cord_d if px % 3 == 0 else mul(cord, 1.0 - 0.15 * ly)    # pana
    P.box(0, 41, 4, 12, 4, {'all': leg, 'top': lambda *_: navy_d, 'bottom': lambda *_: sole}, fur=False)
    P.img.save(path('textures', 'entity', 'anselmo.png'))


# ====================================================================== bloques

def tex16(fn, name, folder='block', size=16):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = img.load()
    rng = random.Random(name)
    for y in range(size):
        for x in range(size):
            c = fn(x, y, rng)
            if c is not None:
                px[x, y] = c if len(c) == 4 else c + (255,)
    img.save(path('textures', folder, name + '.png'))


IRON = (48, 47, 52)


def iron(x, y, rng):
    c = mul(IRON, 0.9 + rng.random() * 0.2)
    if (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        return (96, 94, 100)
    if (x, y) in ((2, 2), (15, 2), (2, 15), (15, 15)):
        return (26, 25, 28)
    if x == 0 or y == 0:
        return mul(c, 1.25)
    if x == 15 or y == 15:
        return mul(c, 0.75)
    return c


def front(lit):
    def fn(x, y, rng):
        c = iron(x, y, rng)
        # marco de la portezuela
        if 4 <= x <= 11 and 4 <= y <= 11:
            if x in (4, 11) or y in (4, 11):
                return (78, 76, 82) if (x + y) % 2 else (68, 66, 72)
            if 5 <= x <= 10 and 5 <= y <= 9:
                if x in (6, 9) and not lit:
                    return (58, 56, 60)
                if x in (6, 9):
                    return (70, 40, 26)
                if lit:
                    t = (y - 5) / 4.0
                    flick = rng.random() * 0.25
                    c = mix((236, 86, 28), (255, 214, 96), min(1, t + flick))
                    if y == 5 and rng.random() < 0.5:
                        c = (150, 50, 20)
                    return c
                return (26, 20, 18) if rng.random() < 0.85 else (40, 30, 26)
            if y == 10 and 5 <= x <= 10:
                return (40, 38, 44)
            return mul(IRON, 1.1)
        if x == 11 and y == 7 or x == 12 and y == 7:
            return (205, 162, 64)
        # rejilla de ceniza abajo
        if y == 12 and 5 <= x <= 10 and x % 2 == 1:
            return (18, 16, 18)
        return c
    return fn


def top(x, y, rng):
    c = iron(x, y, rng)
    for cx, cy, r in ((6, 8, 3.2), (11, 8, 2.2)):
        d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
        if abs(d - r) < 0.6:
            return (86, 84, 90)
        if d < r - 0.6:
            return mul(IRON, 0.8 + rng.random() * 0.1)
    return c


def copper(x, y, rng):
    base = (184, 107, 58)
    if y % 16 < 3:
        return mix(base, (240, 170, 110), 0.6)
    if y % 16 > 12:
        return mul(base, 0.65)
    return mul(base, 0.9 + rng.random() * 0.15)


def pipe(x, y, rng):
    c = mul(IRON, 0.9 + rng.random() * 0.15)
    if x % 16 == 7:
        c = mul(c, 1.45)
    if x % 16 in (6, 9):
        c = mul(c, 0.8)
    if y in (7, 8):
        c = mul(c, 1.25) if y == 7 else mul(c, 0.7)
    return c


def velvet(x, y, rng):
    base = (150, 42, 38)
    c = mul(base, 0.92 + rng.random() * 0.12)
    if (x + y) % 8 == 0 or (x - y) % 8 == 0:
        c = mul(base, 0.72)
    if (x % 8 == 0 and y % 8 == 4) or (x % 8 == 4 and y % 8 == 0):
        c = (214, 160, 80)
    return c


def patchwork(x, y, rng):
    cols = [(205, 160, 60), (120, 150, 100), (222, 206, 172), (170, 82, 52)]
    q = (x // 8) + 2 * (y // 8)
    c = cols[q]
    if x % 8 in (0, 7) or y % 8 in (0, 7):
        if (x + y) % 2 == 0:
            return mul(c, 0.7)
    if (x + (y // 2)) % 3 == 0:
        c = mul(c, 0.9)
    return mul(c, 0.95 + rng.random() * 0.08)


def soup(x, y, rng):
    # cuenco de madera con sopa cremosa, una almeja y perejil
    if 3 <= x <= 12 and 9 <= y <= 13:
        w = 5 - (y - 9) * 0.55
        if abs(x + 0.5 - 8) < w + 0.5:
            c = (120, 74, 40) if y > 9 else (150, 96, 54)
            if y == 13:
                c = (90, 54, 30)
            return mul(c, 0.92 + rng.random() * 0.12)
    if 3 <= x <= 12 and 7 <= y <= 8:
        if abs(x + 0.5 - 8) < 5:
            if (x, y) in ((6, 7), (10, 8)):
                return (80, 140, 60)
            if 8 <= x <= 10 and y == 7:
                return (230, 205, 196)
            return mul((238, 216, 168), 0.94 + rng.random() * 0.08)
    if 8 <= x <= 10 and y == 6:
        return (214, 190, 182)
    if y in (2, 4) and x in (6, 9) or y == 3 and x in (7, 10):
        return (250, 250, 250, 150)
    return None


def door_planks(x, y, rng):
    plank = x // 4
    c = mul((124, 90, 54), [1.0, 0.9, 1.07, 0.94][plank] * (0.93 + rng.random() * 0.1))
    if x % 4 == 3:
        c = mul(c, 0.7)
    if rng.random() < 0.04:
        c = mul(c, 0.8)
    return c


def window(x, y, rng):
    d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
    if d > 7.5:
        return None
    if d > 6.2 or x in (7, 8) or y in (7, 8):
        return (70, 48, 28)
    c = mix((255, 214, 120), (236, 140, 60), d / 6.2)
    return (255, 236, 170) if math.hypot(x + 0.5 - 5.5, y + 0.5 - 5.5) < 1.5 else c


def radio_front(x, y, rng):
    wood = mul((74, 46, 30), 0.92 + rng.random() * 0.12)
    if x in (0, 15) or y in (0, 15):
        return mul(wood, 0.75)
    if 1 <= x <= 8 and 2 <= y <= 13:            # rejilla de tela del altavoz
        c = (156, 124, 82) if (x + y) % 2 else (128, 100, 64)
        return mul(c, 0.8) if y % 3 == 0 else c
    if 10 <= x <= 14 and 3 <= y <= 7:           # dial iluminado con marcas y aguja roja
        if x == 12 and 4 <= y <= 7:
            return (190, 30, 24)
        if y == 4 and x % 2 == 0:
            return (120, 70, 30)
        return mix((255, 214, 120), (226, 150, 60), (y - 3) / 4)
    if 10 <= x <= 14 and 9 <= y <= 13:          # placa de laton con el nombre
        return (176, 142, 70) if y in (9, 13) or x in (10, 14) else (60, 40, 26)
    return wood



# ---------------------------------------------------------------------- fuego, brasas, resplandor (animadas)

def anim(fn, name, size=16, frames=1, frametime=2, interpolate=False):
    """Textura animada: tira vertical de 'frames' cuadros + su .mcmeta. fn(x, y, k, rng) -> color o None."""
    img = Image.new('RGBA', (size, size * frames), (0, 0, 0, 0))
    px = img.load()
    for k in range(frames):
        rng = random.Random('%s%d' % (name, k))
        for y in range(size):
            for x in range(size):
                c = fn(x, y, k, rng)
                if c is not None:
                    px[x, y + k * size] = c if len(c) == 4 else c + (255,)
    f = path('textures', 'block', name + '.png')
    img.save(f)
    if frames > 1:
        with open(f + '.mcmeta', 'w', encoding='utf-8') as fh:
            json.dump({'animation': {'frametime': frametime, 'interpolate': interpolate}}, fh)


def flame(x, y, k, rng):
    h = (15.5 - y) / 16.0                      # 0 abajo, 1 arriba
    best = 0.0
    for i, (ph, cx0, wmax) in enumerate(((0.0, 8.0, 6.5), (2.1, 5.2, 3.6), (4.2, 10.8, 3.8))):
        cx = cx0 + 1.3 * math.sin(k * 0.79 + h * 3.1 + ph)
        top = 0.95 - 0.25 * (i > 0) + 0.08 * math.sin(k * 1.31 + ph)
        if h > top:
            continue
        w = wmax * (1.0 - h / top) ** 0.75 * (0.85 + 0.15 * math.sin(k * 1.7 + h * 6 + ph))
        if w > 0:
            best = max(best, 1.0 - abs(x + 0.5 - cx) / w)
    if best <= 0:
        return None
    if best > 0.62 and h < 0.5:
        return (255, 246, 200)
    if best > 0.38:
        return mix((255, 206, 90), (255, 150, 40), h)
    return mix((246, 112, 30), (190, 50, 20), h)


def glow(alpha, warm):
    def fn(x, y, k, rng):
        d = math.hypot(x + 0.5 - 16, y + 0.5 - 16) / 16.0
        if d >= 1:
            return (0, 0, 0, 0)
        f = 0.8 + 0.2 * math.sin(k * 2.3) * math.cos(k * 1.1)
        a = int(alpha * f * (1 - d) ** 2.2)
        return mix(warm, (255, 214, 140), (1 - d) ** 4) + (a,)
    return fn


def pool(alpha, cy):
    def fn(x, y, k, rng):
        d = math.hypot((x + 0.5 - 16) / 16.0, (y + 0.5 - cy * 32) / (16.0 if cy == 0.5 else 22.0))
        return (255, 160, 70, int(alpha * max(0.0, 1 - d) ** 2)) if d < 1 else (0, 0, 0, 0)
    return fn


def embers(x, y, k, rng):
    r0 = random.Random(x * 31 + y * 7)
    n = r0.random()
    if n > 0.55:
        t = 0.5 + 0.5 * math.sin(k * 1.5708 + n * 40)
        return mix((150, 40, 18), (255, 176, 70), t * (n - 0.55) / 0.45 + 0.2)
    return mix((38, 30, 28), (92, 86, 80), r0.random() * 0.6)


def charred_log(x, y, rng):
    c = (64, 44, 32) if y % 4 else (40, 28, 22)
    if rng.random() < 0.18:
        c = (24, 20, 18)
    if y >= 12 and rng.random() < 0.3:
        c = (214, 96, 34)                       # grietas con brasa por debajo
    return mul(c, 0.9 + rng.random() * 0.2)


def log_end(x, y, rng):
    d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
    if d > 7.2:
        return (34, 26, 20)
    if d > 6.2:
        return (58, 40, 28)
    c = (156, 112, 70) if int(d) % 2 == 0 else (126, 88, 54)
    return mix(c, (40, 30, 24), max(0.0, (d - 4) / 3) * 0.7)


def lamp_glass(x, y, rng):
    if x == 4 and 2 < y < 13:
        return (255, 250, 235, 170)
    if x in (0, 15):
        return (255, 214, 150, 140)
    return (255, 214, 150, 55)


def faro_lens(x, y, rng):
    """Lente de Fresnel: anillos de prisma horizontales, ambar claro, con un brillo vertical en el centro."""
    ring = y % 3
    c = (255, 236, 170) if ring == 0 else (250, 210, 120) if ring == 1 else (214, 160, 70)
    if 6 <= x <= 9:
        c = mix(c, (255, 252, 236), 0.6)
    return c + (215,)


def fire_textures():
    anim(flame, 'llama', 16, 16, 2)
    anim(glow(130, (255, 138, 40)), 'resplandor', 32, 8, 3, True)
    anim(glow(100, (255, 170, 70)), 'resplandor_lampara', 32, 8, 4, True)
    anim(pool(90, 0.78), 'charco', 32)
    anim(pool(70, 0.5), 'charco_lampara', 32)
    anim(embers, 'brasas', 16, 4, 6, True)
    tex16(charred_log, 'lena')
    tex16(log_end, 'lena_corte')
    tex16(lamp_glass, 'vidrio_lampara')
    tex16(faro_lens, 'lente_faro')


def blocks():
    tex16(door_planks, 'puerta_tablas')
    tex16(window, 'ventanuco')
    tex16(radio_front, 'radio_frente')
    fire_textures()
    tex16(iron, 'estufa_hierro')
    tex16(front(False), 'estufa_frente')
    tex16(front(True), 'estufa_frente_on')
    tex16(top, 'estufa_arriba')
    tex16(copper, 'cobre')
    tex16(pipe, 'tubo_estufa')
    tex16(velvet, 'tela_sillon')
    tex16(patchwork, 'tela_cojin')
    tex16(soup, 'sopa_almejas', folder='item')


# ====================================================================== modelos

def el(frm, to, tex, faces_tex=None, cull=None):
    faces_tex = faces_tex or {}
    f = {}
    for d in ('north', 'south', 'east', 'west', 'up', 'down'):
        t = faces_tex.get(d, tex)
        if t is None:
            continue
        face = {'texture': t}
        if cull and d in cull:
            face['cullface'] = d
        f[d] = face
    return {'from': frm, 'to': to, 'faces': f}


def round_door_models():
    """Puerta circular de verdad. El modelo vive en el bloque de abajo-centro y dibuja la fachada entera de 3x2 bloques
    (x -16..32, y 0..32, plano norte): tierra, un aro de madera oscura y una hoja redonda de ~1,45 bloques de diametro.
    El techo invisible (FachadaBlock) esta a 1,5 bloques, justo donde acaba el circulo: hay que agacharse."""
    CX, CY, R, RO = 8.0, 12.5, 11.5, 13.5   # centro, radio del hueco/hoja y radio exterior del aro (px)
    tex = {'particle': 'madriguera:block/puerta_tablas', 'hoja': 'madriguera:block/puerta_tablas',
           'marco': 'minecraft:block/stripped_dark_oak_log', 'tierra': 'minecraft:block/rooted_dirt',
           'laton': 'madriguera:block/cobre', 'hierro': 'madriguera:block/estufa_hierro', 'luz': 'madriguera:block/ventanuco'}

    def half(y, r):
        v = r * r - (y - CY) ** 2
        return round(math.sqrt(v) * 2) / 2 if v > 0 else 0.0   # a medio pixel: menos elementos

    def cuts(a, b):
        """Parte [a,b] en los multiplos de 16 (cada trozo cae en un solo bloque, asi las UV no se salen)."""
        out, x = [], a
        while x < b:
            nxt = min(b, (math.floor(x / 16) + 1) * 16)
            out.append((x, nxt))
            x = nxt
        return out

    def box(e, frm, to, t, only=None):
        for x0, x1 in cuts(frm[0], to[0]):
            for y0, y1 in cuts(frm[1], to[1]):
                for z0, z1 in cuts(frm[2], to[2]):
                    tx, ty, tz = (math.floor(v / 16) * 16 for v in (x0, y0, z0))
                    lx0, lx1, ly0, ly1, lz0, lz1 = x0 - tx, x1 - tx, y0 - ty, y1 - ty, z0 - tz, z1 - tz
                    uv = {'north': [lx0, 16 - ly1, lx1, 16 - ly0], 'south': [lx0, 16 - ly1, lx1, 16 - ly0],
                          'east': [lz0, 16 - ly1, lz1, 16 - ly0], 'west': [lz0, 16 - ly1, lz1, 16 - ly0],
                          'up': [lx0, lz0, lx1, lz1], 'down': [lx0, lz0, lx1, lz1]}
                    faces = {d: {'texture': t, 'uv': [round(v, 3) for v in u]} for d, u in uv.items() if only is None or d in only}
                    e.append({'from': [round(x0, 3), round(y0, 3), round(z0, 3)], 'to': [round(x1, 3), round(y1, 3), round(z1, 3)], 'faces': faces})

    def rows():
        """[y0, y1, mitad_hueco, mitad_aro] fusionando filas iguales, sin cruzar y=16."""
        out = []
        for y in range(32):
            h, o = half(y + 0.5, R), half(y + 0.5, RO)
            if out and out[-1][1] != 16 and out[-1][2] == h and out[-1][3] == o:
                out[-1][1] = y + 1
            else:
                out.append([y, y + 1, h, o])
        return out

    def model(open_):
        e = []
        for y0, y1, h, o in rows():
            if o <= 0:
                box(e, [-16, y0, 0], [32, y1, 16], '#tierra')
                continue
            box(e, [-16, y0, 0], [CX - o, y1, 16], '#tierra')
            box(e, [CX + o, y0, 0], [32, y1, 16], '#tierra')
            if h <= 0:
                box(e, [CX - o, y0, 0], [CX + o, y1, 16], '#marco')
                continue
            box(e, [CX - o, y0, 0], [CX - h, y1, 16], '#marco')
            box(e, [CX + h, y0, 0], [CX + o, y1, 16], '#marco')
            if open_:   # la hoja gira sobre su bisagra izquierda y queda de canto
                box(e, [CX - R, y0, 9 + (R - h)], [CX - R + 2, y1, 9 + (R + h)], '#hoja')
            else:
                box(e, [CX - h, y0, 7], [CX + h, y1, 9], '#hoja')
        if not open_:
            for y in (6, 19):   # flejes de hierro a lo ancho
                w = half(y + 0.5, R) - 1
                box(e, [CX - w, y, 6.8], [CX + w, y + 1, 9.2], '#hierro')
            box(e, [CX - 3, 9, 6.85], [CX + 3, 15, 9.15], '#luz', only=('north', 'south'))   # ventanuco redondo
            box(e, [CX + 6, 9.5, 6], [CX + 8, 11.5, 10], '#laton')                          # pomo de laton
        return {'parent': 'block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
                'textures': tex, 'elements': e}

    for open_ in (False, True):
        wjson(model(open_), 'models', 'block', 'puerta_redonda%s.json' % ('_open' if open_ else ''))
    v = {}
    for f, y in {'north': 0, 'east': 90, 'south': 180, 'west': 270}.items():
        for op in ('false', 'true'):
            m = {'model': 'madriguera:block/puerta_redonda%s' % ('_open' if op == 'true' else '')}
            if y:
                m['y'] = y
            v['facing=%s,open=%s' % (f, op)] = m
    wjson({'variants': v}, 'blockstates', 'puerta_redonda.json')
    # la fachada es invisible; el modelo solo da las particulas
    wjson({'textures': {'particle': 'minecraft:block/rooted_dirt'}}, 'models', 'block', 'puerta_fachada.json')
    wjson({'variants': {'techo=false': {'model': 'madriguera:block/puerta_fachada'},
                        'techo=true': {'model': 'madriguera:block/puerta_fachada'}}}, 'blockstates', 'puerta_fachada.json')
    # autocomprobacion: todo dentro de -16..32 y ninguna UV fuera de 0..16
    for open_ in (False, True):
        for el_ in model(open_)['elements']:
            assert all(-16 <= c <= 32 for c in el_['from'] + el_['to']), el_
            assert all(0 <= c <= 16 for f in el_['faces'].values() for c in f['uv']), el_


def models():
    def estufa(lit):
        hi = '#hierro'
        e = []
        for x0, z0 in ((2, 3), (12, 3), (2, 11), (12, 11)):
            e.append(el([x0, 0, z0], [x0 + 2, 3, z0 + 2], hi))
        e.append(el([1, 3, 2], [15, 4, 14], hi))
        e.append(el([2, 4, 3], [14, 13, 13], hi, {'north': '#frente'}))
        e.append(el([1, 13, 2], [15, 14, 14], hi))
        e.append(el([2, 14, 3], [14, 15, 13], hi, {'up': '#arriba'}))
        e.append(el([6, 15, 6], [10, 16, 10], hi))
        e.append(el([11, 7.5, 2.4], [12.5, 8.5, 3], '#cobre'))
        e.append(el([5, 4.5, 2.5], [11, 5.5, 3], hi))
        # tetera de cobre
        e.append(el([2.5, 15, 9], [5.5, 17.5, 12], '#cobre'))
        e.append(el([3.5, 17.5, 10], [4.5, 18, 11], hi))
        e.append(el([5.5, 15.8, 10], [7, 16.6, 11], '#cobre'))
        return {'parent': 'block/block',
                'textures': {'particle': 'madriguera:block/estufa_hierro', 'hierro': 'madriguera:block/estufa_hierro',
                             'frente': 'madriguera:block/estufa_frente' + ('_on' if lit else ''),
                             'arriba': 'madriguera:block/estufa_arriba', 'cobre': 'madriguera:block/cobre'},
                'elements': e}
    wjson(estufa(False), 'models', 'block', 'estufa.json')
    wjson(estufa(True), 'models', 'block', 'estufa_lit.json')

    wjson({'parent': 'block/block',
           'textures': {'particle': 'madriguera:block/tubo_estufa', 't': 'madriguera:block/tubo_estufa'},
           'elements': [el([6, 0, 6], [10, 16, 10], '#t', cull={'up', 'down'}),
                        el([5.5, 7, 5.5], [10.5, 8.5, 10.5], '#t'),
                        el([10, 11, 7.5], [12, 12, 8.5], '#t')]}, 'models', 'block', 'tubo_estufa.json')

    legs = [el([x, 0, z], [x + 2, 2, z + 2], '#madera') for x, z in ((1.5, 1.5), (12.5, 1.5), (1.5, 12.5), (12.5, 12.5))]
    wjson({'parent': 'block/block',
           'textures': {'particle': 'madriguera:block/tela_sillon', 'tela': 'madriguera:block/tela_sillon',
                        'cojin': 'madriguera:block/tela_cojin', 'madera': 'minecraft:block/dark_oak_planks'},
           'elements': legs + [
               el([1, 2, 1], [15, 5, 15], '#tela'),
               el([3, 5, 1.5], [13, 7.5, 13], '#cojin'),
               el([1, 5, 13], [15, 14, 15.5], '#tela'),
               el([1.5, 14, 12.5], [14.5, 15.5, 15.5], '#tela'),
               el([3, 7.5, 11.5], [13, 13.5, 13], '#cojin'),
               el([1, 5, 1], [3, 10, 13], '#tela'),
               el([13, 5, 1], [15, 10, 13], '#tela'),
               el([0.5, 10, 0.5], [3.5, 11.5, 13], '#tela'),
               el([12.5, 10, 0.5], [15.5, 11.5, 13], '#tela')]}, 'models', 'block', 'sillon.json')

    wjson({'parent': 'block/block',
           'textures': {'particle': 'minecraft:block/stripped_spruce_log', 'lado': 'minecraft:block/stripped_spruce_log',
                        'tapa': 'minecraft:block/stripped_spruce_log_top', 'cojin': 'madriguera:block/tela_cojin'},
           'elements': [
               el([4, 0, 4], [12, 8, 12], '#lado', {'up': '#tapa', 'down': '#tapa'}),
               el([3, 0, 6], [4, 2, 10], '#lado'), el([12, 0, 6], [13, 2, 10], '#lado'),
               el([6, 0, 3], [10, 2, 4], '#lado'), el([6, 0, 12], [10, 2, 13], '#lado'),
               el([4.5, 8, 4.5], [11.5, 9, 11.5], '#cojin')]}, 'models', 'block', 'taburete.json')

    wjson({'parent': 'block/block',
           'textures': {'particle': 'minecraft:block/spruce_planks', 'tablero': 'minecraft:block/spruce_planks',
                        'pata': 'minecraft:block/stripped_spruce_log', 'mantel': 'minecraft:block/red_wool'},
           'elements': [
               el([1, 14, 3], [15, 16, 13], '#tablero'), el([3, 14, 1], [13, 16, 15], '#tablero'),
               el([2, 14, 2], [14, 16, 14], '#tablero'),
               el([6, 2, 6], [10, 14, 10], '#pata'),
               el([2, 0, 7], [14, 2, 9], '#pata'), el([7, 0, 2], [9, 2, 14], '#pata'),
               el([2, 16, 6], [14, 16.3, 10], '#mantel')]}, 'models', 'block', 'mesa.json')

    round_door_models()

    # radio de valvulas: caja de nogal, frente con rejilla y dial, dos botones y antena
    radio = {'parent': 'block/block',
             'textures': {'particle': 'minecraft:block/dark_oak_planks', 'caja': 'minecraft:block/dark_oak_planks',
                          'frente': 'madriguera:block/radio_frente', 'laton': 'madriguera:block/cobre', 'hierro': 'madriguera:block/estufa_hierro'},
             'elements': [
                 el([2, 0, 5], [14, 8, 11], '#caja', {'north': '#frente'}),
                 el([3, 8, 5.5], [13, 9, 10.5], '#caja'),
                 el([4, 0.6, 4.4], [5.4, 2, 5], '#laton'), el([10.6, 0.6, 4.4], [12, 2, 5], '#laton'),
                 el([11.6, 9, 7.6], [12.1, 15.5, 8.1], '#hierro'),
                 el([11.4, 15.5, 7.4], [12.3, 16, 8.3], '#laton')]}
    radio['elements'][0]['faces']['north']['uv'] = [0, 0, 16, 16]
    wjson(radio, 'models', 'block', 'radio.json')


    # ---- fogata propia y lampara de aceite: emiten su propio resplandor (forge_data = luz plena en esas caras)
    LIT = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}

    def glowing(e, faces_=None):
        for n, f in e['faces'].items():
            if faces_ is None or n in faces_:
                f['forge_data'] = dict(LIT)
                f.setdefault('uv', [0, 0, 16, 16])
        return e

    def plane_z(frm, to, tex, angle=0, origin=(8, 8, 8)):
        e = el(frm, to, tex, {d: None for d in ('east', 'west', 'up', 'down')})
        if angle:
            e['rotation'] = {'origin': list(origin), 'axis': 'y', 'angle': angle, 'rescale': False}
        return glowing(e)

    def floor(frm, to, tex):
        return glowing(el(frm, to, tex, {d: None for d in ('north', 'south', 'east', 'west', 'down')}))

    def log_(frm, to, rot=None):
        e = el(frm, to, '#lena', {'east': '#corte', 'west': '#corte'})
        for n in ('east', 'west'):
            e['faces'][n]['uv'] = [0, 0, 16, 16]
        if rot:
            e['rotation'] = rot
        return e

    fog = [glowing(el([1, 0, 2], [15, 1.2, 14], '#brasas'), ('up', 'north'))]
    for x0 in (2.5, 12.5):                       # morillos de hierro con pomo de laton
        fog += [el([x0, 1, 3], [x0 + 1, 2.4, 13], '#hierro'), el([x0 - 0.2, 1, 2], [x0 + 1.2, 6, 3.4], '#hierro'),
                el([x0 - 0.4, 6, 1.8], [x0 + 1.4, 7, 3.6], '#laton')]
    fog += [log_([2, 2.4, 5], [14, 5.4, 8]), log_([2, 2.4, 9], [14, 5.4, 12]),
            log_([3, 5.4, 6.5], [13, 8.4, 9.5], {'origin': [8, 7, 8], 'axis': 'y', 'angle': 22.5, 'rescale': False})]
    fog += [plane_z([1.5, 2, 8], [14.5, 16, 8], '#llama', 45), plane_z([1.5, 2, 8], [14.5, 16, 8], '#llama', -45),
            plane_z([3, 2.5, 5.2], [13, 13.5, 5.2], '#llama')]
    fog += [plane_z([-14, 0, -1], [30, 28, -1], '#resplandor'),
            plane_z([-6, 0, 8], [22, 26, 8], '#resplandor', 45), plane_z([-6, 0, 8], [22, 26, 8], '#resplandor', -45),
            floor([-12, 0.06, -16], [28, 0.06, 10], '#charco')]
    wjson({'parent': 'block/block', 'render_type': 'minecraft:translucent', 'ambientocclusion': False,
           'textures': {'particle': 'madriguera:block/brasas', 'brasas': 'madriguera:block/brasas', 'lena': 'madriguera:block/lena',
                        'corte': 'madriguera:block/lena_corte', 'llama': 'madriguera:block/llama', 'hierro': 'madriguera:block/estufa_hierro',
                        'laton': 'madriguera:block/cobre', 'resplandor': 'madriguera:block/resplandor', 'charco': 'madriguera:block/charco'},
           'elements': fog}, 'models', 'block', 'fogata.json')

    glass = el([6.4, 6.2, 6.4], [9.6, 11.4, 9.6], '#vidrio', {'up': None, 'down': None})
    for f in glass['faces'].values():
        f['uv'] = [0, 0, 16, 16]
        f['forge_data'] = {'block_light': 12, 'sky_light': 12, 'ambient_occlusion': False}
    lamp = [el([5.5, 0, 5.5], [10.5, 1, 10.5], '#laton'), el([7, 1, 7], [9, 2.5, 9], '#laton'),
            el([5.8, 2.5, 5.8], [10.2, 5.5, 10.2], '#laton'), el([6.8, 5.5, 6.8], [9.2, 6.2, 9.2], '#hierro'),
            el([10.2, 1.5, 7.5], [11.8, 4.5, 8.5], '#laton'),
            plane_z([7.3, 6.2, 8], [8.7, 9.6, 8], '#llama'), plane_z([7.3, 6.2, 8], [8.7, 9.6, 8], '#llama', 45),
            plane_z([7.3, 6.2, 8], [8.7, 9.6, 8], '#llama', -45),
            glass, el([6.2, 11.4, 6.2], [9.8, 11.9, 9.8], '#laton'),
            plane_z([-4, 1, 8], [20, 19, 8], '#resplandor', 45), plane_z([-4, 1, 8], [20, 19, 8], '#resplandor', -45),
            floor([-8, 0.05, -8], [24, 0.05, 24], '#charco')]
    wjson({'parent': 'block/block', 'render_type': 'minecraft:translucent', 'ambientocclusion': False,
           'textures': {'particle': 'madriguera:block/cobre', 'laton': 'madriguera:block/cobre', 'hierro': 'madriguera:block/estufa_hierro',
                        'llama': 'madriguera:block/llama', 'vidrio': 'madriguera:block/vidrio_lampara',
                        'resplandor': 'madriguera:block/resplandor_lampara', 'charco': 'madriguera:block/charco_lampara'},
           'elements': lamp}, 'models', 'block', 'lampara.json')

    # luz del faro: peana de laton, lente octogonal (dos cajas, una girada 45) y sombrero; encendida = caras emisivas
    for lit in (True, False):
        lens = [el([3.5, 4, 3.5], [12.5, 14, 12.5], '#lente', {'up': None, 'down': None}),
                el([3.5, 4, 3.5], [12.5, 14, 12.5], '#lente', {'up': None, 'down': None})]
        lens[1]['rotation'] = {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': False}
        for e in lens:
            for f in e['faces'].values():
                f['uv'] = [0, 0, 16, 16]
                if lit:
                    f['forge_data'] = dict(LIT)
        parts = [el([2, 0, 2], [14, 2, 14], '#laton'), el([4, 2, 4], [12, 4, 12], '#laton'), el([7, 4, 7], [9, 14, 9], '#laton'),
                 el([4, 14, 4], [12, 15, 12], '#laton'), el([6, 15, 6], [10, 16, 10], '#laton')] + lens
        wjson({'parent': 'block/block', 'render_type': 'minecraft:translucent', 'ambientocclusion': False,
               'textures': {'particle': 'madriguera:block/cobre', 'laton': 'madriguera:block/cobre', 'lente': 'madriguera:block/lente_faro'},
               'elements': parts}, 'models', 'block', 'faro_lampara' + ('' if lit else '_off') + '.json')
    wjson({'variants': {'lit=true': {'model': 'madriguera:block/faro_lampara'}, 'lit=false': {'model': 'madriguera:block/faro_lampara_off'}}},
          'blockstates', 'faro_lampara.json')

    # blockstates
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    v = {}
    for f, y in rot.items():
        for lit in ('false', 'true'):
            m = {'model': 'madriguera:block/estufa' + ('_lit' if lit == 'true' else '')}
            if y:
                m['y'] = y
            v['facing=%s,lit=%s' % (f, lit)] = m
    wjson({'variants': v}, 'blockstates', 'estufa.json')
    for name in ('sillon', 'taburete', 'radio', 'fogata'):
        wjson({'variants': {'facing=' + f: ({'model': 'madriguera:block/' + name, 'y': y} if y else {'model': 'madriguera:block/' + name})
                            for f, y in rot.items()}}, 'blockstates', name + '.json')
    for name in ('tubo_estufa', 'mesa', 'lampara'):
        wjson({'variants': {'': {'model': 'madriguera:block/' + name}}}, 'blockstates', name + '.json')

    # items
    for name, model in (('estufa', 'estufa_lit'), ('tubo_estufa', 'tubo_estufa'), ('sillon', 'sillon'), ('taburete', 'taburete'), ('mesa', 'mesa'), ('radio', 'radio'), ('fogata', 'fogata'), ('lampara', 'lampara')):
        wjson({'parent': 'madriguera:block/' + model}, 'models', 'item', name + '.json')
    wjson({'parent': 'item/generated', 'textures': {'layer0': 'madriguera:item/sopa_almejas'}}, 'models', 'item', 'sopa_almejas.json')


# ====================================================================== el Ahogado (GiganteModel, UV 128x128, textura x4 = 512)

def hnoise(x, y, seed):
    """Ruido de valor suave (0..1) sin estado: el mismo pixel siempre da lo mismo."""
    def h(ix, iy):
        n = (ix * 374761393 + iy * 668265263 + seed * 1442695041) & 0xffffffff
        n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
        return ((n ^ (n >> 16)) & 0xffff) / 65535.0
    ix, iy = math.floor(x), math.floor(y)
    fx, fy = x - ix, y - iy
    sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b, c, d = h(ix, iy), h(ix + 1, iy), h(ix, iy + 1), h(ix + 1, iy + 1)
    return a + (b - a) * sx + (c - a) * sy + (a - b - c + d) * sx * sy


def fbm(x, y, seed, octaves=4):
    v, amp, tot = 0.0, 1.0, 0.0
    for o in range(octaves):
        v += hnoise(x * 2 ** o, y * 2 ** o, seed + o * 17) * amp
        tot += amp
        amp *= 0.5
    return v / tot


class GPainter:
    """Como Painter pero las funciones reciben tambien la coordenada global (gx, gy) para el ruido continuo."""

    # volumen: la luz viene de arriba; las caras de abajo y la parte baja de los lados, en sombra
    SHADE = {'top': lambda ly: 1.12, 'bottom': lambda ly: 0.62}

    def __init__(self, size, shade=True):
        self.n = size * S
        self.shade = shade
        self.img = Image.new('RGBA', (self.n, self.n), (0, 0, 0, 0))
        self.px = self.img.load()

    def box(self, u, v, w, h, d, fns):
        for name, (x0, y0, ww, hh) in faces(u, v, w, h, d).items():
            fn = fns.get(name, fns.get('all'))
            if fn is None:
                continue
            sh = self.SHADE.get(name, lambda ly: 1.06 - 0.3 * ly)
            for py in range(hh):
                for px in range(ww):
                    ly = (py + 0.5) / hh
                    c = fn((px + 0.5) / ww, ly, x0 + px, y0 + py)
                    if c is None:
                        continue
                    if self.shade and (len(c) == 3 or c[3] > 0):
                        c = mul(c[:3], sh(ly)) + ((c[3],) if len(c) == 4 else ())
                    self.px[x0 + px, y0 + py] = c if len(c) == 4 else c + (255,)


SKIN, SKIN_D, SKIN_G, SKIN_L = (118, 134, 130), (78, 92, 96), (98, 122, 100), (156, 164, 154)
VEIN = (92, 76, 112)
SHELL, HOLE = (196, 190, 172), (46, 42, 38)


def skin(gx, gy, light=0.0):
    """Piel de ahogado: gris verdoso moteado, cardenales violaceos y venas finas."""
    n = fbm(gx / 22.0, gy / 22.0, 3)
    m = fbm(gx / 7.0, gy / 7.0, 9)
    c = mix(SKIN, SKIN_D, max(0.0, n - 0.45) * 1.6)
    c = mix(c, SKIN_G, max(0.0, fbm(gx / 30.0, gy / 30.0, 21) - 0.55) * 1.8)
    c = mix(c, SKIN_L, light)
    v = abs(fbm(gx / 16.0, gy / 16.0, 44) - 0.5)
    if v < 0.018:
        c = mix(c, VEIN, 0.65 - v * 20)
    return mul(c, 0.9 + 0.2 * m)


def barnacle(gx, gy, density, seed=0):
    """Percebes y bellotas de mar en grupos: None si no hay ninguno en ese pixel."""
    if density <= 0:
        return None
    cell = 13
    cx0, cy0 = gx // cell, gy // cell
    for oy in (-1, 0, 1):
        for ox in (-1, 0, 1):
            cx, cy = cx0 + ox, cy0 + oy
            r0 = hnoise(cx * 1.37 + 0.5, cy * 1.91 + 0.5, 101 + seed)
            if r0 > density * 1.7:
                continue
            ccx = cx * cell + hnoise(cx + 0.3, cy, 7) * cell
            ccy = cy * cell + hnoise(cx, cy + 0.3, 8) * cell
            rr = 2.2 + hnoise(cx + 0.7, cy + 0.7, 9) * 3.6
            dd = math.hypot(gx + 0.5 - ccx, gy + 0.5 - ccy)
            if dd < rr:
                if dd < rr * 0.38:
                    return HOLE
                k = dd / rr
                ang = math.atan2(gy - ccy, gx - ccx)
                ridge = 0.85 + 0.15 * math.cos(ang * 6)
                return mul(mix(SHELL, (150, 142, 128), k * 0.6), ridge * (1.08 - 0.25 * k))
    return None


def kelp_over(gx, gy, lx, ly, amount):
    """Algas que cuelgan: tiras verticales onduladas."""
    if amount <= 0:
        return None
    wave = gx + math.sin(gy / 6.0) * 2.0
    lane = hnoise(wave / 5.0, 0.5, 61)
    reach = hnoise(wave / 5.0, 2.5, 62)
    if lane > 1 - amount and ly < 0.25 + reach * 0.8:
        k = abs((wave % 5) - 2.5) / 2.5
        return mix((70, 104, 52), (34, 58, 30), k)
    return None


def net_over(gx, gy, lx, ly, region):
    """Red de pesca vieja enganchada (rombos de cuerda)."""
    if not region(lx, ly):
        return None
    a, b = (gx + gy) % 11, (gx - gy) % 11
    if a < 1.2 or b < 1.2:
        return (64, 54, 38) if (a < 1.2 and b < 1.2) else (104, 88, 62)
    return None


def planks(gx, gy, lx, ly):
    """Tablas de casco de barco fundidas con la carne, con clavos oxidados."""
    row = int(gy // 7)
    base = (90, 68, 46) if row % 2 == 0 else (104, 80, 54)
    if gy % 7 < 1:
        return (40, 30, 22)
    grain = fbm(gx / 12.0, gy / 2.0, 33 + row)
    c = mul(base, 0.8 + 0.35 * grain)
    if (gx + row * 9) % 23 in (3, 4) and gy % 7 in (3, 4):
        return (118, 64, 40)
    return c


def gigante():
    """El Ahogado: un hombre enorme que lleva el mar encima. Piel gris de ahogado, percebes, algas, una red, una cadena
    de ancla en el antebrazo derecho, tablas de barco fundidas en la espalda y cristales violetas de la Marea en el hombro."""
    G = GPainter(128)
    L = GPainter(128, shade=False)  # capa que brilla (RenderType.eyes): ojos, cristales y grietas violetas

    def flesh(density=0.0, light=0.0, kelp=0.0, net=None):
        def fn(lx, ly, gx, gy):
            b = barnacle(gx, gy, density)
            if b is not None:
                return b
            k = kelp_over(gx, gy, lx, ly, kelp)
            if k is not None:
                return k
            if net is not None:
                n = net_over(gx, gy, lx, ly, net)
                if n is not None:
                    return n
            return skin(gx, gy, light)
        return fn

    # torso: pecho hinchado, red sobre el hombro izquierdo, espalda de tablas de barco
    def chest_front(lx, ly, gx, gy):
        n = net_over(gx, gy, lx, ly, lambda x, y: x > 0.55 and y < 0.5 - (x - 0.55) * 0.4)
        if n is not None:
            return n
        b = barnacle(gx, gy, 0.12 if ly < 0.35 else 0.05)
        if b is not None:
            return b
        c = skin(gx, gy, 0.12)
        # pectorales y costillas marcadas
        pec = math.exp(-((ly - 0.32) / 0.06) ** 2) * (1 if abs(lx - 0.5) > 0.04 else 0)
        rib = 0.5 + 0.5 * math.cos(ly * 46) if 0.45 < ly < 0.8 and abs(lx - 0.5) > 0.12 else 0.5
        return mul(c, 1.0 - 0.22 * pec - 0.08 * (rib - 0.5))
    G.box(0, 0, 20, 16, 11, {
        'front': chest_front,
        'back': lambda lx, ly, gx, gy: barnacle(gx, gy, 0.22) or (planks(gx, gy, lx, ly) if 0.12 < ly < 0.9 else skin(gx, gy)),
        'top': flesh(0.32, 0.0, 0.35, lambda x, y: x > 0.55),
        'side_a': flesh(0.1), 'side_b': flesh(0.1, 0.0, 0.0, lambda x, y: y < 0.4),
        'bottom': flesh(0.0, 0.2),
    })
    # barriga hinchada y palida
    G.box(64, 0, 15, 6, 9, {'all': flesh(0.04, 0.3), 'front': lambda lx, ly, gx, gy: (
        (70, 72, 70) if math.hypot(lx - 0.5, (ly - 0.45) * 0.5) < 0.03 else mul(skin(gx, gy, 0.32), 1.0 - 0.1 * (math.sin(lx * 31) > 0.95)))})
    # joroba: casco de barco con percebes y algas
    G.box(64, 16, 16, 8, 6, {'all': lambda lx, ly, gx, gy: barnacle(gx, gy, 0.28) or kelp_over(gx, gy, lx, ly, 0.3) or planks(gx, gy, lx, ly),
                             'front': flesh(0.1)})
    # caderas: un taparrabos de vela vieja con un cabo de cuerda por cinturon
    def sail(lx, ly, gx, gy):
        if ly < 0.22:
            return mul((136, 104, 62), 0.8 + 0.4 * ((gx + gy * 2) % 6 < 3))
        c = mix((176, 166, 138), (120, 112, 96), fbm(gx / 9.0, gy / 9.0, 71))
        if ly > 0.85 and hnoise(gx / 2.0, 3.3, 72) > 0.5:
            return None  # deshilachado
        return mul(c, 0.85 + 0.2 * hnoise(gx / 3.0, gy / 14.0, 73))
    G.box(0, 28, 13, 6, 8, {'all': sail, 'top': flesh(0.0), 'bottom': flesh(0.0)})

    # cabeza: calva con percebes, cejas de piedra, cuencas hondas, nariz comida por la sal
    def face(lx, ly, gx, gy):
        c = skin(gx, gy, 0.05)
        for ex in (0.29, 0.71):
            # cuencas hundidas bajo una ceja de piedra que baja hacia la nariz (mirada torva)
            inward = (lx - ex) * (1 if ex < 0.5 else -1)
            brow = 0.36 + inward * 0.5
            d = math.hypot((lx - ex) * 1.1, ly - 0.5)
            if d < 0.15 and ly > brow:
                return (16, 12, 22) if d < 0.11 else mul(c, 0.4)
            if d < 0.2 and abs(ly - brow) < 0.05:
                return mul(c, 0.55)
            if d < 0.2 and ly > 0.55:
                return mul(c, 0.7)  # ojeras
        if 0.28 < ly < 0.36 and 0.42 < lx < 0.58:
            return mul(c, 0.62)  # ceno
        if 0.62 < ly < 0.72 and 0.03 < abs(lx - 0.5) < 0.1:
            return (30, 24, 26)  # la nariz, comida por la sal
        if 0.8 < ly < 0.86:
            return mul(c, 0.5)  # labio
        if ly > 0.86:
            return (214, 200, 150) if (gx % 3 != 0 and hnoise(gx / 1.5, 4.0, 6) > 0.25) else (40, 22, 26)  # dientes de arriba
        b = barnacle(gx, gy, 0.08)
        return b or c
    G.box(44, 31, 9, 8, 9, {'front': face, 'top': flesh(0.4, 0.0, 0.25), 'all': flesh(0.18, 0.0, 0.2), 'bottom': flesh(0.0)})

    # mandibula: dientes torcidos delante, boca negra y roja por dentro
    def jaw_front(lx, ly, gx, gy):
        if ly < 0.32:
            return (216, 202, 150) if (gx % 4 != 0 and hnoise(gx / 1.5, 1.0, 5) > 0.3) else (40, 22, 26)
        return skin(gx, gy)
    G.box(82, 31, 8, 3, 7, {'front': jaw_front, 'top': lambda lx, ly, gx, gy: mix((70, 22, 32), (30, 10, 16), abs(lx - 0.5) * 2),
                            'all': flesh(0.12), 'bottom': flesh(0.2)})

    # brazos: hombros enormes cubiertos de percebes, antebrazos con tendones, manos negras en las unas
    G.box(0, 43, 8, 8, 10, {'top': flesh(0.45, 0.0, 0.3), 'all': flesh(0.2, 0.0, 0.15)})
    G.box(38, 49, 7, 11, 8, {'all': flesh(0.08)})
    def fore(lx, ly, gx, gy):
        b = barnacle(gx, gy, 0.14)
        if b is not None:
            return b
        c = skin(gx, gy)
        return mul(c, 0.92 + 0.12 * math.sin(lx * 25 + ly * 3))
    G.box(70, 49, 9, 12, 9, {'all': fore})
    G.box(0, 62, 9, 5, 8, {'all': lambda lx, ly, gx, gy: mul(skin(gx, gy), 0.85) if ly > 0.6 else skin(gx, gy)})
    G.box(36, 70, 9, 2, 3, {'all': lambda lx, ly, gx, gy: (24, 24, 26) if (lx * 9) % 2.25 < 1.0 else mul(skin(gx, gy), 0.8),
                            'front': lambda lx, ly, gx, gy: (20, 20, 22) if ly > 0.4 and (lx * 9) % 2.25 < 1.6 else mul(skin(gx, gy), 0.8)})
    # piernas: muslos con jirones de vela, espinillas con percebes, pies grises
    G.box(0, 76, 7, 8, 7, {'all': lambda lx, ly, gx, gy: sail(lx, ly + 0.25, gx, gy) if ly < 0.35 else skin(gx, gy)})
    G.box(30, 76, 6, 6, 6, {'all': flesh(0.2)})
    G.box(56, 76, 7, 2, 7, {'all': lambda lx, ly, gx, gy: mul(skin(gx, gy), 0.7),
                            'front': lambda lx, ly, gx, gy: (26, 26, 28) if (lx * 7) % 1.75 < 0.8 else mul(skin(gx, gy), 0.7)})

    # cadena de ancla enrollada (caja inflada sobre el antebrazo derecho): eslabones con hueco transparente
    def chain(lx, ly, gx, gy, vertical=False):
        a, b = (gy, gx) if vertical else (gx, gy)
        row = int(b // 6)
        x = (a + (row % 2) * 5) % 10
        y = b % 6
        ex, ey = (x - 5) / 4.6, (y - 3) / 2.4
        r = ex * ex + ey * ey
        if 0.45 < r < 1.0:
            rust = fbm(gx / 4.0, gy / 4.0, 91)
            return mix((70, 62, 58), (150, 90, 52), rust) + (255,)
        return (0, 0, 0, 0)
    G.box(86, 72, 9, 7, 9, {'all': chain})
    G.box(120, 28, 1, 9, 1, {'all': lambda lx, ly, gx, gy: chain(lx, ly, gx, gy, True)})

    # tiras de alga (cuelgan de la cabeza y los hombros) y cristales de la Marea
    G.box(112, 16, 1, 11, 1, {'all': lambda lx, ly, gx, gy: mix((74, 110, 54), (30, 52, 28), abs(lx - 0.5) * 2 + ly * 0.3)})
    def crystal(lx, ly, gx, gy):
        facet = (int(lx * 3) + int(ly * 4)) % 3
        c = [(150, 96, 210), (190, 150, 240), (108, 62, 160)][facet]
        return mix(c, (240, 220, 255), max(0.0, 0.3 - ly) * 1.5)
    G.box(116, 16, 2, 7, 2, {'all': crystal})

    # ---- capa que brilla: ojos violetas, cristales y grietas de la Marea en el pecho
    def eyes_glow(lx, ly, gx, gy):
        for ex in (0.29, 0.71):
            d = math.hypot((lx - ex) * 1.1, ly - 0.53)
            if d < 0.085:
                k = 1.0 - d / 0.085
                return mix((120, 40, 200), (255, 220, 255), k * k) + (255,)
        return (0, 0, 0, 0)
    L.box(44, 31, 9, 8, 9, {'front': eyes_glow})
    L.box(116, 16, 2, 7, 2, {'all': lambda lx, ly, gx, gy: mix((120, 60, 200), (230, 190, 255), max(0.0, 0.6 - ly)) + (255,)})

    def cracks(lx, ly, gx, gy):
        v = abs(fbm(gx / 10.0, gy / 10.0, 202) - 0.5)
        if v < 0.016 and lx > 0.5:
            return mix((70, 20, 120), (200, 120, 255), 1 - v / 0.016) + (255,)
        return (0, 0, 0, 0)
    L.box(0, 0, 20, 16, 11, {'front': cracks, 'top': cracks})
    G.img.save(path('textures', 'entity', 'gigante.png'))
    L.img.save(path('textures', 'entity', 'gigante_brillo.png'))


# ====================================================================== capitulo final

SSJ_BASE, SSJ_DARK, SSJ_CREAM, SSJ_HAIR = (240, 206, 104), (212, 166, 62), (255, 240, 196), (255, 232, 158)


def fur_bands(P, root, mid, tip, u=40, v=40):
    """Las tres franjas del pelaje erizado (NutriaModel.fur): raiz (v), medio (v+8) y punta (v+16), 24 de ancho."""
    for i, c in enumerate((root, mid, tip)):
        P.fill((u * S, (v + 8 * i) * S, 24 * S, 8 * S), lambda lx, ly, px, py, c=c: c)


def bigotes_humano():
    """La forma real del abuelo (BigotesModel, UV 64x64): nutria humanoide de pelo dorado, pecho crema, garras oscuras,
    la bufanda verde rota y los ojos cian sin pupila (capa que brilla aparte)."""
    P = Painter(11)
    L = Painter(12)
    base, dark, cream = SSJ_BASE, SSJ_DARK, SSJ_CREAM

    def side(lx, ly, *_):
        return mix(base, dark, 0.15 + 0.25 * ly)

    def chest(lx, ly, *_):
        # pecho y vientre claros, con el surco de los pectorales y las costillas marcadas por el pelo
        c = mix(base, cream, 0.55 if ly < 0.55 else 0.4)
        if 0.47 < lx < 0.53 and ly < 0.5:
            c = mul(c, 0.85)
        if 0.3 < ly < 0.34 and (lx < 0.45 or lx > 0.55):
            c = mul(c, 0.9)
        return c
    P.box(0, 0, 8, 12, 4, {'top': lambda *_: base, 'bottom': lambda *_: dark, 'side_a': side, 'side_b': side,
                           'front': chest, 'back': lambda lx, ly, *_: mix(dark, base, 0.4 + 0.3 * abs(lx - 0.5))})

    def head_front(lx, ly, px, py):
        w, h = 6 * S, 5 * S
        for ex in (1.45, 4.55):
            cx, cy = ex * S, 1.9 * S
            dd = math.hypot(px + 0.5 - cx, py + 0.5 - cy)
            inward = (px + 0.5 - cx) * (1 if ex < 3 else -1)
            if dd < 3.4:
                lid = cy - 0.5 * S + inward * 0.35  # ceno de furia hacia la nariz
                if py + 0.5 < lid:
                    return mul(dark, 0.7) + (255,) if py + 0.5 > lid - 1.8 else base + (255,)
                if dd < 2.8:
                    return mix((0, 255, 255), (0, 110, 130), dd / 2.8 * 0.6) + (255,)
                return mul(dark, 0.7) + (255,)
            if cy - 4.6 < py + 0.5 < cy - 3.0 and abs(px + 0.5 - cx) < 3.4:
                return SSJ_HAIR + (255,)  # cejas doradas
        return cream if ly > 0.65 else base
    P.box(24, 0, 6, 5, 5, {'top': lambda lx, ly, *_: mix(dark, base, min(1, abs(lx - 0.5) * 2.2)), 'bottom': lambda *_: cream,
                           'side_a': lambda lx, ly, *_: base if ly < 0.6 else cream, 'side_b': lambda lx, ly, *_: base if ly < 0.6 else cream,
                           'front': head_front, 'back': lambda *_: base})
    muzzle = mix(base, cream, 0.75)
    P.box(46, 0, 4, 3, 3, {'top': lambda *_: mix(base, cream, 0.35), 'bottom': lambda *_: cream,
                           'all': lambda lx, ly, px, py: mul(base, 0.6) if px % 4 == 1 and py % 4 == 2 and ly > 0.3 else muzzle})
    P.box(46, 6, 2, 1, 1, {'all': lambda *_: (38, 26, 22)})
    P.box(52, 6, 3, 1, 2.5, {'top': lambda *_: (150, 72, 72), 'all': lambda *_: cream})
    P.box(24, 10, 1.5, 1.2, 1, {'all': lambda *_: base, 'front': lambda *_: mul(dark, 0.8)})

    def arm(lx, ly, *_):
        if ly > 0.86:
            return mix((70, 52, 40), (40, 30, 24), (ly - 0.86) * 6)  # zarpas oscuras
        return mix(base, dark, 0.1 + 0.2 * ly)
    P.box(0, 16, 4, 12, 4, {'all': arm, 'top': lambda *_: base, 'bottom': lambda *_: (60, 44, 34)})

    def leg(lx, ly, *_):
        return mix((70, 52, 40), (40, 30, 24), 0.5) if ly > 0.88 else mix(base, dark, 0.15 + 0.25 * ly)
    P.box(16, 16, 4, 12, 4, {'all': leg, 'top': lambda *_: base, 'bottom': lambda *_: (60, 44, 34)})
    sc1, sc2 = (62, 118, 72), (214, 204, 172)

    def knit(lx, ly, px, py):
        c = sc1 if (py // 6) % 2 == 0 else sc2
        if (px + (py // 2)) % 4 == 0:
            c = mul(c, 0.85)
        if (px * 7 + py * 3) % 23 == 0:
            return (0, 0, 0, 0)  # rota: agujeros
        return c
    P.box(32, 16, 6, 2, 5, {'all': knit}, fur=False)
    P.box(54, 16, 2, 5, 1, {'all': lambda lx, ly, px, py: (0, 0, 0, 0) if ly > 0.8 and px % 3 == 0 else knit(lx, ly, px, py)}, fur=False)

    def tail_fn(k0, k1):
        return {'all': lambda lx, ly, *_: mix(base, dark, k0 + (k1 - k0) * lx), 'bottom': lambda *_: mix(base, cream, 0.3)}
    P.box(0, 32, 3, 3, 6, tail_fn(0.1, 0.35))
    P.box(18, 32, 2.5, 2.5, 6, tail_fn(0.35, 0.6))
    P.box(36, 32, 2, 2, 5, tail_fn(0.6, 0.85))
    P.fill((0, 44 * S, 10 * S, S), lambda *_: (255, 246, 214, 255), fur=False)  # bigotes
    fur_bands(P, mix(base, SSJ_HAIR, 0.35), SSJ_HAIR, mix(SSJ_HAIR, (255, 250, 228), 0.75))
    P.img.save(path('textures', 'entity', 'bigotes_humano.png'))

    # capa que brilla: solo los ojos (cian de DMZ, mas claro en el centro)
    def eyes_glow(lx, ly, px, py):
        for ex in (1.45, 4.55):
            cx, cy = ex * S, 1.9 * S
            dd = math.hypot(px + 0.5 - cx, py + 0.5 - cy)
            inward = (px + 0.5 - cx) * (1 if ex < 3 else -1)
            if dd < 2.8 and py + 0.5 >= cy - 0.5 * S + inward * 0.35:
                return mix((200, 255, 255), (0, 200, 220), dd / 2.8) + (255,)
        return (0, 0, 0, 0)
    L.box(24, 0, 6, 5, 5, {'front': eyes_glow}, fur=False)
    L.img.save(path('textures', 'entity', 'bigotes_humano_brillo.png'))


def nacar():
    """Nacar, el dragon de las mareas (KiFx.nacarLayer, UV 128x128): escamas de nacar con brillo de arcoiris, aletas de agua,
    crin de espuma, cuernos de coral, bigotes de perla y ojos turquesa que brillan (capa aparte)."""
    G = GPainter(128)
    L = GPainter(128, shade=False)

    def scales(lx, ly, gx, gy, belly=False):
        # escamas en media luna, con el color que cambia segun se mira (nacar): perla, rosa, turquesa y oro
        sx, sy = gx % 10, gy % 8
        off = 5 if (gy // 8) % 2 else 0
        sx = (gx + off) % 10
        edge = math.hypot(sx - 5, sy - 1) > 5.2
        n = fbm(gx / 18.0, gy / 18.0, 71)
        c = mix((238, 234, 228), (244, 206, 222), max(0.0, n - 0.4) * 2)
        c = mix(c, (170, 232, 226), max(0.0, fbm(gx / 25.0, gy / 25.0, 72) - 0.45) * 2)
        c = mix(c, (244, 228, 184), max(0.0, fbm(gx / 31.0, gy / 31.0, 73) - 0.55) * 2)
        if belly:
            c = mix(c, (255, 250, 240), 0.5)
        return mul(c, 0.82) if edge else c
    G.box(0, 0, 16, 16, 16, {'all': scales, 'bottom': lambda lx, ly, gx, gy: scales(lx, ly, gx, gy, True)})

    def fin(lx, ly, gx, gy):
        c = mix((96, 200, 196), (220, 250, 248), ly)
        return mul(c, 0.85) if gx % 4 == 0 else c  # radios de la aleta
    G.box(0, 32, 1, 16, 12, {'all': fin})
    G.box(0, 64, 14, 12, 18, {'all': scales, 'top': lambda lx, ly, gx, gy: mul(scales(lx, ly, gx, gy), 0.9),
                              'bottom': lambda lx, ly, gx, gy: scales(lx, ly, gx, gy, True)})

    def snout_front(lx, ly, gx, gy):
        for nx in (0.3, 0.7):
            if math.hypot(lx - nx, (ly - 0.35) * 1.3) < 0.08:
                return (60, 90, 96)  # orificios
        return scales(lx, ly, gx, gy)
    G.box(64, 64, 10, 8, 16, {'all': scales, 'front': snout_front, 'bottom': lambda lx, ly, gx, gy: scales(lx, ly, gx, gy, True)})
    G.box(64, 88, 9, 3, 15, {'all': lambda lx, ly, gx, gy: scales(lx, ly, gx, gy, True), 'top': lambda *_: (150, 70, 90)})
    G.box(0, 96, 3, 3, 14, {'all': lambda lx, ly, gx, gy: mix((240, 130, 110), (255, 205, 170), lx)})  # coral
    G.box(40, 96, 1, 1, 24, {'all': lambda lx, ly, gx, gy: mix((240, 250, 248), (150, 225, 220), lx)})
    G.box(100, 0, 3, 2, 1, {'all': lambda *_: (20, 70, 80)})
    # la crin de espuma (NutriaModel.fur en (40,40): raiz turquesa, espuma, punta blanca)
    for i, c in enumerate(((150, 220, 214), (222, 248, 246), (255, 255, 255))):
        G.box(40, 40 + 8 * i, 6, 2, 6, {'all': lambda *a, c=c: c})
        for py in range((40 + 8 * i) * S, (48 + 8 * i) * S):
            for px in range(40 * S, 64 * S):
                G.px[px, py] = c + (255,)
    G.img.save(path('textures', 'entity', 'nacar.png'))
    L.box(100, 0, 3, 2, 1, {'all': lambda lx, ly, *_: mix((230, 255, 255), (40, 230, 220), math.hypot(lx - 0.5, ly - 0.5) * 1.6) + (255,)})
    L.img.save(path('textures', 'entity', 'nacar_brillo.png'))


def rage_textures():
    """Tu super saiyajin furia (RageLayer): el pelo dorado (franjas del pelaje erizado) y los ojos en blanco que brillan."""
    P = Painter(21)
    fur_bands(P, (204, 150, 34), (250, 212, 96), (255, 244, 190))  # el mismo oro que SsjSkin pone en tu pelo
    P.img.save(path('textures', 'entity', 'pelo_ssj.png'))
    E = Image.new('RGBA', (64 * S, 64 * S), (0, 0, 0, 0))
    px = E.load()
    # la cara de delante de la lamina (0..8 x 0..8): los ojos de las skins normales estan en la fila 4, columnas 1-2 y 5-6
    for y in range(8 * S):
        for x in range(8 * S):
            ux, uy = (x + 0.5) / S, (y + 0.5) / S
            inside = 4.0 <= uy < 5.0 and (1.0 <= ux < 3.0 or 5.0 <= ux < 7.0)
            if inside:
                px[x, y] = (255, 255, 255, 255)
            else:
                d = min(abs(uy - 4.5) - 0.5, 1.0)
                near = 3.6 <= uy < 5.4 and (0.6 <= ux < 3.4 or 4.6 <= ux < 7.4)
                if near:
                    px[x, y] = (70, 70, 60, 255)  # halo (la capa eyes suma la luz)
    E.save(path('textures', 'entity', 'ojos_furia.png'))


def items_final():
    """El ki en la mano y las tres esferas de Nacar (perla con estrellas turquesa: una, dos y tres)."""
    def ki(x, y, rng):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7.2:
            return None
        k = d / 7.2
        return mix((255, 255, 255), (60, 150, 255), k ** 1.3) + (int(255 * (1 - k ** 3)),)
    tex16(ki, 'ki', folder='item')
    stars = {1: [(7.5, 7.5)], 2: [(5.5, 6.5), (9.5, 9.0)], 3: [(7.5, 5.0), (5.0, 9.5), (10.0, 9.5)]}
    for n, pts in stars.items():
        def orb(x, y, rng, pts=pts):
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 7.0:
                return None
            for sx, sy in pts:
                if abs(x - sx) + abs(y - sy) <= 1.2:
                    return (20, 200, 190)  # estrella turquesa
            c = mix((255, 252, 246), (214, 222, 236), d / 7.0)
            c = mix(c, (246, 214, 230), max(0.0, 0.5 - abs(x - y) / 16.0))  # reflejo de nacar
            if math.hypot(x - 5.0, y - 4.5) < 1.6:
                c = (255, 255, 255)
            return c
        tex16(orb, 'esfera_' + str(n), folder='item')
    # la bufanda de Ruma: icono (punto rojo con rayas claras y flecos) y su textura puesta (ScarfLayer, UV 64x32)
    def scarf_icon(x, y, rng):
        if 2 <= x <= 13 and 3 <= y <= 6 or 9 <= x <= 12 and 6 <= y <= 13:
            c = (196, 44, 48) if (x + y) % 3 else (160, 30, 36)
            if y in (4, 10):
                c = (236, 214, 180)
            if y == 13 and x % 2 == 0:
                return None  # flecos
            return c
        return None
    tex16(scarf_icon, 'bufanda', folder='item')
    P = Painter(31)

    def knit(lx, ly, px, py):
        c = (196, 44, 48) if (py // (S * 2)) % 3 else (236, 214, 180)  # rojo con rayas de lana clara
        if (px + (py // 2)) % 4 == 0:
            c = mul(c, 0.84)  # los puntos del tejido
        return c
    P.box(0, 0, 8, 3, 5, {'all': knit}, fur=False)
    P.box(0, 8, 6, 1.5, 4, {'all': knit}, fur=False)
    P.box(26, 0, 2.2, 8, 0.9, {'all': lambda lx, ly, px, py: mul(knit(lx, ly, px, py), 0.9 if ly < 0.93 else 0.7)}, fur=False)
    P.box(34, 0, 2, 5.5, 0.9, {'all': lambda lx, ly, px, py: mul(knit(lx, ly, px, py), 0.9 if ly < 0.9 else 0.7)}, fur=False)
    P.img.crop((0, 0, 64 * S, 32 * S)).save(path('textures', 'entity', 'bufanda.png'))
    for name in ['ki', 'esfera_1', 'esfera_2', 'esfera_3', 'bufanda']:
        wjson({'parent': 'item/generated', 'textures': {'layer0': 'madriguera:item/' + name}}, 'models', 'item', name + '.json')


def dmz():
    """Copia los recursos originales de DragonMineZ (tools/dmz, de su GitHub): sonidos del ki, aura y su shader."""
    import shutil
    src = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'dmz')
    for f in os.listdir(os.path.join(src, 'sounds')):
        shutil.copyfile(os.path.join(src, 'sounds', f), path('sounds', 'dmz', f))
    for f in os.listdir(os.path.join(src, 'textures')):
        shutil.copyfile(os.path.join(src, 'textures', f), path('textures', 'entity', 'aura', f))
    for f in os.listdir(os.path.join(src, 'shaders')):
        with open(os.path.join(src, 'shaders', f), encoding='utf-8') as fh:
            text = fh.read().replace('dragonminez:', 'madriguera:')
        with open(path('shaders', 'core', f), 'w', encoding='utf-8', newline='\n') as fh:
            fh.write(text)


# ====================================================================== idioma y sonidos

SOUNDS = {
    # distancias cortas: la tormenta esta al otro lado de varios metros de tierra, no al lado
    'tormenta_viento': (['tormenta_viento'], 'La Marea aúlla arriba', 18),
    'tormenta_lluvia': (['tormenta_lluvia'], 'Lluvia sobre la tierra', 14),
    'tormenta_trueno': (['tormenta_trueno'], 'Trueno lejano', 36),
    'crujido': (['crujido'], 'Crujen las raíces', None),
    'tierra_cae': (['tierra_cae'], 'Cae tierra del techo', None),
    'paso': (['paso1', 'paso2', 'paso3'], 'Pasos pesados encima', 24),
    'golpe_puerta': (['golpe_puerta1', 'golpe_puerta2'], 'Llaman a la puerta', 24),
    'aranazo': (['aranazo'], 'Algo araña la puerta', 24),
    'imitacion': (['imitacion'], 'Una voz que imita', 24),
    'presagio': (['presagio'], 'Un zumbido extraño', 24),
    'radio': (['radio'], 'La radio chisporrotea', 12),
    # el ki de DragonMineZ (ficheros originales de su GitHub, ver tools/dmz/LEEME.md); la cinematica los toca sin distancia
    'dmz.aura_start': (['dmz/aura_start'], 'El ki se enciende', 48),
    'dmz.ki_charge_loop': (['dmz/ki_charge_loop'], 'El ki ruge', 48),
    'dmz.transform_on': (['dmz/transform_on'], 'Una transformación', 64),
    'dmz.ki_kame_charge': (['dmz/ki_kame_charge'], 'Se concentra el ki', 64),
    'dmz.ki_kame_fire': (['dmz/ki_kame_fire'], 'Una onda de ki', 96),
    'dmz.ki_explosion_impact': (['dmz/ki_explosion_impact'], 'Explosión de ki', 96),
    'dmz.ki_sparks': (['dmz/ki_sparks'], 'Chispas de ki', 48),
    'dmz.kiblast_shoot': (['dmz/kiblast_shoot'], 'Un estallido de ki', 96),
    'dmz.knockback': (['dmz/knockback_character'], 'Un golpe seco', 48),
}


def lang_and_sounds():
    lang = {
        'block.madriguera.estufa': 'Estufa clásica',
        'block.madriguera.tubo_estufa': 'Tubo de estufa',
        'block.madriguera.sillon': 'Sillón mullido',
        'block.madriguera.taburete': 'Taburete de tocón',
        'block.madriguera.mesa': 'Mesa de abeto',
        'block.madriguera.puerta_redonda': 'Puertecita redonda',
        'block.madriguera.puerta_fachada': 'Fachada de la puertecita',
        'block.madriguera.radio': 'Radio vieja',
        'block.madriguera.fogata': 'Fogata de la madriguera',
        'block.madriguera.lampara': 'Lámpara de aceite',
        'entity.madriguera.muchacha': 'Muchacha',
        'entity.madriguera.iker': 'Iker',
        'entity.madriguera.anselmo': 'Anselmo',
        'block.madriguera.faro_lampara': 'Luz del faro',
        'item.madriguera.sopa_almejas': 'Sopa de almejas',
        'entity.madriguera.nutria': 'Nutria',
        'entity.madriguera.asiento': 'Asiento',
        'entity.madriguera.bigotes': 'Bigotes',
        'entity.madriguera.rafaga_ki': 'Ráfaga de ki',
        'item.madriguera.ki': 'Ki',
        'item.madriguera.bufanda': 'Bufanda de Ruma',
        'key.madriguera.ki': 'Ki: ráfaga (pulsar) / onda (mantener y soltar)',
        'key.categories.madriguera': 'La Madriguera',
        'item.madriguera.esfera_1': 'Esfera de Nácar (una estrella)',
        'item.madriguera.esfera_2': 'Esfera de Nácar (dos estrellas)',
        'item.madriguera.esfera_3': 'Esfera de Nácar (tres estrellas)',
    }
    sj = {}
    for ev, (files, sub, att) in SOUNDS.items():
        entries = []
        for f in files:
            e = {'name': 'madriguera:' + f}
            if att:
                e['attenuation_distance'] = att
            entries.append(e)
        sj[ev] = {'sounds': entries, 'subtitle': 'subtitles.madriguera.' + ev}
        lang['subtitles.madriguera.' + ev] = sub
    wjson(sj, 'sounds.json')
    wjson(lang, 'lang', 'es_es.json')
    wjson(lang, 'lang', 'en_us.json')
    return [f for files, _, _ in SOUNDS.values() for f in files]


if __name__ == '__main__':
    otters()
    nerea()
    nerea(kiss=True)
    iker()
    anselmo()
    gigante()
    bigotes_humano()
    nacar()
    rage_textures()
    items_final()
    dmz()
    blocks()
    models()
    names = lang_and_sounds()
    # comprobaciones: cada textura de modelo existe y cada sonido tiene su fichero o lo generara gen_sounds.py
    for m in os.listdir(path('models', 'block', 'x')[:-1]):
        data = json.load(open(path('models', 'block', m), encoding='utf-8'))
        for t in data.get('textures', {}).values():
            if t.startswith('madriguera:'):
                assert os.path.exists(path('textures', t.split(':')[1] + '.png')), t
    assert Image.open(path('textures', 'entity', 'nutria_madre.png')).size == (256, 256)
    print('ok', len(names), 'sonidos esperados')
