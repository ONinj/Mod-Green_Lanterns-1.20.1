"""
Gera os modelos 3D das estátuas do Hall dos Heróis (formato Bedrock/GeckoLib, abrem no Blockbench):

  geo/entity/estatua_<heroi>.geo.json        o corpo, com a skin do jogador (64x64, mapeamento de skin normal)
  geo/entity/estatua_<heroi>_slim.geo.json   o mesmo com braços finos (skins "Alex")
  geo/entity/estatua_base_<heroi>.geo.json   o pedestal esculpido e os detalhes (anel do Shadow, capa, selo, pizza)
  textures/entity/estatua/base_<heroi>.png   (+ _glowmask) a textura do pedestal e dos detalhes (256x256)

heroi: shadow (ajoelhado, o punho do anel no chão, selando a Morte) e pizzaman (de pé, punho para o alto e uma caixa
de pizza na outra mão).

Rodar na raiz do projeto:  python3 ferramentas/modelo_estatuas.py

Se o dono refizer no Blockbench, salve por cima com o mesmo nome de arquivo e não rode este script de novo.
O corpo e a base usam o MESMO esqueleto (mesmos ossos, pivôs e rotações), por isso os detalhes acompanham a pose.
"""
import json
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import modelo_anel_shadow  # noqa: E402

RAIZ = os.path.join("src", "main", "resources", "assets", "lanterna")
P = 18          # altura do pedestal (pixels do modelo)

# ---------------------------------------------------------------- poses (graus; x negativo = membro para a frente)
POSES = {
    "shadow": dict(quadril=7.4, tronco=(58, 0, 0), cabeca=(-45, 0, 0),
                   arm_r=(-60, 0, -4), forearm_r=(0, 0, 0), arm_l=(-30, 0, 25), forearm_l=(-40, 0, 0),
                   leg_r=(15, 0, 0), shin_r=(75, 0, 0), leg_l=(-80, 0, -4), shin_l=(80, 0, 0)),
    "pizzaman": dict(quadril=12, tronco=(0, 0, 0), cabeca=(-10, 0, 0),
                     arm_r=(-176, 0, -20), forearm_r=(0, 0, 0), arm_l=(-25, 0, 10), forearm_l=(-65, 0, 0),
                     leg_r=(0, 0, -5), shin_r=(0, 0, 0), leg_l=(0, 0, 5), shin_l=(0, 0, 0)),
}


class Geo:
    def __init__(self, nome, tw, th):
        self.nome, self.tw, self.th = nome, tw, th
        self.ossos, self.por = [], {}

    def osso(self, nome, pai=None, pivo=(0, 0, 0), rot=None):
        o = {"name": nome, "pivot": [round(float(x), 4) for x in pivo]}
        if pai:
            o["parent"] = pai
        if rot and any(rot):
            o["rotation"] = [float(x) for x in rot]
        self.ossos.append(o)
        self.por[nome] = o
        return o

    def cubo(self, osso, origem, tam, uv, inflate=0.0, pivo=None, rot=None):
        c = {"origin": [round(float(x), 4) for x in origem], "size": [round(float(x), 4) for x in tam], "uv": uv if isinstance(uv, dict) else list(uv)}
        if inflate:
            c["inflate"] = inflate
        if rot:
            c["pivot"] = [round(float(x), 4) for x in pivo]
            c["rotation"] = [float(x) for x in rot]
        self.por[osso].setdefault("cubes", []).append(c)

    def salvar(self):
        d = {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry." + self.nome, "texture_width": self.tw, "texture_height": self.th,
                            "visible_bounds_width": 4, "visible_bounds_height": 6, "visible_bounds_offset": [0, 2, 0]},
            "bones": self.ossos}]}
        with open(os.path.join(RAIZ, "geo", "entity", self.nome + ".geo.json"), "w") as f:
            json.dump(d, f, indent=1)


