"""
1.0.3: gera o anel exclusivo da estátua do Shadow (modelo 3D no formato do Blockbench / Minecraft Java):

  models/item/ring/anel_shadow.json       o metal (aço escuro, sombreado normal)
  models/item/ring/anel_shadow_luz.json   as partes que brilham (desenhadas com luz cheia, sem sombra)
  textures/item/ring/anel_shadow.png      16x16: aço escuro, aço claro, laranja, laranja quente

Desenho (da referência do dono): anel redondo de sinete, aro grosso que alarga até a cabeça; nas duas laterais um
painel em forma de escudo com esmalte que brilha e linhas de aço em relevo (tipo circuito, com um ponto no meio);
na frente um disco redondo com aro de aço, esmalte laranja brilhando e o símbolo dos Lanternas Laranjas em aço.
O furo do dedo fica no eixo Z, a cabeça em +Y (igual aos outros anéis do mod).

Rodar: python3 ferramentas/modelo_anel_shadow.py
"""
import json
import math
import os

from PIL import Image

RAIZ = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "lanterna")
TEX = "lanterna:item/ring/anel_shadow"

ACO, ACO_CLARO, LUZ, LUZ_QUENTE = (0, 0), (4, 0), (8, 0), (12, 0)

# o mesmo símbolo laranja dos anéis do mod (16x16)
SIMBOLO = """
................
..#..........#..
...#........#...
....#.####.#....
.#...#....#...#.
..#.#.#..#.#.#..
...##..##..##...
....#......#....
....#......#....
....#......#....
.....#....#.....
....#.####.#....
...#........#...
..#..........#..
.#............#.
................
""".split()

B = (8.0, 7.3, 8.0)          # centro do aro
RI, RO = 2.35, 3.1           # raio de dentro e de fora do aro


class Modelo:
    def __init__(self):
        self.metal, self.luz = [], []

    def caixa(self, frm, to, reg, rot=None, nome="peca"):
        u, v = reg
        uv = [u + 0.5, v + 0.5, u + 3.5, v + 3.5]
        e = {"name": nome, "from": [round(a, 4) for a in frm], "to": [round(a, 4) for a in to],
             "faces": {f: {"uv": uv, "texture": "#0"} for f in ("north", "east", "south", "west", "up", "down")}}
        if rot:
            e["rotation"] = {"angle": rot[0], "axis": rot[1], "origin": [round(a, 4) for a in rot[2]]}
        (self.luz if reg in (LUZ, LUZ_QUENTE) else self.metal).append(e)

    def salvar(self):
        for nome, els in (("anel_shadow", self.metal), ("anel_shadow_luz", self.luz)):
            d = {"credit": "Lanterna 1.0.3 - anel exclusivo da estatua do Shadow (ferramentas/modelo_anel_shadow.py)",
                 "texture_size": [16, 16], "textures": {"0": TEX, "particle": TEX}, "elements": els,
                 "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
                             "gui": {"rotation": [35, 30, 0], "scale": [1.45, 1.45, 1.45]}}}
            with open(os.path.join(RAIZ, "models", "item", "ring", nome + ".json"), "w") as f:
                json.dump(d, f, indent=1)
        print("metal:", len(self.metal), "luz:", len(self.luz))


def poligono16(m, cx, cz, r, y0, y1, reg, nome):
    """Um disco de 16 lados deitado no plano XZ: 4 cruzes de barras finas (cantos no círculo), giradas de 22.5 em 22.5."""
    a, b = r * math.cos(math.radians(11.25)), r * math.sin(math.radians(11.25))
    for ang in (0, 22.5, 45, -22.5):
        rot = None if ang == 0 else (ang, "y", (cx, y0, cz))
        m.caixa((cx - a, y0, cz - b), (cx + a, y1, cz + b), reg, rot, nome)
        m.caixa((cx - b, y0, cz - a), (cx + b, y1, cz + a), reg, rot, nome)


