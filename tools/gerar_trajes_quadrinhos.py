"""
Gera os trajes "segunda pele" c, d e e de cada Tropa (2.9.0), inspirados nos estilos de uniforme dos quadrinhos:
  c  clássico  : peito e ombros na cor, laterais pretas, luvas e botas na cor, emblema num círculo claro
  d  couraça   : base escura com placas segmentadas e linhas de energia acesas (estilo armadura moderna)
  e  de campo  : túnica na cor com faixas cruzadas, cinto largo, braçadeiras e um detalhe próprio de cada Tropa

Saída: assets/lanterna/textures/skin_traje/traje_<tropa>_<c|d|e>_<wide|slim>.png e _glow.png (layout de skin 64x64 x4).
Uso: python3 tools/gerar_trajes_quadrinhos.py
"""
import math, os, random
from PIL import Image

RAIZ = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'lanterna', 'textures', 'skin_traje')
E = 4  # escala

TROPAS = {
    #            cor principal    escura          clara           detalhe
    'verde':    ((40, 200, 90),   (12, 70, 34),   (150, 255, 170), (235, 245, 240)),
    'amarelo':  ((250, 205, 30),  (110, 80, 5),   (255, 240, 150), (40, 30, 20)),
    'vermelho': ((215, 30, 30),   (85, 8, 10),    (255, 120, 90),  (30, 20, 20)),
    'laranja':  ((255, 130, 20),  (110, 45, 5),   (255, 205, 120), (230, 190, 70)),
    'azul':     ((50, 130, 245),  (15, 40, 110),  (170, 215, 255), (240, 245, 255)),
    'indigo':   ((90, 60, 200),   (35, 20, 85),   (180, 160, 255), (230, 225, 245)),
    'violeta':  ((200, 60, 220),  (80, 15, 95),   (255, 170, 245), (250, 220, 250)),
    'preto':    ((70, 70, 78),    (14, 14, 18),   (200, 205, 215), (235, 235, 235)),
    'branco':   ((240, 240, 235), (170, 170, 165), (255, 255, 255), (230, 190, 70)),
}
PRETO = (18, 18, 22)
CINZA = (52, 54, 60)

# partes: (u, v, w, h, d) em pixels da skin
def partes(slim):
    aw = 3 if slim else 4
    return {
        'head': (0, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4),
        'rarm': (40, 16, aw, 12, 4), 'larm': (32, 48, aw, 12, 4),
        'rleg': (0, 16, 4, 12, 4), 'lleg': (16, 48, 4, 12, 4),
        'hat': (32, 0, 8, 8, 8),
    }

def faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}

def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def escurece(c, f):
    return tuple(max(0, min(255, int(x * f))) for x in c)

# ------------------------------------------------------------------ emblemas (coordenadas -1..1)
def emblema(tropa, x, y):
    r = math.hypot(x, y)
    if tropa == 'verde':      # duas setas para cima
        for oy in (-0.35, 0.25):
            yy = y - oy
            if abs(yy - abs(x) * 0.9) < 0.16 and abs(x) < 0.6: return True
        return False
    if tropa == 'amarelo':    # triângulo para baixo com chifres
        if y > -0.5 and abs(x) < (0.6 - (y + 0.5) * 0.55) and y < 0.6: return True
        return y < -0.45 and abs(abs(x) - 0.55 + (y + 0.45) * 0.6) < 0.12 and y > -0.85
    if tropa == 'vermelho':   # gota
        if y > 0: return math.hypot(x, y - 0.15) < 0.5
        return abs(x) < (y + 0.85) * 0.55
    if tropa == 'laranja':    # losango vazado
        d = abs(x) + abs(y)
        return 0.38 < d < 0.75
    if tropa == 'azul':       # estrela
        a = math.atan2(y, x) + math.pi / 2
        k = math.cos(5 * a) * 0.5 + 0.5
        return r < 0.32 + 0.45 * k ** 3
    if tropa == 'indigo':     # tau: barra em cima e haste
        return (abs(y + 0.45) < 0.14 and abs(x) < 0.65) or (abs(x) < 0.14 and -0.45 < y < 0.75)
    if tropa == 'violeta':    # coração
        X, Y = x * 1.15, -y * 1.15 + 0.15
        return (X * X + Y * Y - 0.5) ** 3 - X * X * Y ** 3 < 0
    if tropa == 'preto':      # X de ossos
        return (abs(x - y) < 0.2 or abs(x + y) < 0.2) and r < 0.8
    if tropa == 'branco':     # sol
        if r < 0.32: return True
        a = math.atan2(y, x)
        return 0.45 < r < 0.85 and math.cos(8 * a) > 0.55
    return False

