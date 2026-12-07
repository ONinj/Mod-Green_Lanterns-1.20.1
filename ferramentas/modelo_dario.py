"""
1.6.0: o uniforme 3D do Dario Vale (o Lanterna Verde de Porto Celeste), em duas versões:

  traje_dario           Lanterna Verde: traje verde e preto com placas em relevo, o emblema da lanterna saltado no
                        peito (brilha), máscara, ombreiras, cinto, luvas brancas e botas.
  traje_dario_parallax  depois de drenar a Bateria Central: o mesmo traje tomado pelo amarelo. Ombreiras douradas
                        em camadas, moldura dourada em volta do emblema (agora amarelo), cinto e manoplas douradas,
                        veios amarelos brilhando pelo traje, máscara com borda dourada.

É uma armadura GeckoLib (ossos armorHead, armorBody, armorRightArm...), vestida pela entidade do Dario por cima da
skin dele (o rosto e o cabelo continuam os da skin).

    python3 ferramentas/modelo_dario.py -> geo/item/armor/traje_dario*.geo.json, textures/item/armor/traje_dario*(.png, _glowmask.png)
"""
import json
import math
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(__file__))
import modelo_necron as base  # noqa: E402

VERDE = (40, 168, 72)
VERDE_ESC = (18, 96, 40)
VERDE_CLARO = (92, 214, 118)
PRETO = (22, 24, 28)
PRETO_CLARO = (46, 50, 58)
BRANCO = (236, 240, 236)
OURO = (232, 184, 52)
OURO_ESC = (150, 108, 24)
OURO_CLARO = (255, 226, 120)
AMARELO = (255, 214, 60)

PARALLAX = False


def tecido(P, c):
    """Textura de tecido técnico: um ruído fino e uma trama em diagonal (o traje não fica liso)."""
    x, y, z = P
    n = base.fbm(x, y, z, 0.9, 3, 2)
    c = base.mistura(base.esc(c, 0.86), c, 0.55 + 0.45 * n)
    if (int((x + y) * 4) + int((z - y) * 4)) % 5 == 0:
        c = base.esc(c, 0.93)
    return c


def veio(P):
    """Os veios amarelos do Parallax correndo pelo traje (onde o ruído forma uma crista fina)."""
    x, y, z = P
    n = base.ruido3(x * 1.0, y * 1.0, z * 1.0, 2.6, 77)
    return abs(n - 0.5) < 0.03


def painel(P, N):
    """Onde o traje é preto: as laterais do tronco e dos braços (o desenho clássico verde no meio)."""
    x, y, z = P
    lado = abs(N[0]) > 0.5
    return lado or abs(x) > 2.7


def p_traje(P, N, f, u, v, w, h):
    x, y, z = P
    preto = painel(P, N)
    c = PRETO if preto else VERDE
    # o costado: um V verde que desce dos ombros
    if N[2] > 0.5 and abs(x) < 3.4 - (24 - y) * 0.12:
        c = VERDE
    c = tecido(P, c)
    # costuras entre o verde e o preto
    if not preto and abs(x) > 2.45 and abs(N[0]) < 0.5:
        c = OURO if PARALLAX else VERDE_ESC
    if PARALLAX and veio(P):
        c = AMARELO
    return base.rgba(c)


def g_traje(P, N, f, u, v, w, h):
    return (255, 255, 255, 255) if PARALLAX and veio(P) else None


def p_placa(P, N, f, u, v, w, h):
    """As placas em relevo (peito, abdômen, joelhos): verde mais claro, com borda escura chanfrada."""
    c = base.mistura(VERDE, VERDE_CLARO, 0.25 + 0.2 * base.fbm(*P, 1.5, 5, 2))
    if N[1] > 0.5:
        c = VERDE_CLARO
    if min(u, 1 - u, v, 1 - v) < 0.12:
        c = base.esc(c, 0.62)
    if PARALLAX and veio(P):
        c = AMARELO
    return base.rgba(c)


def p_preto(P, N, f, u, v, w, h):
    c = tecido(P, PRETO_CLARO if N[1] > 0.5 else PRETO)
    if min(u, 1 - u, v, 1 - v) < 0.1:
        c = base.esc(c, 0.7)
    return base.rgba(c)


def p_ouro(P, N, f, u, v, w, h):
    """Metal dourado: claro em cima, escuro nas bordas, com um brilho de metal que corre pela peça."""
    x, y, z = P
    k = 0.35 + 0.45 * base.fbm(x, y, z, 1.2, 9, 2)
    c = base.mistura(OURO_ESC, OURO, k)
    if N[1] > 0.5:
        c = base.mistura(c, OURO_CLARO, 0.5)
    if abs(math.sin((x + y * 0.6 - z * 0.3) * 1.3)) > 0.96:
        c = OURO_CLARO
    if min(u, 1 - u, v, 1 - v) < 0.1:
        c = base.esc(c, 0.62)
    return base.rgba(c)