def esqueleto(g, heroi, slim=False):
    """Os mesmos ossos no corpo e na base. Coordenadas de jogador (quadril em 12) deslocadas para cima do pedestal."""
    po = POSES[heroi]
    dy = P + po["quadril"] - 12
    Y = lambda y: y + dy
    aw = 3 if slim else 4
    g.osso("root")
    g.osso("figura", "root", (0, Y(12), 0))
    g.osso("tronco", "figura", (0, Y(12), 0), po["tronco"])
    g.osso("cabeca", "tronco", (0, Y(24), 0), po["cabeca"])
    g.osso("arm_r", "tronco", (-5, Y(22), 0), po["arm_r"])
    g.osso("forearm_r", "arm_r", (-4 - aw / 2, Y(18), 0), po["forearm_r"])
    g.osso("arm_l", "tronco", (5, Y(22), 0), po["arm_l"])
    g.osso("forearm_l", "arm_l", (4 + aw / 2, Y(18), 0), po["forearm_l"])
    g.osso("leg_r", "figura", (-1.9, Y(12), 0), po["leg_r"])
    g.osso("shin_r", "leg_r", (-1.9, Y(6), 0), po["shin_r"])
    g.osso("leg_l", "figura", (1.9, Y(12), 0), po["leg_l"])
    g.osso("shin_l", "leg_l", (1.9, Y(6), 0), po["shin_l"])
    return Y, aw


def corpo(heroi, slim):
    g = Geo("estatua_" + heroi + ("_slim" if slim else ""), 64, 64)
    Y, aw = esqueleto(g, heroi, slim)
    # tronco e cabeça (skin: corpo 16,16 · jaqueta 16,32 · cabeça 0,0 · chapéu 32,0)
    g.cubo("tronco", (-4, Y(12), -2), (8, 12, 4), (16, 16))
    g.cubo("tronco", (-4, Y(12), -2), (8, 12, 4), (16, 32), 0.25)
    g.cubo("cabeca", (-4, Y(24), -4), (8, 8, 8), (0, 0))
    g.cubo("cabeca", (-4, Y(24), -4), (8, 8, 8), (32, 0), 0.5)
    # braços em duas partes (ombro e antebraço): a metade de cima e a de baixo da textura do braço
    xr = -4 - aw
    g.cubo("arm_r", (xr, Y(18), -2), (aw, 6, 4), (40, 16))
    g.cubo("arm_r", (xr, Y(18), -2), (aw, 6, 4), (40, 32), 0.25)
    g.cubo("forearm_r", (xr, Y(12), -2), (aw, 6, 4), (40, 22))
    g.cubo("forearm_r", (xr, Y(12), -2), (aw, 6, 4), (40, 38), 0.25)
    g.cubo("arm_l", (4, Y(18), -2), (aw, 6, 4), (32, 48))
    g.cubo("arm_l", (4, Y(18), -2), (aw, 6, 4), (48, 48), 0.25)
    g.cubo("forearm_l", (4, Y(12), -2), (aw, 6, 4), (32, 54))
    g.cubo("forearm_l", (4, Y(12), -2), (aw, 6, 4), (48, 54), 0.25)
    # pernas: coxa e canela
    g.cubo("leg_r", (-3.9, Y(6), -2), (4, 6, 4), (0, 16))
    g.cubo("leg_r", (-3.9, Y(6), -2), (4, 6, 4), (0, 32), 0.25)
    g.cubo("shin_r", (-3.9, Y(0), -2), (4, 6, 4), (0, 22))
    g.cubo("shin_r", (-3.9, Y(0), -2), (4, 6, 4), (0, 38), 0.25)
    g.cubo("leg_l", (-0.1, Y(6), -2), (4, 6, 4), (16, 48))
    g.cubo("leg_l", (-0.1, Y(6), -2), (4, 6, 4), (0, 48), 0.25)
    g.cubo("shin_l", (-0.1, Y(0), -2), (4, 6, 4), (16, 54))
    g.cubo("shin_l", (-0.1, Y(0), -2), (4, 6, 4), (0, 54), 0.25)
    g.salvar()


