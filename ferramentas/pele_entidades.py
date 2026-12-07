"""
1.6.2: as peles das sete entidades em forma de carne (o modelo denso e liso, Pele3D.java).

    python3 ferramentas/pele_entidades.py
      -> textures/entity/pele/<tropa>_pele.png      a pele do corpo (repete sem emenda)
         textures/entity/pele/<tropa>_osso.png      chifres, garras, dentes e presas
         textures/entity/pele/<tropa>_membrana.png  asas, nadadeiras, capuz, franja (mais clara, com veias)
         textures/entity/pele/brilho.png            branco (olhos e veios que brilham; a cor vem do vértice)

Todas são "tileable" (o ruído é feito em frequência, por FFT, então a borda da direita continua na da esquerda).
  verde     Íon        pele de tubarão: verde-mar escuro por cima, mais claro em baixo, manchas e dentículos
  amarelo   Parallax   carapaça de inseto: placas amarelo-ocre com rachaduras escuras e brilho de quitina
  vermelho  Açougueiro couro de touro em carne viva: vermelho-sangue, veias saltadas e cicatrizes
  laranja   Ofidiano   escamas de serpente: losangos laranja com borda escura e centro dourado
  azul      Adara      plumagem: penas azuis em fileiras, com a haste clara
  indigo    Prosélito  pele de lula: índigo liso com cromatóforos (pintinhas) roxas e azuis
  violeta   Predador   couro de lagarto: escamas redondas e saltadas, violeta e magenta
"""
import os
import numpy as np
from PIL import Image

RAIZ = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "lanterna", "textures", "entity", "pele")
N = 512
rng = np.random.default_rng(7)


def ruido(escala, semente):
    """Ruído periódico (sem emenda): ruído branco filtrado em frequência."""
    r = np.random.default_rng(semente).standard_normal((N, N))
    f = np.fft.fft2(r)
    ky = np.fft.fftfreq(N)[:, None]
    kx = np.fft.fftfreq(N)[None, :]
    k = np.sqrt(kx * kx + ky * ky)
    filtro = np.exp(-(k * N / escala) ** 2)
    o = np.real(np.fft.ifft2(f * filtro))
    o -= o.min()
    o /= o.max() + 1e-9
    return o


def mistura(*camadas):
    a = sum(p * c for c, p in camadas)
    a -= a.min()
    return a / (a.max() + 1e-9)


def cor(base, mapa):
    """Pinta um mapa 0..1 numa rampa de cores [(posição, (r,g,b))...]."""
    pos = np.array([p for p, _ in base])
    cs = np.array([c for _, c in base], dtype=float)
    out = np.zeros((N, N, 3))
    for i in range(3):
        out[..., i] = np.interp(mapa, pos, cs[:, i])
    return out


def celulas(n, semente, forma="redonda", desloca=True):
    """Distância à célula mais próxima numa grade periódica (escamas). Devolve (dist 0..1, id da célula)."""
    r = np.random.default_rng(semente)
    yy, xx = np.mgrid[0:N, 0:N] / N * n
    gy, gx = np.floor(yy), np.floor(xx)
    melhor = np.full((N, N), 9.0)
    segundo = np.full((N, N), 9.0)
    ident = np.zeros((N, N))
    jit = r.uniform(0.25, 0.75, (n, n, 2))
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            cy, cx = gy + dy, gx + dx
            iy, ix = (cy % n).astype(int), (cx % n).astype(int)
            off = (ix % 2) * 0.5 if desloca else 0
            py = cy + jit[iy, ix, 0] * (0.4 if forma == "losango" else 1) + (0.3 if forma == "losango" else 0) + off * (forma == "losango")
            px = cx + jit[iy, ix, 1] * (0.4 if forma == "losango" else 1) + (0.3 if forma == "losango" else 0)
            if forma == "losango":
                d = np.abs(yy - py) * 1.4 + np.abs(xx - px)
            else:
                d = np.sqrt((yy - py) ** 2 + (xx - px) ** 2)
            m = d < melhor
            segundo = np.where(m, melhor, np.minimum(segundo, d))
            melhor = np.where(m, d, melhor)
            ident = np.where(m, iy * n + ix, ident)
    celulas.borda = segundo - melhor
    return np.clip(melhor, 0, 1), ident


def veias(semente, escala=10, finas=0.035):
    """Linhas de veia: onde um ruído passa perto de 0.5 (curvas contínuas e periódicas)."""
    v = ruido(escala, semente)
    return np.clip(1 - np.abs(v - 0.5) / finas, 0, 1)