def p_emblema(P, N, f, u, v, w, h):
    return base.rgba(AMARELO if PARALLAX else BRANCO)


def g_emblema(P, N, f, u, v, w, h):
    return (255, 255, 255, 255)


def p_luva(P, N, f, u, v, w, h):
    if PARALLAX:
        return p_ouro(P, N, f, u, v, w, h)
    c = base.mistura((200, 204, 200), BRANCO, 0.4 + 0.6 * base.fbm(*P, 0.8, 13, 2))
    if min(u, 1 - u, v, 1 - v) < 0.08:
        c = base.esc(c, 0.8)
    return base.rgba(c)


def p_mascara(P, N, f, u, v, w, h):
    x, y, z = P
    # os buracos dos olhos (o olho da skin aparece por eles: amarelo no Parallax)
    if N[2] < -0.5 and 0.9 < abs(x) < 3.1 and 27.0 < y < 28.1:
        return (0, 0, 0, 0)
    c = VERDE_ESC
    if PARALLAX and (y > 29.0 or y < 26.7 or abs(x) > 4.2):
        c = OURO
    if min(u, 1 - u, v, 1 - v) < 0.08:
        c = base.esc(c, 0.75)
    return base.rgba(c)


def p_bota(P, N, f, u, v, w, h):
    x, y, z = P
    c = tecido(P, VERDE if y > 0.8 else PRETO)
    if N[1] < -0.5:
        c = PRETO
    if abs(N[0]) > 0.5 and y > 0.8:
        c = tecido(P, PRETO)
    return base.rgba(c)


PINTORES = {"traje": p_traje, "placa": p_placa, "preto": p_preto, "ouro": p_ouro, "emblema": p_emblema,
            "luva": p_luva, "mascara": p_mascara, "bota": p_bota}
BRILHOS = {}  # o brilho do GeckoLib apagava o emblema (ficava preto): as cores claras já bastam


def anel(m, osso, c, r, esp, prof, mat, n=14):
    """Um aro (o emblema da lanterna) feito de blocos pequenos, de pé, de frente para -z."""
    for k in range(n):
        a = k / n * math.tau
        x, y = c[0] + math.cos(a) * r, c[1] + math.sin(a) * r
        m.cubo(osso, (x - esp / 2, y - esp / 2, c[2] - prof), (esp, esp, prof), mat, rot=(0, 0, math.degrees(a)), pivo=(x, y, c[2]), D=10)


