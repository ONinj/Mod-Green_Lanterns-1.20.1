"""
0.60.6: a prisão das entidades emocionais: um caixão de pedra gigante, entalhado e rachado, como o do epílogo da Noite
Mais Densa nos quadrinhos. Fica no meio da área da prisão de cada Fonte; as correntes de energia (na cor da Tropa) e o
emblema são desenhados pelo mod (client/entidades/PrisaoCliente.java). As rachaduras brilham na cor da Tropa (máscara).

    python3 ferramentas/modelo_prisao.py -> geo/entity/prisao_caixao.geo.json, textures/entity/prisao_caixao(.png, _glowmask.png)

Medidas: 1 unidade do modelo = 1/16 de bloco; o mod desenha com escala 8 (o caixão fica com ~36 x 24 x 54 blocos).
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import modelo_necron as base  # noqa: E402

PEDRA = (112, 116, 124)
PEDRA_ESC = (58, 60, 68)
PEDRA_CLARA = (150, 154, 162)
FERRO = (70, 66, 64)


def racha(P, esc=9.0, s=5):
    """Rachaduras: onde o ruído 'em crista' fica fino."""
    x, y, z = P
    n = base.ruido3(x * 1.0, y * 1.0, z * 1.0, esc, s)
    m = base.ruido3(x * 1.3 + 50, y * 1.3, z * 1.3, esc * 0.55, s + 7)
    return abs(n - 0.5) < 0.018 or abs(m - 0.5) < 0.012


def pedra(P, N, f, u, v, w, h):
    x, y, z = P
    n = base.fbm(x, y, z, 6.0, 3, 4)
    c = base.mistura(PEDRA_ESC, PEDRA, 0.35 + 0.65 * n)
    # manchas e desgaste
    if base.fbm(x + 30, y, z, 14.0, 9, 2) > 0.66:
        c = base.mistura(c, PEDRA_ESC, 0.4)
    borda = min(u, 1 - u, v, 1 - v)
    if borda < 0.02:
        c = base.esc(c, 0.7)
    if N[1] > 0.5:
        c = base.mistura(c, PEDRA_CLARA, 0.15)
    if racha(P):
        c = (20, 22, 26)
    return base.rgba(c)


def pedra_brilho(P, N, f, u, v, w, h):
    return (255, 255, 255, 255) if racha(P) else None


def entalhe(P, N, f, u, v, w, h):
    """Os painéis em relevo: pedra mais clara com sulcos em espiral (as escrituras da prisão)."""
    x, y, z = P
    c = base.mistura(PEDRA, PEDRA_CLARA, 0.3 + 0.4 * base.fbm(x, y, z, 5.0, 11, 3))
    a = (x + y * 0.7 + z * 0.4) * 0.9
    if abs(math.sin(a) * math.cos((x - z) * 0.6)) > 0.93:
        c = base.esc(c, 0.55)
    if racha(P, 7.0, 13):
        c = (20, 22, 26)
    return base.rgba(c)


def entalhe_brilho(P, N, f, u, v, w, h):
    return (255, 255, 255, 255) if racha(P, 7.0, 13) else None


def ferro(P, N, f, u, v, w, h):
    x, y, z = P
    c = base.mistura(FERRO, (120, 110, 100), 0.3 * base.fbm(x, y, z, 2.0, 21, 2))
    if min(u, 1 - u, v, 1 - v) < 0.15:
        c = base.esc(c, 0.7)
    return base.rgba(c)


def caixao():
    m = base.Modelo("prisao_caixao")
    m.osso("root")
    m.osso("caixa", "root", (0, 0, 0))
    W, H, L = 72, 44, 108         # largura (x), altura (y), comprimento (z)
    x0, z0 = -W / 2, -L / 2
    # o corpo, em blocos grandes (para a textura não esticar)
    for i in range(4):
        m.cubo("caixa", (x0, 6, z0 + i * L / 4), (W, H - 12, L / 4), "pedra", D=2)
    # a base escalonada e a tampa
    m.cubo("caixa", (x0 - 3, 0, z0 - 3), (W + 6, 3, L + 6), "pedra", D=2)
    m.cubo("caixa", (x0 - 1.5, 3, z0 - 1.5), (W + 3, 3, L + 3), "pedra", D=2)
    m.osso("tampa", "caixa", (0, H - 6, 0))
    m.cubo("tampa", (x0 - 1.5, H - 6, z0 - 1.5), (W + 3, 3, L + 3), "pedra", D=2)
    m.cubo("tampa", (x0 + 2, H - 3, z0 + 2), (W - 4, 3, L - 4), "pedra", D=2)
    m.cubo("tampa", (x0 + 8, H, z0 + 8), (W - 16, 2, L - 16), "entalhe", D=2)
    # pilares nos cantos, com anéis de ferro
    for sx in (-1, 1):
        for sz in (-1, 1):
            px, pz = sx * (W / 2 - 2.5), sz * (L / 2 - 2.5)
            m.cubo("caixa", (px - 4, 3, pz - 4), (8, H - 3, 8), "pedra", D=2)
            for k in range(4):
                m.cubo("caixa", (px - 4.6, 8 + k * 9, pz - 4.6), (9.2, 1.6, 9.2), "ferro", D=3)
    # painéis entalhados em relevo nas laterais e nas pontas, com moldura
    for sx in (-1, 1):
        for i in range(3):
            zc = z0 + 14 + i * 32
            m.cubo("caixa", (sx * (W / 2) - (1.5 if sx > 0 else 0), 11, zc), (1.5, H - 24, 24), "entalhe", D=2)
            for a, b in (((0, 11), (1.8, 1.2)), ((0, H - 14), (1.8, 1.2))):
                m.cubo("caixa", (sx * (W / 2) - (1.8 if sx > 0 else 0), b[1] and a[1] or 11, zc - 1), (1.8, 1.2, 26), "pedra", D=3)
    for sz in (-1, 1):
        for i in range(2):
            xc = x0 + 10 + i * 30
            m.cubo("caixa", (xc, 11, sz * (L / 2) - (1.5 if sz > 0 else 0)), (22, H - 24, 1.5), "entalhe", D=2)
    # o aro do emblema na frente (+z, voltado para a ponte): um anel em degraus
    n = 24
    for k in range(n):
        a = k / n * math.tau
        cx, cy = math.cos(a) * 15, 24 + math.sin(a) * 15
        m.cubo("caixa", (cx - 2, cy - 2, L / 2 - 0.5), (4, 4, 3), "ferro", D=3)
    # fileiras de rebites
    for sx in (-1, 1):
        for k in range(14):
            m.cubo("caixa", (sx * (W / 2) - (0.8 if sx > 0 else -0.0) - (0 if sx > 0 else 0.0), 8, z0 + 6 + k * 7.2), (0.8, 1.2, 1.2), "ferro", D=4)
            m.cubo("caixa", (sx * (W / 2) - (0.8 if sx > 0 else 0.0), H - 10, z0 + 6 + k * 7.2), (0.8, 1.2, 1.2), "ferro", D=4)
    # lascas e pedaços quebrados nas quinas (a prisão é velha)
    for k in range(14):
        a = k * 2.399
        px, pz = math.cos(a) * (W / 2 + 4), math.sin(a) * (L / 2 + 4)
        m.cubo("root", (px - 2, 0, pz - 2), (3 + k % 3, 1.5 + (k % 4), 3 + (k * 7) % 3), "pedra", D=2)
    m.salvar({"pedra": pedra, "entalhe": entalhe, "ferro": ferro}, {"pedra": pedra_brilho, "entalhe": entalhe_brilho}, vis_w=10, vis_h=6)
    lava(m)


def lava(m):
    """0.60.8: o brilho das rachaduras como lava/energia correndo, na cor de cada Tropa: duas fases (a e b) que o mod
    alterna devagar. Fundo escuro da cor, miolo brilhante e os pontos mais quentes quase brancos."""
    from PIL import Image
    import modelo_entidades as ent
    rects = m._rects()
    pos = m._empacotar(rects, 1024)
    for tropa, (cor, escura, clara) in ent.CORES.items():
        for fase, off in (("a", 0.0), ("b", 37.0)):
            img = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
            px = img.load()
            for i, (c, o, t, mat, D) in enumerate(m.cubos):
                if mat not in ("pedra", "entalhe"):
                    continue
                for f in base.FACES:
                    x, y, w, h = pos[(i, f)]
                    for yy in range(h):
                        for xx in range(w):
                            P, N = m._ponto(o, t, f, (xx + 0.5) / w, (yy + 0.5) / h)
                            if not (racha(P) if mat == "pedra" else racha(P, 7.0, 13)):
                                continue
                            # o calor corre ao longo da rachadura: ruído que muda entre as fases
                            k = base.fbm(P[0] + off, P[1] * 1.7 + off * 0.5, P[2] + off, 2.2, 31, 3)
                            if k > 0.62:
                                c2 = base.mistura(clara, (255, 255, 255), (k - 0.62) / 0.38)
                            elif k > 0.4:
                                c2 = base.mistura(cor, clara, (k - 0.4) / 0.22)
                            else:
                                c2 = base.mistura(escura, cor, k / 0.4)
                            px[x + xx, y + yy] = base.rgba(c2, 255)
            img.save(os.path.join(base.RAIZ, "textures", "entity", "prisao_lava_%s_%s.png" % (tropa, fase)), optimize=True)
        print("lava", tropa)


if __name__ == "__main__":
    caixao()