def aro(m):
    """16 pedaços tangentes em volta do eixo Z; a largura (em Z) cresce para perto da cabeça."""
    hl = RO * math.tan(math.radians(11.25)) + 0.06
    for k in range(16):
        th = k * 22.5                      # 0 = em cima (+Y), crescendo para +X
        base = 90 * round(th / 90) % 360
        resto = th - 90 * round(th / 90)
        c = math.cos(math.radians(th))
        hw = 0.8 + 0.95 * ((c + 1) / 2) ** 2
        cx, cy, cz = B
        if base == 0:
            frm, to = (cx - hl, cy + RI, cz - hw), (cx + hl, cy + RO, cz + hw)
        elif base == 180:
            frm, to = (cx - hl, cy - RO, cz - hw), (cx + hl, cy - RI, cz + hw)
        elif base == 90:
            frm, to = (cx + RI, cy - hl, cz - hw), (cx + RO, cy + hl, cz + hw)
        else:
            frm, to = (cx - RO, cy - hl, cz - hw), (cx - RI, cy + hl, cz + hw)
        # o ângulo positivo do Minecraft gira +Y para -X; aqui o ângulo cresce de +Y para +X
        m.caixa(frm, to, ACO, None if resto == 0 else (-resto, "z", B), "aro")


def painel(m, s):
    """O painel da lateral (lado s = +1 / -1 em X): escudo de aço, esmalte que brilha e as linhas em relevo."""
    cx, cy, cz = B
    v0, v1 = cy - 1.0, cy + 2.95          # de baixo até embaixo da cabeça
    xo = cx + s * 3.25                     # a face de fora do painel
    hw = lambda v: 0.95 + (1.95 - 0.95) * (v - v0) / (v1 - v0)
    xr = lambda a, b: (min(cx + s * a, cx + s * b), max(cx + s * a, cx + s * b))
    passo = 0.25
    v = v0
    while v < v1 - 1e-6:
        w = hw(v + passo / 2)
        x0, x1 = xr(2.55, 3.25)
        m.caixa((x0, v, cz - w), (x1, v + passo, cz + w), ACO, nome="painel")
        if v0 + 0.25 <= v < v1 - 0.3 and w > 0.55:
            x0, x1 = xr(3.2, 3.27)
            m.caixa((x0, v, cz - w + 0.24), (x1, v + passo, cz + w - 0.24), LUZ, nome="esmalte")
        v += passo
    # as linhas de aço (rasterizadas numa grade fina e juntadas em tiras)
    g = 0.125
    pontoV = v0 + 1.85
    linhas = [((0, v0 + 0.25), (0, pontoV - 0.2))]
    for t in (-1, 1):
        linhas += [((t * 0.22, pontoV + 0.2), (t * 0.95, pontoV + 0.95)),
                   ((t * 0.95, pontoV + 0.95), (t * 0.95, v1 - 0.32)),
                   ((t * 0.42, v0 + 0.45), (t * 0.42, v0 + 1.25)),
                   ((t * 0.42, v0 + 1.25), (t * 1.15, v0 + 1.98)),
                   ((t * 1.15, v0 + 1.98), (t * 1.42, v1 - 0.32))]
    cel = set()
    nu = int(2.2 / g)
    nv = int((v1 - v0) / g)
    for iv in range(nv):
        vv = v0 + (iv + 0.5) * g
        for iu in range(-nu, nu):
            uu = (iu + 0.5) * g
            if abs(uu) > hw(vv) - 0.26 or vv < v0 + 0.24 or vv > v1 - 0.3:
                continue
            for (a, b) in linhas:
                ax, ay = a; bx, by = b
                dx, dy = bx - ax, by - ay
                t = max(0, min(1, ((uu - ax) * dx + (vv - ay) * dy) / (dx * dx + dy * dy)))
                if math.hypot(uu - ax - t * dx, vv - ay - t * dy) <= 0.085:
                    cel.add((iu, iv))
                    break
    x0, x1 = xr(3.2, 3.31)
    for iv in range(nv):
        iu = -nu
        while iu < nu:
            if (iu, iv) in cel:
                j = iu
                while (j, iv) in cel:
                    j += 1
                m.caixa((x0, v0 + iv * g, cz + iu * g), (x1, v0 + (iv + 1) * g, cz + j * g), ACO_CLARO, nome="linha")
                iu = j
            else:
                iu += 1
    # o ponto: um aro de aço com o miolo bem quente
    x0, x1 = xr(3.2, 3.33)
    m.caixa((x0, pontoV - 0.26, cz - 0.26), (x1, pontoV + 0.26, cz + 0.26), ACO_CLARO, nome="ponto")
    x0, x1 = xr(3.25, 3.36)
    m.caixa((x0, pontoV - 0.13, cz - 0.13), (x1, pontoV + 0.13, cz + 0.13), LUZ_QUENTE, nome="ponto_luz")