def traje(nome, parallax):
    global PARALLAX
    PARALLAX = parallax
    D = 8
    m = base.Modelo(nome)
    for o, p in (("armorHead", (0, 24, 0)), ("armorBody", (0, 24, 0)), ("armorRightArm", (-5, 22, 0)), ("armorLeftArm", (5, 22, 0)),
                 ("armorRightLeg", (-1.9, 12, 0)), ("armorLeftLeg", (1.9, 12, 0)), ("armorRightBoot", (-1.9, 12, 0)), ("armorLeftBoot", (1.9, 12, 0))):
        m.osso(o, None, p)

    # ---- máscara ----
    m.cubo("armorHead", (-4.5, 26.5, -4.7), (9, 2.6, 0.7), "mascara", D=12)
    for s in (-1, 1):
        m.cubo("armorHead", (s * 4.25 - 0.3, 26.8, -4.4), (0.6, 2.0, 2.4), "mascara", D=12)
    if parallax:
        # duas pontas douradas subindo das têmporas
        for s in (-1, 1):
            m.cubo("armorHead", (s * 4.4 - 0.3, 28.6, -3.6), (0.6, 2.4, 1.4), "ouro", rot=(-18, 0, -s * 14), pivo=(s * 4.4, 28.6, -3.0), D=10)

    # ---- tronco ----
    m.cubo("armorBody", (-4, 12, -2), (8, 12, 4), "traje", inflar=0.3, D=D)
    # peitoral em duas placas, abdômen em gomos
    for s in (-1, 1):
        x0 = -3.7 if s < 0 else 0.25
        m.cubo("armorBody", (x0, 18.4, -2.75), (3.45, 3.8, 0.55), "placa", D=D)
    for k in range(3):
        for s in (-1, 1):
            x0 = -2.5 if s < 0 else 0.2
            m.cubo("armorBody", (x0, 13.5 + k * 1.45, -2.6), (2.3, 1.05, 0.4), "placa", D=D)
    # o emblema da lanterna saltado no meio do peito
    anel(m, "armorBody", (0, 20.1, -2.75), 1.55, 0.5, 0.5, "emblema")
    m.cubo("armorBody", (-1.9, 22.1, -3.15), (3.8, 0.45, 0.45), "emblema", D=10)
    m.cubo("armorBody", (-1.9, 17.7, -3.15), (3.8, 0.45, 0.45), "emblema", D=10)
    if parallax:
        anel(m, "armorBody", (0, 20.1, -2.9), 2.5, 0.55, 0.4, "ouro", n=18)
        # nervuras douradas nas costelas
        for s in (-1, 1):
            for k in range(3):
                m.cubo("armorBody", (s * 3.9 - 0.25, 15.2 + k * 1.6, -1.9), (0.5, 0.5, 3.8), "ouro", D=10)
    # gola e costas
    m.cubo("armorBody", (-2.6, 23.3, -2.45), (5.2, 0.9, 4.9), "ouro" if parallax else "preto", D=D)
    m.cubo("armorBody", (-0.9, 14.0, 2.25), (1.8, 9.0, 0.45), "placa", D=D)
    # cinto e fivela
    m.cubo("armorBody", (-4.45, 12.0, -2.45), (8.9, 1.25, 4.9), "ouro" if parallax else "preto", D=D)
    m.cubo("armorBody", (-1.0, 12.1, -2.8), (2.0, 1.05, 0.45), "emblema", D=10)

    # ---- braços ----
    for osso, s in (("armorRightArm", -1), ("armorLeftArm", 1)):
        x0 = -8 if s < 0 else 4
        m.cubo(osso, (x0, 12, -2), (4, 12, 4), "traje", inflar=0.28, D=D)
        # luvas com punho
        m.cubo(osso, (x0, 12, -2), (4, 3.6, 4), "luva", inflar=0.45, D=D)
        m.cubo(osso, (x0 - 0.35, 15.4, -2.35), (4.7, 0.95, 4.7), "luva", D=D)
        # ombreira
        if parallax:
            m.cubo(osso, (x0 - 0.9 + (0 if s < 0 else 0.4), 21.4, -2.9), (5.4, 2.8, 5.8), "ouro", rot=(0, 0, -s * 10), pivo=(x0 + 2, 22, 0), D=D)
            m.cubo(osso, (x0 - 0.6 + (0 if s < 0 else 0.2), 19.8, -2.65), (5.0, 1.7, 5.3), "ouro", rot=(0, 0, -s * 14), pivo=(x0 + 2, 21, 0), D=D)
            m.cubo(osso, (x0 + 1.2, 24.0, -0.6), (1.6, 1.8, 1.2), "ouro", rot=(0, 0, -s * 22), pivo=(x0 + 2, 24, 0), D=10)
            # manopla dourada no antebraço
            m.cubo(osso, (x0 - 0.2, 15.0, -2.25), (4.4, 2.4, 4.5), "ouro", D=D)
        else:
            m.cubo(osso, (x0 - 0.4, 22.0, -2.4), (4.8, 2.0, 4.8), "placa", D=D)
            m.cubo(osso, (x0 + (0.1 if s < 0 else 3.6) - 0.15, 16.0, -2.3), (0.45, 5.6, 4.6), "preto", D=D)

    # ---- pernas e botas ----
    for perna, bota, s in (("armorRightLeg", "armorRightBoot", -1), ("armorLeftLeg", "armorLeftBoot", 1)):
        x0 = -3.9 if s < 0 else -0.1
        m.cubo(perna, (x0, 3.2, -2), (4, 8.8, 4), "traje", inflar=0.26, D=D)
        m.cubo(perna, (x0 + 0.3, 5.4, -2.7), (3.4, 2.2, 0.6), "ouro" if parallax else "placa", D=D)
        m.cubo(perna, (x0 + (0 if s < 0 else 3.55) - 0.1, 4.0, -2.2), (0.55, 7.6, 4.4), "ouro" if parallax else "preto", D=D)
        m.cubo(bota, (x0, 0, -2), (4, 4.2, 4), "bota", inflar=0.36, D=D)
        m.cubo(bota, (x0 - 0.35, 3.6, -2.35), (4.7, 0.9, 4.7), "ouro" if parallax else "preto", D=D)
        m.cubo(bota, (x0 + 0.2, 0, -2.75), (3.6, 1.4, 0.8), "ouro" if parallax else "preto", D=D)

    m.salvar(PINTORES, BRILHOS, vis_w=3, vis_h=3.5)
    # o salvar grava como entidade: move para a pasta das armaduras
    for de, para in ((("geo", "entity", nome + ".geo.json"), ("geo", "item", "armor", nome + ".geo.json")),
                     (("textures", "entity", nome + ".png"), ("textures", "item", "armor", nome + ".png")),
                     (("textures", "entity", nome + "_glowmask.png"), ("textures", "item", "armor", nome + "_glowmask.png"))):
        shutil.move(os.path.join(base.RAIZ, *de), os.path.join(base.RAIZ, *para))
    anim = {"format_version": "1.8.0", "animations": {"misc.idle": {"loop": True, "animation_length": 1, "bones": {}}}}
    with open(os.path.join(base.RAIZ, "animations", "item", "armor", nome + ".animation.json"), "w") as f:
        json.dump(anim, f, indent=1)


if __name__ == "__main__":
    traje("traje_dario", False)
    traje("traje_dario_parallax", True)
