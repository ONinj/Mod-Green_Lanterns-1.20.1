"""
1.0.3: o anel exclusivo do Shadow, esculpido junto da estátua (dentro de geo/entity/estatua_base_shadow.geo.json,
no osso "anel_shadow", filho do antebraço direito). Feito no formato do GeckoLib/Bedrock porque lá cada peça pode
girar em qualquer ângulo: o aro é um círculo de verdade (48 pedaços), a cabeça é um disco de 24 lados.

Desenho (da referência do dono): anel de sinete redondo, aro de aço escuro que alarga até a cabeça; nas duas
laterais do aro um painel de esmalte laranja que brilha, com linhas de aço em relevo (tipo circuito) e um ponto;
na cabeça, um disco com aro de aço claro, esmalte laranja e o símbolo dos Lanternas Laranjas em aço.

Fica na parte de baixo da mão (como o anel no jogador), com a cabeça virada para a frente e para baixo, para não
sumir dentro do pedestal (o punho do Shadow está apoiado no selo).

Usado por ferramentas/modelo_estatuas.py (não precisa rodar este arquivo sozinho).
Medidas em pixels do modelo (1 bloco = 16).
"""
import math

# regiões da textura base_shadow.png (256x256) usadas pelo anel
ACO, ACO_CLARO, LUZ, LUZ_QUENTE = (128, 224), (144, 224), (160, 224), (176, 224)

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

RO, RI = 1.05, 0.78         # raio de fora e de dentro do aro
N = 48                       # pedaços do aro
INCLINA = 0                  # a cabeça sai pela ponta da mão, como no jogador


TAMANHO = 1.4               # o anel todo maior que o do jogador (estátua), em volta do centro do aro


class _Escala:
    """Aumenta o anel em volta do centro do aro."""
    def __init__(self, g, c, k):
        self.g, self.c, self.k = g, c, k

    def _p(self, p):
        return tuple(c + (x - c) * self.k for x, c in zip(p, self.c))

    def cubo(self, osso, origem, tam, uv, inflate=0.0, pivo=None, rot=None):
        # UV por face, no meio da região (o "box UV" não funciona bem com peças menores que 1 pixel)
        u, v = uv
        faces = {f: {"uv": [u + 4, v + 8], "uv_size": [6, 6]} for f in ("north", "south", "east", "west", "up", "down")}
        self.g.cubo(osso, self._p(origem), tuple(t * self.k for t in tam), faces, inflate,
                    self._p(pivo) if pivo else None, rot)


def largura(phi):
    """Largura do aro (no eixo do dedo): larga perto da cabeça (phi = 0), fina atrás."""
    return 0.55 + 0.7 * ((1 + math.cos(math.radians(phi))) / 2) ** 1.4


def anel(g, pai, cx, cy, cz):
    """Põe o anel no modelo g, preso ao osso pai, com o centro do aro em (cx, cy, cz)."""
    o = "anel_shadow"
    g.osso(o, pai, (cx, cy, cz), (INCLINA, 0, 0))
    g = _Escala(g, (cx, cy, cz), TAMANHO)
    C = (cx, cy, cz)
    hl = RO * math.tan(math.radians(180 / N)) + 0.012

    def seg(phi, r0, r1, z0, z1, reg):
        # um pedaço tangente, primeiro embaixo do centro (a direção da cabeça), depois girado em volta do eixo Z
        g.cubo(o, (cx - hl, cy - r1, cz + z0), (2 * hl, r1 - r0, z1 - z0), reg, pivo=C, rot=(0, 0, phi))

    # o aro
    for k in range(N):
        phi = k * 360 / N
        w = largura(phi)
        seg(phi, RI, RO, -w / 2, w / 2, ACO)

    # os painéis das laterais (os dois lados do aro, entre a cabeça e as costas do anel)
    for k in range(N):
        phi = k * 360 / N
        a = phi if phi <= 180 else 360 - phi
        if not 28 <= a <= 118:
            continue
        t = (a - 28) / 90.0                   # 0 perto da cabeça, 1 indo para trás
        w = largura(phi)
        if w - 0.26 > 0.08:
            seg(phi, RO, RO + 0.02, -(w / 2 - 0.13), w / 2 - 0.13, LUZ)
        linhas = []
        if t >= 0.46:
            linhas.append(0.0)                                   # a espinha do meio, até as costas
        if 0.04 <= t <= 0.32:
            d = 0.08 + (0.32 - t) * 1.1                          # as diagonais que abrem para a cabeça
            linhas += [-d, d]
        if 0.1 <= t <= 0.8:
            linhas += [-(w / 2 - 0.22), w / 2 - 0.22]            # as linhas que seguem a borda
        for zc in linhas:
            if abs(zc) < w / 2 - 0.14:
                seg(phi, RO + 0.01, RO + 0.045, zc - 0.035, zc + 0.035, ACO_CLARO)
        if abs(t - 0.39) < 0.06:                                  # o ponto, com o miolo quente
            seg(phi, RO + 0.01, RO + 0.05, -0.11, 0.11, ACO_CLARO)
            seg(phi, RO + 0.03, RO + 0.065, -0.05, 0.05, LUZ_QUENTE)

    # a cabeça: um disco de 24 lados virado para baixo (a direção -Y antes de inclinar)
    def disco(r, y0, y1, reg):
        a, b = r * math.cos(math.radians(7.5)), r * math.sin(math.radians(7.5))
        for k in range(12):
            g.cubo(o, (cx - a, y0, cz - b), (2 * a, y1 - y0, 2 * b), reg, pivo=(cx, y0, cz), rot=(0, k * 15, 0))

    base = cy - RO                     # onde o aro encosta na cabeça
    disco(0.72, base - 0.12, base + 0.05, ACO)          # a galeria
    face = base - 0.34
    disco(1.0, face, base - 0.12, ACO)                   # o corpo da cabeça
    disco(0.88, face - 0.025, face, LUZ)                 # o esmalte
    h2 = 1.0 * math.tan(math.radians(7.5)) + 0.012
    for k in range(24):                                  # o aro de aço claro em volta do esmalte
        g.cubo(o, (cx - h2, face - 0.07, cz + 0.86), (2 * h2, 0.07 + 0.04, 0.15), ACO_CLARO, pivo=(cx, face, cz), rot=(0, k * 15, 0))
    # o símbolo dos Lanternas Laranjas, em aço, por cima do esmalte (a linha 0 do desenho fica para -Z: depois de
    # inclinar, é o lado de cima)
    c = 0.096
    for iz, linha in enumerate(SIMBOLO):
        ix = 0
        while ix < 16:
            if linha[ix] == "#":
                j = ix
                while j < 16 and linha[j] == "#":
                    j += 1
                g.cubo(o, (cx + (ix - 8) * c, face - 0.05, cz + (iz - 8) * c), ((j - ix) * c, 0.05, c), ACO_CLARO)
                ix = j
            else:
                ix += 1
    g.cubo(o, (cx - 0.08, face - 0.035, cz - 0.3), (0.16, 0.035, 0.16), LUZ_QUENTE)