# ------------------------------------------------------------------ pintura
class Tela:
    def __init__(self, P):
        self.img = Image.new('RGBA', (64 * E, 64 * E), (0, 0, 0, 0))
        self.glow = Image.new('RGBA', (64 * E, 64 * E), (0, 0, 0, 0))
        self.nomes = {v: k for k, v in P.items()}
        self.rects = []

    def pintar(self, parte_uv, face, fn):
        parte = self.nomes.get(parte_uv, '')
        fu, fv, fw, fh = faces(*parte_uv)[face]
        self.rects.append((fu * E, fv * E, fw * E, fh * E, parte))
        for py in range(fh * E):
            for px in range(fw * E):
                X, Y = (px + 0.5) / E, (py + 0.5) / E
                r = fn(X, Y, fw, fh)
                if r is None: continue
                c, g = r
                if not g: c = realismo(c, parte, face, X, Y, fw, fh, px, py)
                self.img.putpixel((fu * E + px, fv * E + py), c + (255,))
                if g: self.glow.putpixel((fu * E + px, fv * E + py), (g if isinstance(g, tuple) else c) + (255,))

    def acabamento(self):
        """costuras e frisos: onde duas cores se encontram, a mais escura ganha sombra e a mais clara um friso de luz;
        uma linha de pesponto acompanha a emenda do lado claro."""
        src = self.img.copy(); gl = self.glow
        lum = lambda c: c[0] * 0.3 + c[1] * 0.59 + c[2] * 0.11
        for (x0, y0, w, h, parte) in self.rects:
            if parte == 'hat': continue
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w):
                    c = src.getpixel((x, y))
                    if c[3] == 0 or gl.getpixel((x, y))[3]: continue
                    L = lum(c); viz = []
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, ny = x + dx, y + dy
                        if x0 <= nx < x0 + w and y0 <= ny < y0 + h:
                            n = src.getpixel((nx, ny))
                            if n[3] and not gl.getpixel((nx, ny))[3]: viz.append(lum(n))
                    if not viz: continue
                    d = max(viz) - L
                    if d > 38: self.img.putpixel((x, y), escurece(c[:3], 0.62) + (255,)); continue
                    if L - min(viz) > 38: self.img.putpixel((x, y), escurece(c[:3], 1.16) + (255,)); continue
                    # pesponto: 2 px para dentro do lado claro, tracejado
                    for dx, dy in ((2, 0), (-2, 0), (0, 2), (0, -2)):
                        nx, ny = x + dx, y + dy
                        if x0 <= nx < x0 + w and y0 <= ny < y0 + h:
                            n = src.getpixel((nx, ny))
                            if n[3] and L - lum(n) > 38 and (x + y) % 3 == 0:
                                self.img.putpixel((x, y), escurece(c[:3], 0.84) + (255,)); break