# regiões da textura da base (256x256)
PEDRA, FRISO, PLACA, PANO, PAPELAO, BRILHO = (0, 0), (0, 128), (0, 192), (0, 224), (128, 224), (192, 224)


def octogono(g, osso, nome, y, lado, alt, uv):
    """Uma camada octogonal (apótema lado/2): duas faixas em cruz e as mesmas giradas 45 graus."""
    r = lado / 2
    s = 2 * r * math.tan(math.radians(22.5))
    for rot in (None, (0, 45, 0)):
        g.cubo(osso, (-r, y, -s / 2), (2 * r, alt, s), uv, pivo=(0, y, 0) if rot else None, rot=rot)
        g.cubo(osso, (-s / 2, y, -r), (s, alt, 2 * r), uv, pivo=(0, y, 0) if rot else None, rot=rot)


def anel(g, Y, aw):
    """O anel no punho direito (na frente dos dedos)."""
    xr = -4 - aw
    g.cubo("forearm_r", (xr + aw / 2 - 1.1, Y(12.6), -2.45), (2.2, 1.3, 0.5), FRISO)
    g.cubo("forearm_r", (xr + aw / 2 - 0.7, Y(12.8), -2.95), (1.4, 0.9, 0.6), BRILHO)


def base(heroi):
    g = Geo("estatua_base_" + heroi, 256, 256)
    Y, aw = esqueleto(g, heroi)
    g.osso("pedestal", "root", (0, 0, 0))
    # o pedestal esculpido: base larga, degrau, corpo, cornija
    octogono(g, "pedestal", "base", 0, 30, 4, PEDRA)
    octogono(g, "pedestal", "degrau", 4, 26, 2, FRISO)
    octogono(g, "pedestal", "corpo", 6, 22, 10, PEDRA)
    octogono(g, "pedestal", "cornija", 16, 26, 2, FRISO)
    # colunas nos cantos do corpo
    for a in range(4):
        ang = math.radians(45 + 90 * a)
        cx, cz = math.cos(ang) * 10.6, math.sin(ang) * 10.6
        g.cubo("pedestal", (cx - 1.2, 6, cz - 1.2), (2.4, 10, 2.4), FRISO)
    # a placa na frente (o texto é escrito pelo jogo)
    g.cubo("pedestal", (-9, 7.5, -11.6), (18, 7.5, 0.6), PLACA)
    g.cubo("pedestal", (-9.6, 7, -11.4), (19.2, 8.5, 0.4), FRISO)
    # o emblema da Tropa atrás (um anel em relevo)
    for i in range(12):
        a = 2 * math.pi * i / 12
        g.cubo("pedestal", (math.cos(a) * 3.2 - 0.6, 11 + math.sin(a) * 3.2 - 0.6, 11.05), (1.2, 1.2, 0.5), FRISO)
    g.cubo("pedestal", (-0.8, 10.2, 11.0), (1.6, 1.6, 0.6), BRILHO)

    # o anel agora é o modelo 3D do anel (desenhado pelo jogo na mão: EstatuaRenderer.Anel)
    if heroi == "shadow":
        # o selo: rachaduras que saem do punho no topo do pedestal, e um círculo em volta
        fx, fz = -6.2, -7.4
        # (menores e sempre dentro do topo do pedestal, que tem uns 12 pixels de raio)
        def dentro(x, z):
            return math.hypot(x, z) <= 11.6

        for i in range(9):
            a = 360 * i / 9 + 13
            comp = 2.6 + (i * 7) % 3 * 0.6
            # GeckoLib gira o eixo X para o ângulo a: a ponta da rachadura fica em (cos, -sen) * comp
            ra = math.radians(a)
            while comp > 1 and not dentro(fx + math.cos(ra) * comp, fz - math.sin(ra) * comp) \
                    or comp > 1 and not dentro(fx + math.cos(ra) * comp, fz + math.sin(ra) * comp):
                comp -= 0.2
            g.cubo("pedestal", (fx, P, fz - 0.2), (comp, 0.15, 0.4), BRILHO, pivo=(fx, P, fz), rot=(0, a, 0))
        for i in range(16):
            a = 2 * math.pi * i / 16
            x, z = fx + math.cos(a) * 2.9, fz + math.sin(a) * 2.9
            if dentro(x, z):
                g.cubo("pedestal", (x - 0.35, P, z - 0.35), (0.7, 0.12, 0.7), BRILHO)
        # a capa em três partes, caindo das costas até o pedestal
        # a capa: deitada sobre as costas curvadas e caindo do quadril até o pedestal
        g.osso("capa_1", "tronco", (0, Y(23.5), 2.2), (4, 0, 0))
        g.cubo("capa_1", (-4.6, Y(12.5), 2.2), (9.2, 11, 0.6), PANO)
        g.osso("capa_2", "capa_1", (0, Y(12.5), 2.2), (-40, 0, 0))
        g.cubo("capa_2", (-5.2, Y(7), 2.2), (10.4, 5.5, 0.6), PANO)
        g.osso("capa_3", "capa_2", (0, Y(7), 2.2), (-22, 0, 0))
        g.cubo("capa_3", (-5.8, Y(2.5), 2.2), (11.6, 4.5, 0.6), PANO)
        # a gola da capa nos ombros
        g.cubo("tronco", (-4.6, Y(22.6), -2.4), (9.2, 1.6, 4.8), PANO)
        # o anel exclusivo dele, na parte de baixo da mão direita (ver modelo_anel_shadow.py)
        modelo_anel_shadow.anel(g, "forearm_r", -4 - aw / 2, Y(12) + 0.25, 0)
    else:
        # a caixa de pizza deitada na mão esquerda
        po = POSES["pizzaman"]
        cancela = -(po["arm_l"][0] + po["forearm_l"][0])
        g.osso("pizza", "forearm_l", (4 + aw / 2, Y(12), 0), (cancela, 0, -po["arm_l"][2]))
        g.cubo("pizza", (4 + aw / 2 - 5, Y(12), -6), (10, 1.6, 10), PAPELAO)
        g.cubo("pizza", (4 + aw / 2 - 2, Y(13.6), -3), (4, 0.15, 4), PANO)
    g.salvar()


