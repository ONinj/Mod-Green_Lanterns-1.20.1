"""
1.6.0: a prisão de uma entidade depois que ela sai (libertada pela confiança ou tomada à força): o mesmo caixão de
pedra, agora quebrado e desligado. A tampa partiu em dois (um pedaço torto em cima, o outro caído encostado no lado),
a frente tem um rombo onde ficava o selo (o aro de ferro do emblema partido em volta), os pilares da frente estão
quebrados, as correntes estão caídas no chão (ferro escuro, sem energia) e há escombros espalhados.

    python3 ferramentas/modelo_prisao_quebrada.py -> geo/entity/prisao_caixao_quebrado.geo.json, textures/entity/prisao_caixao_quebrado.png

Mesmas medidas do caixão inteiro (modelo_prisao.py): 1 unidade = 1/16 de bloco, desenhado com escala 8 (1 unidade =
meio bloco no mundo).
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import modelo_necron as base  # noqa: E402
import modelo_prisao as inteira  # noqa: E402

FERRO_VELHO = (52, 48, 46)


def pedra(P, N, f, u, v, w, h):
    c = inteira.pedra(P, N, f, u, v, w, h)
    # sem energia: a pedra fica mais apagada e as rachaduras, só escuras
    r, g, b, a = c
    return (int(r * 0.82), int(g * 0.82), int(b * 0.85), a)


def entalhe(P, N, f, u, v, w, h):
    r, g, b, a = inteira.entalhe(P, N, f, u, v, w, h)
    return (int(r * 0.8), int(g * 0.8), int(b * 0.84), a)


def quebra(P, N, f, u, v, w, h):
    """As faces partidas: pedra crua, mais clara e granulada (onde a pedra se abriu)."""
    x, y, z = P
    n = base.fbm(x, y, z, 2.0, 41, 3)
    c = base.mistura((84, 86, 92), (138, 140, 146), n)
    if base.fbm(x + 9, y, z, 1.2, 43, 2) > 0.7:
        c = base.esc(c, 0.6)
    return base.rgba(c)


def ferro(P, N, f, u, v, w, h):
    x, y, z = P
    c = base.mistura(FERRO_VELHO, (96, 80, 66), 0.45 * base.fbm(x, y, z, 1.5, 51, 3))   # ferrugem
    if min(u, 1 - u, v, 1 - v) < 0.18:
        c = base.esc(c, 0.65)
    return base.rgba(c)


def vazio(P, N, f, u, v, w, h):
    x, y, z = P
    return base.rgba(base.mistura((8, 8, 12), (26, 24, 30), base.fbm(x, y, z, 6.0, 61, 2)))


def h(*v):
    """Número pseudoaleatório fixo (0..1) para os escombros."""
    return base._h(*v)


def elos(m, osso, a, b, chao=None):
    """Uma corrente de ferro caída entre a e b (elos alternando deitado/em pé)."""
    dx, dy, dz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
    comp = math.sqrt(dx * dx + dy * dy + dz * dz)
    if comp < 1:
        return
    n = max(1, int(comp / 3.6))
    ang = math.degrees(math.atan2(dx, dz))
    incl = math.degrees(math.atan2(dy, math.hypot(dx, dz)))
    for i in range(n):
        t = (i + 0.5) / n
        cx, cy, cz = a[0] + dx * t, a[1] + dy * t, a[2] + dz * t
        # um pouco torta, como se tivesse caído
        cx += math.sin(i * 1.7 + a[0]) * 0.5
        if i % 2 == 0:
            tam = (2.2, 0.8, 4.2)
        else:
            tam = (0.8, 2.2, 4.2)
        o = (cx - tam[0] / 2, cy - (tam[1] / 2 if chao is None else 0), cz - tam[2] / 2)
        m.cubo(osso, o, tam, "ferro", rot=(-incl, ang, (i * 23) % 40 - 20), pivo=(cx, cy, cz), D=3)


def caixao():
    m = base.Modelo("prisao_caixao_quebrado")
    m.osso("root")
    m.osso("caixa", "root", (0, 0, 0))
    W, H, L = 72, 44, 108
    x0, z0 = -W / 2, -L / 2
    # o corpo: os três quartos de trás inteiros
    for i in range(3):
        m.cubo("caixa", (x0, 6, z0 + i * L / 4), (W, H - 12, L / 4), "pedra", D=2)
    # o quarto da frente: só as bordas ficaram (o rombo é onde ficava o selo)
    zf = z0 + 3 * L / 4
    m.cubo("caixa", (x0, 6, zf), (W, 9, L / 4), "pedra", D=2)                          # a soleira
    m.cubo("caixa", (x0, 15, zf), (18, H - 21, L / 4), "pedra", D=2)                   # parede esquerda
    m.cubo("caixa", (x0 + W - 15, 15, zf), (15, H - 27, L / 4), "pedra", D=2)          # parede direita, mais baixa
    m.cubo("caixa", (x0 + 18, 15, zf), (7, 11, L / 4 - 6), "quebra", D=2)               # lascas na borda do rombo
    m.cubo("caixa", (x0 + W - 22, 15, zf), (7, 6, L / 4 - 9), "quebra", D=2)
    m.cubo("caixa", (x0 + 18, 26, zf), (4, 9, L / 4 - 10), "quebra", D=2)
    # o escuro de dentro, visto pelo rombo
    m.cubo("caixa", (x0 + 3, 7, z0 + 3), (W - 6, H - 14, L - 8), "vazio", D=1)
    # a base escalonada
    m.cubo("caixa", (x0 - 3, 0, z0 - 3), (W + 6, 3, L + 6), "pedra", D=2)
    m.cubo("caixa", (x0 - 1.5, 3, z0 - 1.5), (W + 3, 3, L + 3), "pedra", D=2)
    # a tampa partida: o pedaço de trás torto em cima
    m.osso("tampa", "caixa", (0, H - 6, 0))
    m.cubo("tampa", (x0 - 1.5, H - 6, z0 - 6), (W + 3, 3, L * 0.55), "pedra", rot=(-5, 7, 3), pivo=(0, H - 6, z0), D=2)
    m.cubo("tampa", (x0 + 2, H - 3, z0 - 3), (W - 4, 3, L * 0.5), "pedra", rot=(-5, 7, 3), pivo=(0, H - 6, z0), D=2)
    m.cubo("tampa", (x0 + 2, H - 3, z0 + L * 0.47 - 3), (W - 4, 3, 2), "quebra", rot=(-5, 7, 3), pivo=(0, H - 6, z0), D=2)
    # o pedaço da frente caiu e ficou encostado no lado direito
    m.cubo("tampa", (W / 2 + 4, 0, z0 + L * 0.45), (3, W * 0.9, L * 0.42), "pedra", rot=(0, 0, 18), pivo=(W / 2 + 4, 0, 0), D=2)
    m.cubo("tampa", (W / 2 + 7, 2, z0 + L * 0.5), (2, W * 0.7, L * 0.3), "entalhe", rot=(0, 0, 18), pivo=(W / 2 + 4, 0, 0), D=2)
    # pilares: os de trás inteiros; os da frente quebrados ao meio, com a ponta caída no chão
    for sx in (-1, 1):
        for sz in (-1, 1):
            px, pz = sx * (W / 2 - 2.5), sz * (L / 2 - 2.5)
            alto = H - 3 if sz < 0 else (H - 3) * (0.45 if sx < 0 else 0.6)
            m.cubo("caixa", (px - 4, 3, pz - 4), (8, alto, 8), "pedra", D=2)
            m.cubo("caixa", (px - 4, 3 + alto - 1, pz - 4), (8, 1.2, 8), "quebra", D=2) if sz > 0 else None
            for k in range(4):
                if 8 + k * 9 < alto and not (sz > 0 and k == 1):
                    m.cubo("caixa", (px - 4.6, 8 + k * 9, pz - 4.6), (9.2, 1.6, 9.2), "ferro", D=3)
            if sz > 0:
                resto = H - 3 - alto
                ox = px + sx * 10
                m.cubo("root", (ox - 4, 0, pz + 6), (8, 8, resto), "pedra", rot=(0, sx * 25, 0), pivo=(ox, 0, pz + 6), D=2)
                m.cubo("root", (ox - 4.6, 2, pz + 9), (9.2, 9.2, 1.6), "ferro", rot=(0, sx * 25, 0), pivo=(ox, 0, pz + 6), D=3)
    # painéis entalhados nas laterais (só onde a parede ficou)
    for sx in (-1, 1):
        for i in range(3):
            zc = z0 + 14 + i * 32
            if zc > zf - 6:
                continue
            m.cubo("caixa", (sx * (W / 2) - (1.5 if sx > 0 else 0), 11, zc), (1.5, H - 24, 24), "entalhe", D=2)
    m.cubo("caixa", (x0 + 10, 11, z0 - 1.5), (22, H - 24, 1.5), "entalhe", D=2)
    m.cubo("caixa", (x0 + 40, 11, z0 - 1.5), (22, H - 24, 1.5), "entalhe", D=2)
    # o aro do emblema, partido: os pedaços que ficaram em volta do rombo e os que caíram
    n = 24
    for k in range(n):
        a = k / n * math.tau
        cx, cy = math.cos(a) * 15, 24 + math.sin(a) * 15
        fica = (math.cos(a) < -0.55 and cy < 34) or (math.cos(a) > 0.7 and cy < 24) or cy < 11
        if fica:
            m.cubo("caixa", (cx - 2, cy - 2, L / 2 - 0.5), (4, 4, 3), "ferro", D=3)
        elif k % 2 == 0:
            gx, gz = cx * 1.3 + (h(k, 1) - 0.5) * 10, L / 2 + 6 + h(k, 2) * 22
            m.cubo("root", (gx - 2, 0, gz - 2), (4, 3, 4), "ferro", rot=(0, h(k, 3) * 90, 0), pivo=(gx, 0, gz), D=3)
    # escombros na frente (de onde a parede saiu) e em volta
    for k in range(34):
        frente = k < 22
        if frente:
            px = (h(k, 4) - 0.5) * (W + 10)
            pz = L / 2 + 2 + h(k, 5) ** 1.5 * 34
        else:
            a = k * 2.399
            px, pz = math.cos(a) * (W / 2 + 5), math.sin(a) * (L / 2 + 5)
        sx_, sy_, sz_ = 2 + h(k, 6) * 7, 1.5 + h(k, 7) * (5 if frente else 3), 2 + h(k, 8) * 6
        m.cubo("root", (px - sx_ / 2, 0, pz - sz_ / 2), (sx_, sy_, sz_), "pedra" if k % 3 else "quebra",
               rot=(h(k, 9) * 16 - 8, h(k, 10) * 90, h(k, 11) * 16 - 8), pivo=(px, 0, pz), D=2)
    # as correntes caídas: de cada argola no chão até a parede do caixão, deitadas no chão, e pedaços pendurados
    # (o mesmo desenho das correntes de energia em Prisao.correntes(), em unidades do modelo: 2 por bloco)
    S = 2.0
    for i in (-1, 0, 1):
        z1, z2 = i * 15 + 11, i * 15 - 11
        for (ax, az, bx, bz) in ((-36, z1 + 6, -18.8, z1), (36, z2 - 6, 18.8, z2)):
            sx = 1 if ax > 0 else -1
            elos(m, "root", (ax * S, 0.3, az * S), ((bx + sx * 3.5) * S, 0.3, bz * S), chao=True)
            # um pedaço ainda pendurado na quina de cima, caindo pela lateral
            elos(m, "root", ((bx - sx * 0.2) * S, (H - 4), bz * S), ((bx + sx * 1.2) * S, 10, (bz + 1.5) * S))
    for i in (-1, 1):
        z1, z2 = i * 8 - 11, i * 8 + 11
        for (ax, az, bx, bz) in ((-36, z1 - 6, -18.8, z1), (36, z2 + 6, 18.8, z2)):
            sx = 1 if ax > 0 else -1
            elos(m, "root", (ax * S, 0.3, az * S), ((bx + sx * 3.5) * S, 0.3, bz * S), chao=True)
    # as compridas (dos pilares): caíram em zigue-zague no chão dos dois lados
    for s in (-1, 1):
        px = s * 9 * S
        pts = [(s * 27 * S, 0.3, -34 * S), (s * 23 * S, 0.3, -12 * S), (s * 25 * S, 0.3, 10 * S), (s * 22 * S, 0.3, 30 * S)]
        for a, b in zip(pts, pts[1:]):
            elos(m, "root", a, b, chao=True)
        # uma ponta ainda em cima da tampa torta
        elos(m, "tampa", (px, H - 2, -26 * S), (px + s * 4, H - 2, -6 * S))
    m.salvar({"pedra": pedra, "entalhe": entalhe, "ferro": ferro, "quebra": quebra, "vazio": vazio}, {}, vis_w=12, vis_h=7)


if __name__ == "__main__":
    caixao()