def cabeca(m):
    cx, cy, cz = B
    y = cy + RO  # 10.4
    poligono16(m, cx, cz, 1.75, y - 0.45, y + 0.15, ACO, "galeria")
    poligono16(m, cx, cz, 2.6, y + 0.15, y + 0.85, ACO, "cabeca")
    topo = y + 0.85
    # o aro de aço em volta do esmalte: 16 pedaços tangentes
    hl = 2.62 * math.tan(math.radians(11.25)) + 0.05
    for k in range(16):
        th = k * 22.5
        base = 90 * round(th / 90) % 360
        resto = th - 90 * round(th / 90)
        if base in (0, 180):
            sg = 1 if base == 0 else -1
            frm, to = (cx - hl, topo, cz + sg * 2.25), (cx + hl, topo + 0.32, cz + sg * 2.62)
        else:
            sg = 1 if base == 90 else -1
            frm, to = (cx + sg * 2.25, topo, cz - hl), (cx + sg * 2.62, topo + 0.32, cz + hl)
        frm, to = tuple(min(a, b) for a, b in zip(frm, to)), tuple(max(a, b) for a, b in zip(frm, to))
        m.caixa(frm, to, ACO_CLARO, None if resto == 0 else (resto, "y", (cx, topo, cz)), "moldura")
    poligono16(m, cx, cz, 2.3, topo, topo + 0.14, LUZ, "esmalte")
    # o símbolo dos Lanternas Laranjas, em aço, por cima do esmalte
    c = 0.235
    for iz, linha in enumerate(SIMBOLO):
        ix = 0
        while ix < 16:
            if linha[ix] == "#":
                j = ix
                while j < 16 and linha[j] == "#":
                    j += 1
                # a coluna 0 fica para -X; a linha 0 fica para -Z (o topo do símbolo para o lado de -Z)
                m.caixa((cx + (ix - 8) * c, topo + 0.14, cz + (iz - 8) * c), (cx + (j - 8) * c, topo + 0.24, cz + (iz - 7) * c),
                        ACO_CLARO, nome="simbolo")
                ix = j
            else:
                ix += 1
    # um miolo quente no meio do símbolo
    m.caixa((cx - 0.2, topo + 0.14, cz - 0.62), (cx + 0.2, topo + 0.2, cz - 0.22), LUZ_QUENTE, nome="miolo")


def textura():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    for x in range(4):
        for y in range(4):
            px[x, y] = (58 + 6 * ((x + y) % 2), 60 + 6 * ((x + y) % 2), 68 + 6 * ((x + y) % 2), 255)
            px[4 + x, y] = (176 + 8 * ((x * 3 + y) % 3), 180 + 8 * ((x * 3 + y) % 3), 190 + 8 * ((x * 3 + y) % 3), 255)
            px[8 + x, y] = (255, 118 + 8 * ((x + y) % 3), 18, 255)
            px[12 + x, y] = (255, 214, 140, 255)
    im.save(os.path.join(RAIZ, "textures", "item", "ring", "anel_shadow.png"))


if __name__ == "__main__":
    m = Modelo()
    aro(m)
    painel(m, 1)
    painel(m, -1)
    cabeca(m)
    m.salvar()
    textura()