def ruido(px, x0, y0, x1, y1, cor, var, veio=None, rnd=random.Random(3)):
    for y in range(y0, y1):
        for x in range(x0, x1):
            d = rnd.randint(-var, var)
            r, gg, b = cor
            if veio and math.sin(x * 0.21 + y * 0.53 + math.sin(y * 0.11) * 3) > 0.94:
                r, gg, b = veio
            px[x, y] = (max(0, min(255, r + d)), max(0, min(255, gg + d)), max(0, min(255, b + d)), 255)


def textura(heroi):
    im = Image.new("RGBA", (256, 256))
    px = im.load()
    if heroi == "shadow":
        ruido(px, 0, 0, 256, 128, (34, 34, 40), 6, (58, 58, 66))      # mármore negro
        ruido(px, 0, 128, 256, 192, (70, 72, 80), 7)                     # friso de prata escura
        ruido(px, 0, 192, 256, 224, (22, 22, 26), 3)                     # placa
        ruido(px, 0, 224, 128, 256, (14, 14, 18), 3)                     # a capa
        ruido(px, 128, 224, 144, 256, (52, 54, 62), 4)                   # o anel: aço escuro
        ruido(px, 144, 224, 160, 256, (176, 182, 194), 6)                # aço claro
        ruido(px, 160, 224, 176, 256, (255, 122, 18), 6)                 # esmalte laranja
        ruido(px, 176, 224, 192, 256, (255, 212, 140), 4)                # o miolo quente
        ruido(px, 192, 224, 256, 256, (44, 44, 52), 4)                   # o selo apagado (a luz vem do glowmask)
    else:
        ruido(px, 0, 0, 256, 128, (226, 224, 218), 7, (190, 188, 184))  # mármore branco
        ruido(px, 0, 128, 256, 192, (214, 170, 64), 10)                  # friso dourado
        ruido(px, 0, 192, 256, 224, (92, 58, 30), 6)                     # placa de bronze
        ruido(px, 0, 224, 128, 256, (200, 198, 194), 7, (168, 166, 162))  # (sem uso desde que a mochila saiu)
        ruido(px, 128, 224, 192, 256, (232, 230, 224), 6)                # a caixa de pizza (mármore claro)
        ruido(px, 192, 224, 256, 256, (240, 255, 240), 8)                # a luz do anel
    pasta = os.path.join(RAIZ, "textures", "entity", "estatua")
    im.save(os.path.join(pasta, "base_" + heroi + ".png"))
    gm = Image.new("RGBA", (256, 256))
    gp = gm.load()
    ruido(gp, 192, 224, 256, 256, (232, 240, 255) if heroi == "shadow" else (240, 255, 240), 10)
    gm.save(os.path.join(pasta, "base_" + heroi + "_glowmask.png"))