def realismo(c, parte, face, X, Y, w, h, px, py):
    """luz de cima, volume do corpo (peito, abdômen, ombros, cotovelos, joelhos) e textura de tecido."""
    f = {'front': 1.0, 'back': 0.9, 'left': 0.85, 'right': 0.85, 'top': 1.12, 'bottom': 0.66}[face]
    if face not in ('top', 'bottom') and parte != 'hat': f *= 1.07 - 0.13 * (Y / h)
    if parte == 'body' and face == 'front':
        for cx in (2.3, 5.7):                                     # peitoral
            d = ((X - cx) / 2.0) ** 2 + ((Y - 3.4) / 1.6) ** 2
            if d < 1: f *= 1 + (0.15 if Y < 3.4 else 0.05) * (1 - d)
            elif d < 1.4 and Y > 3.6: f *= 0.74
        if abs(X - 4) < 0.3 and 1.8 < Y < 9.4: f *= 0.8          # sulco do esterno
        if 2.5 < X < 5.5 and 5.4 < Y < 9.4:                        # abdômen
            g = (Y - 5.4) % 1.33
            f *= 0.76 if g < 0.24 else (1.09 if g < 0.62 else 1.0)
        if X < 1.1 or X > 6.9: f *= 0.84                           # oblíquos
    if parte == 'body' and face == 'back':
        for cx in (2.2, 5.8):                                     # escápulas
            d = ((X - cx) / 1.8) ** 2 + ((Y - 3.2) / 1.9) ** 2
            if d < 1: f *= 1 + 0.12 * (1 - d)
        if abs(X - 4) < 0.28 and 1 < Y < 10: f *= 0.78            # coluna
    if parte in ('rarm', 'larm') and face not in ('top', 'bottom'):
        if Y < 2.8: f *= 1.13 - Y * 0.04                           # deltoide
        elif 3 < Y < 6 and face == 'front': f *= 1 + 0.1 * (1 - abs(X - w / 2) / (w / 2))   # bíceps
        if 6.0 < Y < 6.6: f *= 0.78                                # cotovelo
        if Y > 10.4 and face in ('front', 'back') and (px % 4 == 0): f *= 0.8   # dedos da luva
        if 10.4 < Y < 10.7: f *= 0.82                              # nós dos dedos
    if parte in ('rleg', 'lleg') and face not in ('top', 'bottom'):
        if 1 < Y < 4.2 and face == 'front': f *= 1 + 0.1 * (1 - abs(X - 2) / 2)   # coxa
        if face == 'front' and 4.6 < Y < 5.8:                      # joelho
            d = ((X - 2) / 1.3) ** 2 + ((Y - 5.2) / 0.6) ** 2
            f *= 1.14 if d < 0.6 else (0.78 if d < 1.2 else 1)
        if face == 'back' and 6.2 < Y < 9: f *= 1.04               # panturrilha
        if Y > 11.35: f *= 0.55                                    # solado
        elif face == 'front' and 10 < Y < 11.35: f *= 1.06         # bico da bota
        if 8 < Y < 11 and (int(Y * 4) % 5 == 0) and face in ('left', 'right'): f *= 0.9   # dobras do cano
    if parte != 'hat':
        weave = ((px + 2 * py) % 4) - 1.5                           # trama do tecido
        f *= 1 + 0.028 * weave / 1.5
        if px % 4 == 0 and py % 4 == 2: f *= 0.94                   # malha fina
    return escurece(c, f)

RUIDO = random.Random(7)
_ruido = {}
def ruido(x, y):
    k = (int(x * 4), int(y * 4))
    if k not in _ruido: _ruido[k] = 0.94 + RUIDO.random() * 0.1
    return _ruido[k]

def borda(X, Y, w, h, c):
    """escurece de leve a beirada de cada face (dá volume)."""
    e = min(X, Y, w - X, h - Y)
    return escurece(c, 0.82 + 0.18 * min(1, e / 0.75))