def salvar(nome, rgb, sombra=None):
    a = np.clip(rgb, 0, 255).astype(np.uint8)
    Image.fromarray(a, "RGB").save(os.path.join(RAIZ, nome))


def osso(tinta, semente):
    """Marfim/osso com estrias ao comprido (v) e a ponta mais escura vem do sombreamento do jogo."""
    n = mistura((ruido(60, semente), 0.5), (ruido(8, semente + 1), 0.5))
    estria = (np.sin(np.mgrid[0:N, 0:N][1] / N * np.pi * 2 * 24 + ruido(6, semente + 2) * 6) + 1) / 2
    m = mistura((n, 0.6), (estria, 0.4))
    rgb = cor([(0, (150, 132, 104)), (0.5, (214, 200, 168)), (1, (246, 238, 214))], m)
    return rgb * (0.82 + 0.18 * np.array(tinta) / 255.0)


def pele_ion():
    s = 101
    base = mistura((ruido(4, s), 0.6), (ruido(24, s + 1), 0.3), (ruido(90, s + 2), 0.1))
    manchas = (ruido(14, s + 3) > 0.62).astype(float) * 0.25
    dent = (celulas(64, s + 4)[0] < 0.35).astype(float) * 0.08          # dentículos de tubarão
    m = np.clip(base * 0.8 + manchas + dent, 0, 1)
    pele = cor([(0, (14, 54, 46)), (0.45, (30, 104, 82)), (0.75, (64, 160, 120)), (1, (150, 220, 180))], m)
    memb = cor([(0, (40, 120, 96)), (1, (170, 240, 205))], mistura((ruido(16, s + 5), 0.6), (veias(s + 6, 9), 0.4)))
    return pele, memb, (180, 230, 200)


def pele_parallax():
    s = 202
    d, ident = celulas(9, s, "redonda")
    placa = np.clip(d / 0.7, 0, 1)
    borda = np.clip(1 - celulas.borda / 0.09, 0, 1) ** 1.5               # rachaduras entre as placas (borda de Voronoi)
    borda = np.maximum(borda, veias(s + 9, 18, 0.02) * 0.6)                # rachaduras finas dentro das placas
    var = (ident * 0.6180339) % 1
    m = np.clip(0.55 + 0.25 * var - 0.45 * borda + 0.2 * ruido(40, s + 1) - 0.1, 0, 1)
    brilho = np.clip(1 - placa, 0, 1) ** 3 * 0.25                         # o brilho de quitina no meio de cada placa
    pele = cor([(0, (40, 26, 4)), (0.3, (120, 82, 10)), (0.6, (206, 158, 22)), (0.85, (246, 206, 60)), (1, (255, 240, 150))], np.clip(m + brilho, 0, 1))
    memb = cor([(0, (120, 96, 30)), (0.6, (226, 196, 90)), (1, (255, 246, 200))], mistura((ruido(20, s + 2), 0.5), (veias(s + 3, 7, 0.03), 0.5)))
    return pele, memb, (255, 226, 150)


def pele_acougueiro():
    s = 303
    carne = mistura((ruido(6, s), 0.5), (ruido(30, s + 1), 0.35), (ruido(120, s + 2), 0.15))
    v = np.clip(veias(s + 3, 12, 0.06) * 0.8 + veias(s + 4, 22, 0.04) * 0.6, 0, 1)
    cic = (veias(s + 5, 4, 0.012) > 0.5).astype(float) * 0.5             # cicatrizes
    m = np.clip(carne * 0.85 + v * 0.0, 0, 1)
    pele = cor([(0, (50, 4, 4)), (0.4, (120, 14, 10)), (0.75, (178, 34, 22)), (1, (226, 92, 70))], m)
    pele = pele * (1 - v[..., None] * 0.7) + np.array([60, 0, 20]) * v[..., None] * 0.7
    pele = pele * (1 - cic[..., None] * 0.4) + np.array([236, 160, 140]) * cic[..., None] * 0.4
    memb = cor([(0, (90, 10, 8)), (1, (230, 120, 100))], mistura((ruido(14, s + 6), 0.5), (veias(s + 7, 8), 0.5)))
    return pele, memb, (240, 190, 170)