NEGROS = ("shadow",)   # heróis com estátua de mármore negro


def marmore_negro():
    """marmore.png (o corpo sem skin) em versão de mármore negro, para o Shadow revelado sem skin."""
    pasta = os.path.join(RAIZ, "textures", "entity", "estatua")
    im = Image.open(os.path.join(pasta, "marmore.png")).convert("RGBA")
    px = im.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, g, b, a = px[x, y]
            if a:
                lum = 0.299 * r + 0.587 * g + 0.114 * b
                v = int(lum * 0.22)
                px[x, y] = (v, v, min(255, v + 5), a)
    im.save(os.path.join(pasta, "marmore_negro.png"))


def marmorizar(heroi):
    """A skin original (ferramentas/skins/HEROI.png) vira uma escultura de mármore: o mesmo desenho, em tons de pedra
    clara com veios e grão. Salva em textures/entity/estatua/HEROI.png (ou HEROI_slim.png se a skin for de braço fino)."""
    src = os.path.join("ferramentas", "skins", heroi + ".png")
    if not os.path.exists(src):
        return
    im = Image.open(src).convert("RGBA")
    px = im.load()
    rnd = random.Random(11)
    out = Image.new("RGBA", im.size)
    op = out.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = 0.299 * r + 0.587 * g + 0.114 * b
            v = (14 + lum * 0.3) if heroi in NEGROS else (92 + lum * 0.63)
            veio = math.sin(x * 0.45 + y * 0.8 + math.sin(y * 0.37 + x * 0.11) * 2.6)
            if heroi in NEGROS:
                v += 22 if veio > 0.93 else 9 if veio > 0.84 else 0   # o mármore negro tem veios claros
            elif veio > 0.93:
                v *= 0.86
            elif veio > 0.84:
                v *= 0.94
            v += rnd.randint(-5, 5)
            op[x, y] = (max(0, min(255, int(v + 3))), max(0, min(255, int(v + 1))), max(0, min(255, int(v - 3))), a)
    slim = px[54, 20][3] == 0 and px[55, 20][3] == 0
    pasta = os.path.join(RAIZ, "textures", "entity", "estatua")
    out.save(os.path.join(pasta, heroi + ("_slim" if slim else "") + ".png"))


if __name__ == "__main__":
    marmore_negro()
    for h in POSES:
        marmorizar(h)
    for h in POSES:
        corpo(h, False)
        corpo(h, True)
        base(h)
        textura(h)
    print("ok")