def gerar(tropa, estilo, slim):
    P = partes(slim)
    cor, esc, clara, det = TROPAS[tropa]
    t = Tela(P)
    global CINZA
    CINZA = (52, 54, 60)
    LADOS = ('front', 'back', 'left', 'right')

    def tom(c, X, Y, w, h):
        return borda(X, Y, w, h, escurece(c, ruido(X + w * 3.1, Y + h * 1.7)))

    def emb(cx, cy, raio, X, Y, fundo_claro=True):
        x, y = (X - cx) / raio, (Y - cy) / raio
        rr = math.hypot(x, y)
        if rr > 1.18: return None
        if emblema(tropa, x * 1.3, y * 1.3): return (cor if fundo_claro else clara), mix(cor, clara, 0.3)
        if rr > 1.0: return (escurece(det, 0.8) if fundo_claro else cor), (cor if not fundo_claro else None)
        return ((det if fundo_claro else PRETO), None)

    # ---------------- c: clássico
    if estilo == 'c':
        def corpo(face):
            def f(X, Y, w, h):
                if face == 'front' and (e := emb(4, 4.2, 2.3, X, Y)): return e
                if face in ('top',): return tom(cor, X, Y, w, h), None
                if face == 'bottom': return tom(PRETO, X, Y, w, h), None
                if 9.5 <= Y < 11: return tom(cor if face in ('front', 'back') else escurece(cor, .8), X, Y, w, h), None
                lateral = face in ('left', 'right')
                # peito e ombros na cor, em V; resto preto
                if face in ('front', 'back'):
                    limite = 6.5 - abs(X - 4) * 0.55
                    c = cor if Y < limite else PRETO
                    if abs(Y - limite) < 0.3: return clara, clara
                else:
                    c = cor if Y < 3 else PRETO
                return tom(c, X, Y, w, h), None
            return f
        for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P['body'], fc, corpo(fc))
        def braco(face):
            def f(X, Y, w, h):
                if face == 'top': return tom(cor, X, Y, w, h), None
                if face == 'bottom': return tom(cor, X, Y, w, h), None
                if Y < 3: return tom(cor, X, Y, w, h), None
                if 7.5 <= Y < 8: return clara, clara
                return tom(cor if Y >= 8 else PRETO, X, Y, w, h), None
            return f
        for a in ('rarm', 'larm'):
            for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P[a], fc, braco(fc))
        def perna(face):
            def f(X, Y, w, h):
                if face == 'bottom': return tom(escurece(cor, .5), X, Y, w, h), None
                if face == 'top': return tom(PRETO, X, Y, w, h), None
                if 6.5 <= Y < 7: return clara, clara
                return tom(cor if Y >= 7 else PRETO, X, Y, w, h), None
            return f
        for a in ('rleg', 'lleg'):
            for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P[a], fc, perna(fc))
        mascara(t, P, cor, esc, clara, 'domino')

    # ---------------- d: couraça
    elif estilo == 'd':
        base = mix(PRETO, esc, 0.35) if tropa != 'branco' else (196, 196, 190)
        if tropa == 'branco': CINZA = (236, 236, 230)
        def placa(X, Y, w, h, gx, gy):
            # placas em grade com veio aceso
            ix, iy = X % gx, Y % gy
            if ix < 0.25 or iy < 0.25: return None
            sh = 0.75 + 0.5 * (1 - iy / gy)
            return escurece(mix(CINZA, esc, 0.5), sh)
        def corpo(face):
            def f(X, Y, w, h):
                if face == 'front':
                    if (e := emb(4, 4, 2.0, X, Y, fundo_claro=False)): return e
                    if abs(X - 4) < 0.25 and Y > 6.5: return cor, cor          # linha central
                    if abs(Y - (6.2 + abs(X - 4) * 0.4)) < 0.25: return cor, cor  # costela
                if face == 'back' and abs(X - 4) < 0.3: return cor, cor
                if 10 <= Y < 11: return tom(PRETO, X, Y, w, h), (cor if abs(X - w / 2) < 0.6 and face == 'front' else None)
                if face in ('left', 'right') and abs(X - w / 2) < 0.22: return cor, cor
                c = placa(X, Y, w, h, 4, 3) if face in ('front', 'back') else None
                return tom(c or base, X, Y, w, h), None
            return f
        for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P['body'], fc, corpo(fc))
        def membro(face, perna):
            def f(X, Y, w, h):
                if face in ('top', 'bottom'): return tom(base, X, Y, w, h), None
                # ombreira / joelheira / braçadeira em placas
                if (not perna and Y < 3.5) or (perna and 4 <= Y < 6.5):
                    if Y % 1.2 < 0.25: return cor, cor
                    return tom(mix(CINZA, esc, .5), X, Y, w, h), None
                if (not perna and Y >= 8) or (perna and Y >= 8.5):
                    if abs(Y - (8 if not perna else 8.5)) < 0.3: return cor, cor
                    return tom(escurece(cor, .55), X, Y, w, h), None
                if face in ('left', 'right') and abs(X - w / 2) < 0.22: return cor, cor
                return tom(base, X, Y, w, h), None
            return f
        for a, pe in (('rarm', False), ('larm', False), ('rleg', True), ('lleg', True)):
            for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P[a], fc, membro(fc, pe))
        mascara(t, P, mix(CINZA, esc, .5), esc, cor, 'visor')

    # ---------------- e: de campo (túnica, faixas, cinto) + detalhe da Tropa
    else:
        tun = cor
        def detalhe(face, X, Y, w, h, onde):
            if tropa == 'verde' and onde == 'ombro' and Y < 2.5: return det, None                      # ombros brancos da guarda
            if tropa == 'amarelo' and onde == 'peito' and face == 'front' and 6 <= Y < 9.5 and abs(X - 4) > 1:
                return (PRETO, None) if (Y - 6) % 1.1 < 0.45 else None                                    # costelas
            if tropa == 'vermelho' and onde in ('peito', 'braco', 'perna'):
                if (X * 7.3 + int(Y * 1.3) * 3.1) % 5 < 0.35 and (Y * 3 + X) % 4 < 2.6: return (esc, clara)   # veias
            if tropa == 'laranja' and onde in ('braco', 'perna') and abs(Y - 9) < 0.25: return det, det     # aros dourados
            if tropa == 'azul' and onde == 'ombro' and face in ('front', 'back') and Y < 3 and abs(Y - 2.2 + abs(X - w / 2) * 0.5) < 0.3:
                return det, det                                                                           # asas
            if tropa == 'indigo' and onde in ('braco', 'perna') and abs((Y * 1.6 + abs((X % 1.4) - 0.7) * 2) % 2.2 - 1) < 0.2:
                return clara, clara                                                                       # marcas tribais
            if tropa == 'violeta' and onde == 'peito' and face == 'front':
                d = abs(X - 4) + abs(Y - 7.5)
                if d < 1.6 and (int((X + Y) * 1.5) % 2 == 0): return clara, clara                          # cristal
            if tropa == 'preto' and onde == 'peito' and face in ('front', 'back') and 4 <= Y < 9 and abs(X - 4) > 0.6:
                return (det, None) if (Y - 4) % 1.25 < 0.4 else None                                      # costelas de osso
            if tropa == 'branco' and onde == 'peito' and face == 'front':
                a = math.atan2(Y - 4, X - 4); r = math.hypot(X - 4, Y - 4)
                if 2.3 < r < 3.6 and math.cos(10 * a) > 0.7: return det, det                              # raios
            return None
        def corpo(face):
            def f(X, Y, w, h):
                if face == 'front' and (e := emb(4, 3.6, 1.7, X, Y)): return e
                if face in ('top', 'bottom'): return tom(tun if face == 'top' else PRETO, X, Y, w, h), None
                if 9.2 <= Y < 10.8:                                       # cinto largo
                    if face == 'front' and abs(X - 4) < 1: return (det if tropa != 'amarelo' else cor), clara
                    return tom(PRETO, X, Y, w, h), None
                if face in ('front', 'back'):
                    # faixas cruzadas pretas
                    if Y > 5.6 and (abs((X - 4) - (Y - 7.4) * 1.1) < 0.5 or abs((X - 4) + (Y - 7.4) * 1.1) < 0.5):
                        return tom(PRETO, X, Y, w, h), None
                    dt = detalhe(face, X, Y, w, h, 'peito') or detalhe(face, X, Y, w, h, 'ombro')
                    if dt: return dt
                    if Y >= 10.8: return tom(escurece(tun, .7), X, Y, w, h), None  # barra da túnica
                    return tom(tun, X, Y, w, h), None
                if Y >= 10.8: return tom(escurece(tun, .7), X, Y, w, h), None
                return tom(PRETO if Y > 4 else tun, X, Y, w, h), None
            return f
        for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P['body'], fc, corpo(fc))
        def braco(face):
            def f(X, Y, w, h):
                if face in ('top', 'bottom'): return tom(tun if face == 'top' else PRETO, X, Y, w, h), None
                dt = detalhe(face, X, Y, w, h, 'ombro') if Y < 3 else detalhe(face, X, Y, w, h, 'braco')
                if dt: return dt
                if Y < 3: return tom(tun, X, Y, w, h), None
                if 6.5 <= Y < 10:                                         # braçadeira
                    if abs(Y - 6.7) < 0.25 or abs(Y - 9.8) < 0.25: return cor, cor
                    return tom(escurece(cor, .6), X, Y, w, h), None
                if Y >= 10: return tom(PRETO, X, Y, w, h), None           # luva
                return tom(CINZA, X, Y, w, h), None
            return f
        for a in ('rarm', 'larm'):
            for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P[a], fc, braco(fc))
        def perna(face):
            def f(X, Y, w, h):
                if face == 'bottom': return tom(PRETO, X, Y, w, h), None
                if face == 'top': return tom(CINZA, X, Y, w, h), None
                dt = detalhe(face, X, Y, w, h, 'perna')
                if dt: return dt
                if Y >= 6:                                                # bota alta
                    if abs(Y - 6.2) < 0.25: return cor, cor
                    return tom(PRETO, X, Y, w, h), None
                if face in ('left', 'right') and abs(X - w / 2) < 0.35: return tom(cor, X, Y, w, h), None
                return tom(CINZA, X, Y, w, h), None
            return f
        for a in ('rleg', 'lleg'):
            for fc in ('front', 'back', 'left', 'right', 'top', 'bottom'): t.pintar(P[a], fc, perna(fc))
        mascara(t, P, cor, esc, clara, 'asas')
    t.acabamento()
    return t

