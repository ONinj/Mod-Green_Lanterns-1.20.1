# 1.8.3: o capitulo "Entidades e Arautos" do Guia do Portador (entra antes das Duvidas; rodar de novo substitui).
# Uso (da raiz do repositorio): python3 ferramentas/guia_arautos.py
import json
ARQ = 'src/main/resources/assets/lanterna/guia/guia.json'
K = "key.lanterna."

def pag(tpt, ten, xpt, xen, teclas=None, itens=None, dpt=None, den=None):
    p = {"titulo": {"pt": tpt, "en": ten}, "texto": {"pt": xpt, "en": xen}}
    if teclas: p["teclas"] = teclas
    if itens: p["itens"] = itens
    if dpt: p["dica"] = {"pt": dpt, "en": den}
    return p

ENT = ["minecraft:emerald", "minecraft:glowstone_dust", "minecraft:blaze_powder", "minecraft:gold_ingot",
       "minecraft:heart_of_the_sea", "minecraft:amethyst_shard", "minecraft:pink_petals"]

cap = {"id": "arautos", "icone": "minecraft:nether_star",
 "titulo": {"pt": "Entidades e Arautos", "en": "Entities and Heralds"},
 "resumo": {"pt": "Virar Arauto, os poderes, a barra das entidades, o Sentir, o Setor Proibido e os comandos.",
            "en": "Becoming a Herald, the powers, the entity bar, Sense, the Forbidden Sector and the commands."},
 "paginas": [
  pag("As sete entidades", "The seven entities",
   "Cada emoção tem uma **entidade**, presa dentro da Bateria Central da sua Tropa (entre na **Fonte** para vê-la):\n\n"
   "**Íon** (vontade) · **Parallax** (medo) · **O Açougueiro** (fúria) · **Ofidiano** (avareza) · **Adara** (esperança) · "
   "**O Prosélito** (compaixão) · **O Predador** (amor).\n\n"
   "Fale com ela na Fonte e escolha um caminho:\n"
   "**· Confiança:** a vigília de 15 minutos (e as tarefas da Fonte, se você for de outra cor). Dá **tudo**.\n"
   "**· À força:** a linha de 4 missões (enfraquecer o selo, a Lâmina Quebra-Selo, o Carcereiro, romper). Dá menos.\n"
   "**· Só libertar:** ela vai embora vagar pelo espaço e deixa uma **bênção**.",
   "Each emotion has an **entity**, imprisoned inside its Corps' Central Battery (enter the **Source** to see it):\n\n"
   "**Ion** (will) · **Parallax** (fear) · **The Butcher** (rage) · **Ophidian** (avarice) · **Adara** (hope) · "
   "**The Proselyte** (compassion) · **The Predator** (love).\n\n"
   "Talk to it in the Source and pick a path:\n"
   "**· Trust:** the 15-minute vigil (plus the Source tasks if you're of another color). Gives **everything**.\n"
   "**· By force:** the 4-mission line (weaken the seal, the Seal-Breaker Blade, the Jailer, break it). Gives less.\n"
   "**· Just free it:** it leaves to roam space and grants a **blessing**.",
   itens=ENT,
   dpt="Cansou de esperar o selo ceder? Use **[Romper o selo]**: por 4 minutos o laser nas correntes quebra o selo, mas Guardiões do Selo aparecem.",
   den="Tired of waiting for the seal to give way? Use **[Break the seal]**: for 4 minutes your laser on the chains breaks it, but Seal Guardians appear."),
  pag("O que o Arauto ganha", "What a Herald gets",
   "**· Energia infinita:** o anel nunca descarrega.\n"
   "**· Dois poderes da entidade** ({tecla:key.lanterna.arauto_1} e {tecla:key.lanterna.arauto_2}). Pela confiança, os dois; à força, só o primeiro; a bênção dá o primeiro com espera 3x maior.\n"
   "**· A transformação** ({tecla:key.lanterna.arauto_forma}): você vira a forma de energia da entidade por 2 minutos. Só pela confiança: à força ela recusa e, se insistir, **abandona** você.\n\n"
   "Os poderes: Íon **Muralha / Égide**, Parallax **Onda de Pavor / Pesadelo**, Açougueiro **Fúria Sangrenta / Sangue Ardente**, "
   "Ofidiano **Fome sem Fim / Devorar Vida**, Adara **Luz da Esperança / Renascer**, Prosélito **Salto da Compaixão / Paz**, Predador **Caçada / Laço do Amor**.",
   "**· Infinite energy:** the ring never runs out.\n"
   "**· Two entity powers** ({tecla:key.lanterna.arauto_1} and {tecla:key.lanterna.arauto_2}). By trust, both; by force, only the first; the blessing gives the first with a 3x longer cooldown.\n"
   "**· The transformation** ({tecla:key.lanterna.arauto_forma}): you become the entity's energy form for 2 minutes. Trust only: forced, it refuses and, if you insist, **abandons** you.\n\n"
   "Powers: Ion **Wall / Aegis**, Parallax **Wave of Dread / Nightmare**, Butcher **Blood Fury / Burning Blood**, "
   "Ophidian **Endless Hunger / Devour Life**, Adara **Light of Hope / Rebirth**, Proselyte **Leap of Compassion / Peace**, Predator **The Hunt / Bond of Love**.",
   teclas=[K + "arauto_1", K + "arauto_2", K + "arauto_forma"]),
  pag("A barra das entidades", "The entity bar",
   "À **direita** da barra de itens aparece a barra das entidades (a do anel continua à esquerda):\n\n"
   "**[entidade]** {tecla:key.lanterna.arauto_escolher} · **[poder 1]** {tecla:key.lanterna.arauto_1} · **[poder 2]** {tecla:key.lanterna.arauto_2} · "
   "**[transformação]** {tecla:key.lanterna.arauto_forma} · **[Sentir]** {tecla:key.lanterna.arauto_sentir}\n\n"
   "A espera aparece enchendo o slot; o que a sua entidade não dá fica com um **×**.\n\n"
   "Tem mais de uma entidade? {tecla:key.lanterna.arauto_escolher} abre **Suas Entidades**: clique numa para usar os poderes e a forma dela. "
   "Ali também fica o **tamanho da forma**, de **0,25x a 8x** (todos os jogadores veem igual, e a câmera do F5 se afasta junto).",
   "To the **right** of the hotbar sits the entity bar (the ring's stays on the left):\n\n"
   "**[entity]** {tecla:key.lanterna.arauto_escolher} · **[power 1]** {tecla:key.lanterna.arauto_1} · **[power 2]** {tecla:key.lanterna.arauto_2} · "
   "**[transformation]** {tecla:key.lanterna.arauto_forma} · **[Sense]** {tecla:key.lanterna.arauto_sentir}\n\n"
   "Cooldowns fill the slot; what your entity doesn't grant shows an **×**.\n\n"
   "Have more than one entity? {tecla:key.lanterna.arauto_escolher} opens **Your Entities**: click one to use its powers and form. "
   "The **form size** is there too, from **0.25x to 8x** (every player sees the same, and the F5 camera pulls back with it).",
   teclas=[K + "arauto_escolher", K + "arauto_1", K + "arauto_2", K + "arauto_forma", K + "arauto_sentir"],
   itens=["minecraft:nether_star", "minecraft:ender_eye"]),
  pag("Sentir", "Sense",
   "Só para Arautos: {tecla:key.lanterna.arauto_sentir} faz você **sentir** onde estão as sete entidades e os outros Arautos por **1 minuto**. "
   "Abra o mapa estelar ({tecla:key.lanterna.star_map}) para vê-los andando ao vivo:\n\n"
   "**· presa:** na Fonte, no planeta da Tropa dela\n"
   "**· com um Arauto:** onde o Arauto está\n"
   "**· vagando:** nadando pelo espaço\n"
   "**· outros Arautos:** com o nome em cima\n\n"
   "Depois, **3 minutos** de espera.",
   "Heralds only: {tecla:key.lanterna.arauto_sentir} lets you **sense** where the seven entities and the other Heralds are for **1 minute**. "
   "Open the star map ({tecla:key.lanterna.star_map}) to watch them move live:\n\n"
   "**· imprisoned:** in the Source, on its Corps' planet\n"
   "**· with a Herald:** wherever the Herald is\n"
   "**· roaming:** swimming through space\n"
   "**· other Heralds:** with their name above\n\n"
   "Then a **3-minute** cooldown.",
   teclas=[K + "arauto_sentir", K + "star_map"]),
  pag("O Setor Proibido", "The Forbidden Sector",
   "Além de todos os planetas fica o **Setor Proibido**, o centro do universo: uma galáxia de poeira com estrelas e mini sóis, e no meio o **Portão das Entidades**.\n\n"
   "Só **Arautos** veem o setor no mapa estelar e passam pelo portão; os outros são empurrados para longe. "
   "Escolha o setor no mapa e ligue o piloto automático: o salto no hiperespaço leva uns **35 segundos**.\n\n"
   "Atravesse o portão para chegar à **Dimensão das Entidades**: morros e vales sob um céu estrelado, com sete biomas, um por entidade "
   "(Campos da Fúria, Desfiladeiro da Cobiça, Ermo do Medo, Selva da Vontade, Bosque da Esperança, Vale da Compaixão, Jardim do Amor). "
   "As **sete entidades** passeiam gigantes, cada uma no seu bioma. Voe bem alto para voltar ao espaço.",
   "Beyond every planet lies the **Forbidden Sector**, the center of the universe: a dust galaxy with stars and mini suns and, in the middle, the **Gate of the Entities**.\n\n"
   "Only **Heralds** see the sector on the star map and pass the gate; everyone else is pushed away. "
   "Pick the sector on the map and turn on the autopilot: the hyperspace jump takes about **35 seconds**.\n\n"
   "Cross the gate to reach the **Entities' Dimension**: hills and valleys under a starry sky, with seven biomes, one per entity "
   "(Fields of Rage, Canyon of Greed, Wastes of Fear, Jungle of Will, Grove of Hope, Vale of Compassion, Garden of Love). "
   "The **seven entities** roam, gigantic, each in its own biome. Fly very high to return to space.",
   teclas=[K + "star_map"],
   dpt="Chegue perto e ela olha para você, ruge e, perto demais, dá o bote (só um susto).",
   den="Get close and it looks at you, roars and, too close, lunges (just a scare)."),
  pag("Comandos", "Commands",
   "**/lantern arauto** · mostra quem é Arauto de cada entidade.\n"
   "**/lantern arauto tamanho <vezes>** · muda o tamanho da sua forma (0,25 a 8).\n\n"
   "Só operadores:\n"
   "**/lantern arauto definir <jogador> <entidade> [confianca|forca]** · faz o jogador Arauto da entidade (se ela era de outro, passa para este).\n"
   "**/lantern arauto remover <jogador> <entidade>** · tira o vínculo; a entidade volta para a prisão.\n"
   "**/lantern arauto prender <entidade>** · prende a entidade de novo na Bateria.\n\n"
   "Entidades: verde, amarelo, vermelho, laranja, azul, indigo, violeta.",
   "**/lantern arauto** · shows who is the Herald of each entity.\n"
   "**/lantern arauto tamanho <times>** · changes your form size (0.25 to 8).\n\n"
   "Operators only:\n"
   "**/lantern arauto definir <player> <entity> [confianca|forca]** · makes the player the entity's Herald (if it belonged to someone else, it moves over).\n"
   "**/lantern arauto remover <player> <entity>** · removes the bond; the entity goes back to its prison.\n"
   "**/lantern arauto prender <entity>** · imprisons the entity in the Battery again.\n\n"
   "Entities: verde, amarelo, vermelho, laranja, azul, indigo, violeta."),
 ]}

d = json.load(open(ARQ, encoding='utf-8'))
cs = [c for c in d["capitulos"] if c["id"] != "arautos"]
i = next((k for k, c in enumerate(cs) if c["id"] == "duvidas"), len(cs))
cs.insert(i, cap)
d["capitulos"] = cs
json.dump(d, open(ARQ, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print("ok", [c["id"] for c in cs])