def pele_ofidiano():
    s = 404
    d, ident = celulas(22, s, "losango")
    esc = np.clip(d / 0.8, 0, 1)
    var = (ident * 0.754877) % 1
    m = np.clip(1 - esc * 0.9 + 0.12 * var + 0.1 * ruido(30, s + 1), 0, 1)
    pele = cor([(0, (40, 12, 0)), (0.35, (150, 54, 4)), (0.7, (236, 120, 20)), (0.9, (255, 186, 60)), (1, (255, 226, 130))], m)
    faixa = (np.sin(np.mgrid[0:N, 0:N][0] / N * np.pi * 2 * 3) > 0.7).astype(float) * 0.3   # faixas escuras ao longo
    pele = pele * (1 - faixa[..., None])
    memb = cor([(0, (150, 60, 10)), (0.6, (250, 150, 50)), (1, (255, 230, 170))], mistura((ruido(18, s + 2), 0.5), (veias(s + 3, 9), 0.5)))
    return pele, memb, (255, 210, 150)


def pele_adara():
    s = 505
    yy, xx = np.mgrid[0:N, 0:N] / N
    n = 16
    fila = (yy * n) % 1                                                   # cada fileira de penas
    desl = ((np.floor(yy * n) % 2) * 0.5 / n)
    col = ((xx + desl) * n) % 1
    pena = np.clip(1 - ((col - 0.5) ** 2 * 3.2 + (fila - 0.15) ** 2 * 1.2), 0, 1)
    haste = np.clip(1 - np.abs(col - 0.5) / 0.035, 0, 1) * (fila > 0.1)
    m = np.clip(pena * 0.85 + 0.15 * ruido(40, s), 0, 1)
    pele = cor([(0, (8, 26, 70)), (0.4, (20, 70, 160)), (0.75, (60, 140, 230)), (1, (170, 220, 255))], m)
    pele = pele * (1 - haste[..., None] * 0.6) + np.array([230, 245, 255]) * haste[..., None] * 0.6
    memb = cor([(0, (40, 100, 190)), (1, (210, 236, 255))], mistura((ruido(10, s + 1), 0.4), (pena, 0.6)))
    return pele, memb, (220, 236, 255)


def pele_proselito():
    s = 606
    liso = mistura((ruido(5, s), 0.6), (ruido(20, s + 1), 0.4))
    d1, _ = celulas(40, s + 2)
    d2, _ = celulas(26, s + 3)
    p1 = np.clip(1 - d1 / 0.22, 0, 1)                                     # cromatóforos
    p2 = np.clip(1 - d2 / 0.18, 0, 1)
    pele = cor([(0, (24, 14, 70)), (0.5, (70, 46, 170)), (1, (140, 120, 240))], liso)
    pele = pele * (1 - p1[..., None] * 0.6) + np.array([170, 60, 200]) * p1[..., None] * 0.6
    pele = pele * (1 - p2[..., None] * 0.5) + np.array([60, 140, 255]) * p2[..., None] * 0.5
    memb = cor([(0, (80, 60, 190)), (1, (220, 210, 255))], mistura((ruido(12, s + 4), 0.5), (veias(s + 5, 8), 0.5)))
    return pele, memb, (220, 210, 255)


def pele_predador():
    s = 707
    d, ident = celulas(30, s)
    bolha = np.clip(1 - d / 0.62, 0, 1) ** 0.7                            # escamas redondas e saltadas
    var = (ident * 0.5698) % 1
    m = np.clip(bolha * 0.75 + var * 0.15 + ruido(36, s + 1) * 0.15, 0, 1)
    pele = cor([(0, (30, 4, 34)), (0.35, (90, 20, 90)), (0.7, (170, 50, 150)), (1, (240, 130, 220))], m)
    listra = (ruido(6, s + 2) > 0.6).astype(float) * 0.35
    pele = pele * (1 - listra[..., None])
    memb = cor([(0, (110, 30, 100)), (0.6, (210, 100, 190)), (1, (255, 210, 245))], mistura((ruido(16, s + 3), 0.5), (veias(s + 4, 9), 0.5)))
    return pele, memb, (255, 200, 240)


PELES = {
    "verde": pele_ion, "amarelo": pele_parallax, "vermelho": pele_acougueiro, "laranja": pele_ofidiano,
    "azul": pele_adara, "indigo": pele_proselito, "violeta": pele_predador,
}

if __name__ == "__main__":
    os.makedirs(RAIZ, exist_ok=True)
    for i, (t, fn) in enumerate(PELES.items()):
        pele, memb, tinta = fn()
        salvar(t + "_pele.png", pele)
        salvar(t + "_membrana.png", memb)
        salvar(t + "_osso.png", osso(tinta, 900 + i))
        print(t)
    Image.new("RGB", (16, 16), (255, 255, 255)).save(os.path.join(RAIZ, "brilho.png"))