def mascara(t, P, cor, esc, clara, tipo):
    """máscara na segunda camada da cabeça (fica por cima do rosto da skin)."""
    def frente(X, Y, w, h):
        olho = (abs(Y - 4.1) < 0.45 and (1.2 < X < 3.0 or 5.0 < X < 6.8))
        if tipo == 'visor':
            if 3.0 <= Y < 5.2:
                if olho or abs(Y - 4.1) < 0.3: return (clara, clara)
                return (borda(X, Y - 3, w, 2.2, cor), None)
            return None
        if tipo == 'asas':
            top = 3.0 - max(0, abs(X - 4) - 2.2) * 0.7
            if top <= Y < 5.3:
                if olho: return ((255, 255, 255), (255, 255, 255))
                return (borda(X, Y - top, w, 5.3 - top, cor), None)
            return None
        # dominó
        if 3.2 <= Y < 5.1 and 0.7 < X < 7.3:
            if olho: return ((255, 255, 255), (255, 255, 255))
            return (borda(X, Y - 3.2, w, 1.9, cor), None)
        return None
    def lado(face):
        def f(X, Y, w, h):
            perto = X > w - 2.2 if face == 'right' else X < 2.2
            lim = (3.0, 5.3) if tipo != 'domino' else (3.2, 5.1)
            if tipo == 'visor': lim = (3.0, 5.2)
            if perto and lim[0] <= Y < lim[1]: return (borda(X, Y - lim[0], w, lim[1] - lim[0], cor), None)
            if tipo == 'visor' and lim[0] <= Y < lim[1]: return (escurece(cor, .7), None)   # o visor dá a volta
            return None
        return f
    t.pintar(P['hat'], 'front', frente)
    t.pintar(P['hat'], 'right', lado('right'))
    t.pintar(P['hat'], 'left', lado('left'))
    if tipo == 'visor':
        t.pintar(P['hat'], 'back', lambda X, Y, w, h: (escurece(cor, .7), None) if 3.0 <= Y < 5.2 else None)

def main():
    for tropa in TROPAS:
        for estilo in ('c', 'd', 'e'):
            for slim in (False, True):
                t = gerar(tropa, estilo, slim)
                nome = 'traje_%s_%s_%s' % (tropa, estilo, 'slim' if slim else 'wide')
                t.img.save(os.path.join(RAIZ, nome + '.png'))
                t.glow.save(os.path.join(RAIZ, nome + '_glow.png'))
    print('ok')

if __name__ == '__main__':
    main()
