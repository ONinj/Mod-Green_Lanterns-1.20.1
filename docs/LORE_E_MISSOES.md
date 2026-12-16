# Lore, missões, construtos e afinidade (0.12.0)

## Planetas (nomes do mod, características da lore)
| Planeta | Tropa | Na lore | Raça | Boss | Minério | Drop do boss |
|---|---|---|---|---|---|---|
| Odym | Azul | Lumeris | Aelínos | Morrow | Pérola do Amanhã | Lágrima de Aurora |
| Oa | Verde | Veridia | Veltari + Guardiões do Universo | Vigia Partido | Jade Estelar | Núcleo de Vontade |
| Okaara | Laranja | Aurumvex | Ghallos | Mammok | Âmbar da Posse | Âmbar Primordial |
| Ysmault | Vermelho | Kharuun | Brakkari | Vorgath | Ira Bruta | Coração de Vorgath |
| Zamaron | Violeta | Selenaar | Zaëlith | Nyrielle | Cristal Devoto | Coração de Nyrielle |
| Korugar | Amarelo | Nyxkor | Skrell'Vath | Thessara | Fragmento de Pavor | Coroa de Pavor |
| Nok | Índigo | Tal'Eun | Ves'Kai | Penitente Sem Rosto | Lágrima Índigo | Coração do Penitente |
| Ryut | Preto | Umbrall | Silentes + O Coletor | Devorador de Ecos | Obsidiana do Fim | Núcleo do Fim |
| Gênese | Branco | Gênese (escondido) | Brotos | O Nulo | — | Fragmento Primordial |

Cada planeta tem:
- uma **base** em X 0, Z 0, com a Forja do Espectro, a bateria da Tropa, o líder do povo e 3 alvos de treino;
- uma **arena** em X 120, Z 0, com o Altar do Desafio.

Em Oa, a base é a cidadela: Bateria Central gigante, Instrutor Veltari (Mestre Toran) e os três Guardiões do Universo. Em Gênese ficam o Altar da Vida (0, 0) e a rachadura do Nulo (0, −24).

## Como ser escolhido na Terra
Além dos rituais de cada Tropa (`/lantern rituals`), há dois caminhos novos:

| Caminho | Como funciona |
|---|---|
| O Chamado | Conquistas de peso chamam a atenção dos anéis: diamante, Nether, encantar, curar aldeão zumbi, fortaleza, vara de blaze, Olho do Fim, herói da vila, caçador de monstros, Wither e Dragão. A cada 3 conquistas da lista, um anel aleatório escolhe você. A lista e o número ficam no config. |
| O Anel Caído | Uma cratera de meteoro na Terra, com uma coluna de fumaça para achar de longe. No meio, dentro da casca do meteoro, um baú guarda o Anel Apagado. Fabrique uma Bateria Cinzelada, coloque no chão e clique nela com o anel: a bateria se parte e o anel escolhe uma Tropa ao acaso. Ele chega com só 10% de carga. |

- A cratera aparece em `/locate structure lanterna:anel_caido`, e o cartógrafo (nível Aprendiz) vende o Mapa do Anel Caído.
- Receita da Bateria Cinzelada: tijolos de pedra cinzelados, fragmento de ametista, lingotes de ferro e uma lanterna no meio.
- As baterias de cada Tropa também têm receita (aparecem no livro de receitas quando você pega um anel).

## Depois de escolhido
- Todo anel novo leva o portador no piloto automático até o planeta da sua Tropa (o Preto vai para Ryut). Essa primeira viagem não gasta carga.
- Em cada planeta das Tropas mora um **Guardião Emissário**: ninguém precisa ir a Oa para começar a lore.
- A linha principal começa no planeta da sua Tropa e dá a volta pelos outros. No seu próprio planeta você não junta minério nem forja: o anel já é seu. Só ganha o respeito do povo e vence o boss (o drop entra na fusão).

## Quando o Lanterna morre
- A bateria sempre fica onde você morreu. Ela não some com o tempo e não queima.
- Com 50% de carga ou mais, o anel volta sozinho para a sua mão, mas gasta 25% da carga. O que sobra dá para voltar e buscar a bateria (ou recarregar na bateria da base do seu planeta).
- Com menos de 50%, o anel não tem força para voltar e fica no chão junto com a bateria.
- O anel Branco sempre volta. Com a regra `keepInventory` ligada, nada cai.
- A mensagem no chat diz as coordenadas e o mundo onde a bateria ficou.

## Tropas inimigas
Os povos tomam o lado da Tropa do seu planeta. Lanternas de Tropas inimigas são atacados e ninguém faz trocas com eles até conquistarem o respeito daquele povo. Os líderes e os Guardiões conversam com todos.

| Tropa | Inimigos |
|---|---|
| Verde | Amarelo, Vermelho, Laranja, Preto |
| Amarelo | Verde, Azul, Vermelho, Laranja, Preto |
| Vermelho | Verde, Amarelo, Azul, Laranja, Preto |
| Azul | Amarelo, Vermelho, Laranja, Preto |
| Violeta | Laranja, Preto |
| Índigo | Laranja, Preto |
| Laranja | todos menos o Branco |
| Preto | todos |

## Linha de missões
1. **Início** (cada Tropa tem a sua):
   - O anel verde leva o jogador para Oa no piloto automático. As outras Tropas mostram o caminho no HUD.
   - Depois: falar com o líder, treinar construtos nos alvos e se apresentar aos Guardiões em Oa.
2. **O Caminho do Branco**: Odym → Oa → Okaara → Ysmault → Zamaron → Korugar → Nok. Em cada planeta:
   - viajar até ele;
   - ganhar o respeito da raça;
   - minerar 8 minérios;
   - derrotar o boss;
   - forjar o anel.
3. **Gênese**: juntar os 7 anéis e os 7 drops (Gênese aparece), fundir o Anel Branco no Altar da Vida e derrotar o Nulo.
4. **Opcional**: O Silêncio de Ryut (Coletor, Devorador de Ecos, Anel Preto), oferecida pelos Guardiões. A Patrulha (Ecos) pode ser repetida e é oferecida pelo Instrutor.

## Fabricar anéis
- **Anel Vazio**: receita na bancada com 4 diamantes, 4 Méritos e 1 lingote de netherite. Também é recompensa de cada boss na linha principal, e os Veltari o vendem.
- **Forja do Espectro**: Anel Vazio + drop do boss + 4 minérios do planeta, mais o ritual da emoção (10 s perto da forja):

| Planeta | Ritual |
|---|---|
| Odym | céu aberto, de noite ou na chuva, com a vida cheia |
| Oa | ter vencido o Vigia Partido |
| Okaara | 16 lingotes de ouro e ninguém num raio de 32 blocos |
| Ysmault | vida pela metade ou menos |
| Zamaron | outro jogador ou um bicho domado perto |
| Korugar | 10 s na escuridão sem fugir |
| Nok | nenhum animal pacífico morto nos últimos 3 dias do jogo |
| Ryut | 2 corações ou menos |

- Com o drop do boss da **sua** Tropa na mão, a forja melhora a bateria: o anel passa a ter 50% a mais de carga.
- Cada boss derrota dá **2 drops**: um para a forja e outro para o Altar da Vida.
- O Anel Branco **não** é mais escolhido por ritual (o Totem): só nasce da fusão.

## Teclas
| Tecla | O que faz |
|---|---|
| Z (segurar) | roda de construtos |
| X | usa o construto escolhido |
| Alt+1..4 | presets (na roda, passe o mouse e aperte 1–4 para gravar) |
| M | Diário do Lanterna (missões, povos, afinidade) |
| J | mapa estelar |

## Construtos
| Categoria | Construtos |
|---|---|
| Ataque | Laser do Punho (segurar), Punho Gigante, Rajada, Martelo Gigante, Lâminas Giratórias |
| Controle | Jaula, Mão Gigante |
| Defesa | Parede, Escudo-Bolha |
| Utilidade | Picareta (segurar), Ponte, Gancho |

- Alguns construtos só liberam com o nível de afinidade (o diário mostra quais).
- **Força** = afinidade × Tropa. A afinidade vai de 1,0 a 2,0. A Tropa multiplica por 1,5 no Branco, 1,35 no Preto e 1,0 nas outras.

## Bônus do anel (com o anel ligado e com carga)
| Nível de afinidade | Fome | Cura | Soco (mão vazia) | Construtos |
|---|---|---|---|---|
| Desconfiado | +1 comida a cada 20 s | ½ coração a cada 12 s | +1,5 | ×1,0 |
| Tolerante | a cada 17 s | a cada 10 s | +2,5 | ×1,2 |
| Aceito | a cada 14 s | a cada 8 s | +3,5 | ×1,4 |
| Confiável | a cada 11 s | a cada 6 s | +4,5 | ×1,6 |
| Vinculado | a cada 8 s | a cada 4 s | +5,5 | ×1,8 |
| Uno com o anel | a cada 5 s | a cada 2 s | +6,5 | ×2,0 |

- Cada cura gasta 1 de carga. O soco e os construtos ainda multiplicam por 1,35 no Preto e 1,5 no Branco.
- O multiplicador dos construtos vale para o dano e para a força (empurrão, duração).

## Afinidade (aceitação do anel)
- Fica gravada no próprio anel e cresce com o tempo de anel ligado, os construtos e as missões.
- Níveis: Desconfiado, Tolerante, Aceito, Confiável, Vinculado, Uno com o anel.
- No nível Desconfiado o anel às vezes hesita.

## Comandos de teste
| Comando | O que faz |
|---|---|
| `/lantern mission <id>` | começa uma missão |
| `/lantern affinity <pontos>` | soma afinidade (24000 = nível máximo) |
| `/lantern respect <raça> <valor>` | soma respeito com a raça |
| `/lantern genesis` | revela Gênese |
| `/lantern rebuild` | constrói de novo a base e a arena do planeta onde você está, na próxima vez que chegar perto |
| `/lantern reset` | zera anel e lore |

## Trocar os modelos
- Raças e bosses: `geo/entity/<nome>.geo.json`, `textures/entity/<nome>.png` (+ `_glowmask.png`) e `animations/entity/<nome>.animation.json`.
- Animações: `misc.idle`, `move.walk`, `attack.strike` e as extras de cada boss.
- O Guardião do Universo (`guardiao`) e o Alvo de Treino (`alvo_treino`) foram feitos por código; dá para trocar pelos seus, com os mesmos nomes de arquivo.
- Ossos que o mod mexe:
  - Brakkari `chifre_1..6`
  - Skrell'Vath `mascara_lider`
  - Veltari `body` (reverência)
  - Zaëlith `fio_de_luz`
  - Penitente `rosto_1..8`
  - Nyrielle `orbita_1..6`
  - Devorador `cabeca_*`
  - Guardião `halo`


---

# 0.13 — Tropas vivas, naves e nível

## Nível e postos (separado da afinidade)
- XP vem de: piratas (30), capitães (250), Lanternas inimigos (60, oficial 120), bosses (400), Ecos (10), outros hostis (2), naves destruídas (200; Capitânia 1200), saquear destroços (25), primeira visita a um planeta (150) e missões/contratos.
- Nível 1 a 50. Cada nível custa 100 + 40×nível de XP (~54 mil no total).
- A cada 5 níveis: +1 coração. Construtos e voo gastam 1% menos carga por nível (até 40%). Força dos construtos e do soco: +1% por nível.
- Postos (recompensa ao subir):
  | Nível | Posto | Presente |
  |---|---|---|
  | 10 | Patrulheiro | insígnia + nave Lanceira |
  | 20 | Oficial | insígnia + nave Patrulha |
  | 30 | Veterano | insígnia + 3 núcleos propulsores + 8 diamantes |
  | 40 | Guarda de Honra | insígnia + 16 Méritos |
- O HUD do anel mostra nível, barra de XP e posto.

## Ordem livre das missões
- Cada anel só pode ser forjado a partir de um nível: Odym 5, Oa 8, Okaara 12, Ysmault 16, Zamaron 20, Korugar 25, Nok 30, Ryut 32, Gênese 35.
- Fale com o Guardião ou o líder de qualquer planeta liberado para pegar a linha dele, na ordem que quiser.
- Sem nenhum planeta liberado, o diário passa um "treino" (subir até o nível pedido) usando contratos e encontros.

## Contratos (missões secundárias)
- Onde pegar: no Quadro de Contratos da base do planeta da **sua** Tropa, ou no **painel (console) dentro da sua nave**. Os quadros de outras Tropas e as naves de outros donos não abrem. O Lanterna Branco usa os contratos de Oa.
- 4 contratos novos por dia, até 3 ativos. Tipos: caçar piratas, derrubar um capitão (com uma nave pirata estacionada que dá para roubar), limpar Ecos, invasores, resgatar um Lanterna ferido, entrega para outro planeta e derrubar uma nave pirata.
- O alvo aparece quando você chega a 110 blocos do local.
- Se faltarem alvos vivos para terminar (um caiu num buraco, morreu na lava, foi morto por outro bicho), chegam reforços a cada 30 s enquanto você estiver perto.
- Alvos mortos por aliados ou por outra coisa perto de você (até 96 blocos) também contam.
- **Desistir** de um contrato destrói o local (some com os alvos, a fogueira e os destroços) e coloca um contrato novo no mesmo espaço do quadro, em outro lugar.

## Lanternas NPC e Tropas inimigas
- 18 espécies com 3 corpos (padrão, grande e pequeno), cada uma com Tropa preferida.
- Lanternas voam, atiram raios do anel, criam martelos e escudos. Os da sua Tropa ajudam na briga; os de Tropas inimigas atacam.
- Piratas usam pistolas de plasma; capitães são mais fortes e deixam o Blaster de Capitão.
- Mercadores aparecem nos cargueiros e fazem trocas.

## Naves
- Tipos: Lanceira (1 lugar), Patrulha, Cargueiro, Pirata e Capitânia Pirata, além de destroços para saquear.
- Item de nave: clique num bloco para colocar. Nave sem dono: monte nela para tomar e ganhar a Chave da Nave.
- Controles pilotando: W/A/S/D e mouse, Espaço sobe, **C** desce, Ctrl turbo, **X** atira, **B** abre/fecha a porta, **H** abre o hangar (Capitânia).
- **Shift + clique** na nave: entra no interior. Clique na porta externa da sala para sair (o alçapão do chão foi tirado).
- Blocos do interior:
  | Bloco | O que faz |
  |---|---|
  | Console (painel) | contratos da sua Tropa |
  | Holomapa | abre o mapa estelar |
  | Estação de recarga | enche o anel (qualquer Tropa); depois espera 5 min |
  | Cadeira | clique para sentar, Shift levanta |
  | Armário | guarda 27 itens |
  | Beliche | renascer na nave, cura um pouco e, se for noite lá fora, passa a noite |
  | Luz do teto | clique liga/desliga |
- Destroços não são sólidos: dá para andar por dentro deles; clique neles para saquear.
- Fragmento de Casco na mão + clique: conserta a nave.
- A nave viaja com quem está dentro entre a Terra, o espaço e os planetas.

## Mapa estelar (J)
- Campo de busca acima da lista: procure pelo nome do planeta, pelo tipo (gelado, vulcânico, oceânico...) ou pela Tropa (verde, amarelo...). Funciona em português e inglês. Enter escolhe o primeiro resultado e centraliza o mapa nele; a busca olha bem mais longe que a lista normal.

## Encontros no espaço
- Voando no espaço às vezes aparecem: piratas, a Capitânia pirata (nível 25+), patrulhas da sua Tropa, patrulhas inimigas, cargueiros e destroços.

## Prova da Emoção (nível 50)
- Junte 3000 pontos da emoção da sua Tropa (Verde: lutar ferido; Amarelo: espalhar medo; Vermelho: causar dano; Azul: curar e estar com aliados; Laranja: coletar; Índigo: ver outros se curarem; Violeta: estar perto de quem protege; Preto: mortes por perto), derrote 3 capitães piratas e fale com o Guardião do seu planeta.
- Recompensa: o anel passa a se recarregar da sua própria emoção (um pouco o tempo todo e mais quando você sente a emoção da Tropa).

## Novos comandos de teste
| Comando | O que faz |
|---|---|
| `/lantern xp <n>` | soma XP |
| `/lantern spawn <species> [role= corps= outfit= skin= officer corrupted]` | cria um NPC |
| `/lantern encounter <pirate\|flagship\|patrol\|enemy\|freighter\|wreck>` | força um encontro |
| `/lantern interior` | entra na nave mais próxima |
| `/lantern contracts` | abre o quadro de contratos |

## Limitações conhecidas
- A cor das faixas e luzes do interior vem da região da sala (cada Tropa tem a sua).
- O Armário só abre e fecha (não guarda itens).
- O interior é uma dimensão separada: lá fora o mundo continua sem você.
- Os bosses não ficam mais fortes com o nível; a dificuldade vem dos níveis pedidos para forjar.


---

# 0.14 — Cidades das Tropas, piloto automático da nave e mira travada

## Cidades das Tropas
- Em cada planeta de Tropa, **150 blocos ao norte da base**, fica a cidade da Tropa (construída quando você chega perto).
- No centro, a **Bateria Central** gigante no formato da bateria da Tropa: lanterna (Verde), torre de lâminas (Amarelo), braseiro (Vermelho), farol (Azul), relicário (Laranja), drusa (Violeta), caveira (Preto) e o Cajado da Compaixão (Índigo, em Nok).
- Em volta: Salão da Tropa (norte, com o quadro de contratos, console e holomapa), alojamento (leste, beliches, armários e recarga), campo de treino (oeste, forja, bateria e alvos), pouso de naves (sul), quatro torres de vigia, ruas iluminadas e muralha com portões.
- Seis Lanternas da Tropa moram lá (dois oficiais).

## Missões por posto
- **Patrulha de setores** (a partir de Patrulheiro, nível 10): passe por 3 setores do espaço longe do planeta da Tropa e derrube 2 naves piratas (elas aparecem nos setores). 900 XP.
- **Exploração** (a partir de Oficial, nível 20): pouse num planeta que você nunca visitou. 1200 XP.
- Aparecem como contratos extras no quadro da sua Tropa.

## Piloto automático da nave
- Dentro da nave, abra o **holomapa**, escolha o destino e clique em **Levar a nave até lá**.
- A nave sai de onde estava e viaja sozinha (8 a 120 s, conforme a distância). Durante a viagem a porta fica fechada.
- Ao chegar, saia pela porta: você e a nave estão no destino.

## Trava de mira (Tab)
- **Tab** trava a mira no inimigo mais perto do centro da tela; a câmera segue o alvo suavemente e aparece uma mira com nome, distância e vida.
- Tab de novo solta; solta sozinha se o alvo morrer, ficar longe ou sumir de vista.

## Outras mudanças
- Laser do punho mais fino, com pulsos correndo, e contínuo (a repetição da tecla reiniciava o feixe).
- Cargueiro e Capitânia: todas as portas da parede de fora saem da nave; portas lado a lado viram portas duplas.


---

# 0.15 — Cidade completa, Palácio dos Guardiões e Técnicas dos Capitães

## Cidade da Tropa (substitui a da 0.14, no mesmo lugar: 150 blocos ao norte da base)
- 128 x 128 blocos, mesma planta em todas as Tropas com os materiais de cada uma; muralha, 4 portões, torres nos cantos.
- **Praça** com a Bateria Central gigante, fontes e bancos.
- **Quartel-General** (3 andares): térreo com o Oficial de Contratos e o quadro; 1º andar sala de briefing; 2º andar sala do Comandante (varanda para a praça). Em Oa, o **Arauto** leva ao Palácio.
- **Mercado**: barracas (Intendente, Cartógrafo, Relíquias) e lojas (Armeiro, Boticário).
- **Hangar** (Engenheiro-chefe e Estaleiro), **Enfermaria** (Médica), **Arquivo** (Arquivista), **Celas** (Carcereiro), **Academia e arena** (Instrutor), **6 casas** com interior, guardas e cidadãos.

## Lojas (pagas em Méritos) e reputação
- Cada cidade tem reputação própria: Desconhecido, Conhecido (50), Respeitado (150), Herói (300). Mais reputação, mais itens nas lojas (naves no Estaleiro, blaster de capitão no Armeiro, Anel Vazio nas Relíquias...).
- Lanternas de Tropas inimigas da cidade entram, mas lojas e quem dá missões não atendem.

## Missões dos NPCs ("!" no nome)
- Cadeia de 3 missões com história: Comandante (sabotagem no hangar), Engenheiro (peças e teste de voo pelos anéis no céu), Médica (Ecos, ingredientes, resgate), Arquivista (registros, planeta novo, setores), Instrutor (disciplina, duelo, simulação), Carcereiro (fuga e o chefe da fuga).
- Diárias de cada um e pedidos dos cidadãos. Até 4 missões da cidade ao mesmo tempo.

## Palácio dos Guardiões (Oa)
- Ilha flutuante a 320 blocos ao norte da cidade de Oa, ligada a ela por uma ponte de luz. Só entra quem foi chamado (nível 30).
- Portão com as 7 emoções (só o verde aceso), pátio com estátuas, Grande Salão com o Conselho nos tronos, Câmara da Bateria Primordial (recarrega o anel), biblioteca, observatório, celas, 6 alas de Capitães e o Campo de Provas.
- Conselho: Ancião Varo, Ancião Selun (biblioteca), Anciã Miraeth, Ancião Dorvek, Anciã Ilyss.
- Linha: O Chamado de Oa (nível 30) → Diante do Conselho → provações → A Guarda de Honra (nível 40 e 2 provações: equipa 3 técnicas).

## Técnicas (tela: O · teclas: Y, U, I)
| Técnica | Capitão | Requisitos | Provação |
|---|---|---|---|
| Olhar do Anel | Aurith Tal | nível 30, 2 bosses | achar 3 relíquias no palácio |
| Bastião | Ilith Vey | nível 32, 4 bosses | derrotar 12 Ecos no Campo de Provas |
| Onda de Vontade | Drevan Kael | nível 35, 5 bosses | derrotar 12 piratas no Campo de Provas |
| Salto de Dobra | Lumiae Sorn | nível 38, Gênese revelado | passar pelos 5 anéis no céu |
| Armadura de Construto | Brakhul | nível 42, 7 bosses | vencer o duelo contra Brakhul |
| Comando | Qiri Nox | nível 45, Prova da Emoção iniciada | lidere aliados contra 6 invasores |

# 0.15.1 — Alvos garantidos nas missões de derrotar

Auditoria automática de todas as missões de "derrotar N" (contratos de piratas, Ecos, invasores e capitão; cadeias
da cidade; provas do Palácio; Prova da Emoção; Patrulha; destruir alvos de treino). Três casos podiam travar:

- **Patrulha** (8 Ecos sem lugar marcado): o planeta só deixa uns 3 Ecos por perto, então faltavam alvos.
- **Prova da Emoção** (3 capitães piratas sem lugar marcado): nada fazia capitães aparecerem.
- **Destruir alvos de treino** na base: os alvos não voltavam se faltassem.

Agora (`mission/AlvosGarantidos`): para cada objetivo de derrotar que ainda falta e não tem quem cuide dele, se houver
menos alvos vivos num raio de 48 blocos do que o necessário (até 4 por vez), chegam os que faltam a 16–26 blocos do
jogador, em chão firme (aviso "Alvos se aproximando"). Repete a cada 20 s enquanto faltar. Os alvos de treino voltam
perto da base. Contratos, cidade e Palácio continuam com os próprios reforços.

# 0.15.2 — Juramento da Guarda de Honra

- Os Guardiões do Conselho ficam 4 blocos acima do chão do Grande Salão; a pé não dava para alcançá-los, então
  "Apresente-se à Anciã Miraeth" não concluía. Agora cada trono tem uma escadinha de 3 degraus na frente. Mundos que
  já têm o Palácio recebem os degraus sozinhos quando o jogador chega perto.
- Aceitar uma missão de "fale com X" direto do próprio X conta a conversa na hora (antes era preciso clicar de novo).
- A Guarda de Honra agora é oferecida só pela Miraeth (o Varo também mostrava a missão, mas ela pede a Miraeth).

# 0.16 — Equilíbrio para multiplayer

**Defesa pelo nível** (vale contra tudo): a cada nível o Lanterna ganha vida, armadura e dureza.

| Nível | Vida | Armadura | Dureza |
|---|---|---|---|
| 1 | 20 | 0 | 0 |
| 10 | 26 | 1,5 | 1 |
| 25 | 38 | 4 | 2,5 |
| 50 | 58 | 8 | 5 |

**Jogador contra jogador** (`combate/Equilibrio`):
1. Poderes do anel (construtos, técnicas, tiros de plasma, soco com o anel) passam 40% do dano; armas comuns passam inteiras.
2. Resistência contra jogadores: 0,5% por nível de quem apanha (25% no 50).
3. Diferença de nível: 1,5% por nível (entre -40% e +25%).
4. Depois da armadura, um golpe tira no máximo 30% da vida máxima: acabou o hit kill.

Medido no jogo (martelo de construto, mesmo nível): antes matava com 1 golpe a partir do nível 25; agora são 4–5 golpes.

Tudo ajustável em `config/lanterna-common.toml`, seção `[combate]` (inclui `pvp_mesma_tropa` para desligar o fogo amigo
entre jogadores da mesma Tropa). Ao subir de nível, o chat mostra a defesa nova.

# 0.17 — Guildas e conquista de planetas

**Guilda** (`/guild`): `create <nome>` (precisa ter anel; a cor da guilda é a da sua Tropa) · `symbol` (editor 16x16) ·
`invite <jogador>` · `join <guilda>` · `leave` · `kick <nome>` · `disband` · `info [guilda]` · `list` ·
`abandon` (no planeta). Admin: `/guild admin troops <n>`, `admin defense <n>`, `admin no_shield`.

**Bandeira da Guilda** (receita: bloco de esmeralda em cima, diamante · estandarte · diamante no meio, 3 ouros embaixo).
Fincada num **planeta gerado** sem dono: o planeta é da guilda e aparece a base pronta (praça com a bandeira, Cabana
Principal, Cabana do Minerador, Quartel do General com pátio de treino, muralha com 4 portões), nas cores da Tropa.
Máximo de 3 planetas por guilda. Território: 64 blocos em volta da bandeira; só a guilda quebra/constrói ali.

**Economia** (tempo real, funciona offline):
- **Minerador**: junta 1 Essência de Poder a cada 3 min (até 64). Forja **Anel de Recruta** com 8 essências.
  O Anel de Recruta não pode ser usado por jogador.
- **General**: cada anel vira 1 tropa em 60 s — **defensor** (fica no planeta, máx. 20) ou **tropa de ataque**
  (da guilda, máx. 30, vai junto nas invasões). As tropas são Lanternas NPC na cor da Tropa da guilda.

**No espaço**: planeta conquistado tem campo de escudo na cor da guilda com o símbolo virado para você. Olhando para
ele aparece o painel: guilda, dono, tropas de defesa, suas tropas de ataque e o estado do escudo.

**Invasão**: alguém de outra guilda pousa no território com o escudo desligado → 10 s de aviso → começa (barra no topo).
Os defensores saem da praça; as tropas de ataque da guilda invasora chegam junto do invasor; os membros da guilda
invasora no planeta participam. Vitória do invasor: derrotar todos os defensores (a bandeira desce a meio-mastro e
fica quebrável) e **derrubar a bandeira** → o planeta e a base passam para a guilda invasora. Vitória da defesa: o
tempo (10 min) acaba ou não sobra invasor no território por 30 s; os defensores vivos voltam a contar. Depois de
qualquer invasão: 4 h de escudo (2 h depois de fincar a bandeira). Tropas de ataque que sobrevivem voltam.
Sem fogo amigo entre a mesma guilda. Tudo ajustável em `lanterna-common.toml`, seção `[guildas]`.

# 0.18 — Supremos, a Morte, Tropas NPC e a linha principal mais longa

**Minerador da guilda: 4 níveis** (melhora no painel dele).

| Nível | Essências por coleta | Tempo (base 3 min) | Depósito | Custo para chegar |
|---|---|---|---|---|
| 1 | 1 | 3 min | 64 | — |
| 2 | 2 | 2 min | 128 | 32 essências, 8 diamantes, 8 Méritos |
| 3 | 3 | 81 s | 192 | 96 essências, 16 diamantes, 24 Méritos, 1 netherita |
| 4 | 4 | 54 s | 256 | 192 essências, 32 diamantes, 48 Méritos, 4 netheritas |

**Anéis Supremos** (Branco e Preto): os mais fortes do jogo.
Branco: dano x1,7, voo x1,4, +20 de vida, +6 armadura, +4 dureza, 20% a menos de dano de jogadores, cura devagar.
Preto: dano x1,6, voo x1,32, +16 de vida, +5 armadura, +3 dureza, 15% a menos de dano de jogadores, rouba 15% do dano como vida.

**O Anel Preto não se ganha mais por meios normais** (nem anel dormente, nem o Chamado, nem morrer de wither, nem a linha
de Ryut). Toda morte de um portador de anel (nível 15+) tem 0,4% de chance de corromper o anel (8% se quem matou foi um
Lanterna Negro). O corrompido renasce com a linha **A Morte**: O Sussurro (Ryut, Coletor) → Colheita (60 criaturas,
24 almas) → Os Silentes (nível 25, respeito 6) → Os Mortos Andam (15 Lanternas inimigos, 12 Obsidianas do Fim) → O Preço
do Coletor (3 Relíquias, 32 almas) → O Devorador (nível 35, 6 capitães, boss de Ryut) → Os Sete Túmulos (Odym, Okaara,
Zamaron, Nok, 150 criaturas, 48 almas) → Dominar a Morte (nível 42, forjar o Anel Preto em Ryut).
Corrompidos colhem almas ao matar. O Lanterna Negro tem o dever **Ceifar** (repetível: derrotar portadores de anel); se
passar 3 dias (tempo real) sem ceifar, fica faminto (dano cai para x0,9). Tudo em `[morte]` na config.

**Linha principal mais longa e travada por nível**: em cada planeta (que não é o da sua Tropa) agora são 7 passos —
chegar, respeito, **Rastro** (ir a outro planeta: 10 piratas + 4 minérios de lá), minério, **Provação** (nível do
planeta +4, 3 capitães e 15 Ecos), boss, forja. Níveis: Odym 6, Oa 12, Okaara 17, Ysmault 22, Zamaron 27, Korugar 32,
Nok 37, Ryut 40, Gênese 46. Antes da fusão: **O Juramento da Vida** (nível 46, 25 Lanternas inimigos, 10 capitães,
32 Méritos).

**Planetas das Tropas NPC**: ~7% dos planetas gerados já são de uma Tropa (base pronta, 10–16 defensores da cor dela,
defesa volta 1 a cada 10 min). Dá para invadir (precisa de guilda; não dá para invadir a sua própria Tropa). Quem invade
vira **inimigo daquela Tropa**: os Lanternas dela atacam você e as cidades dela não atendem. Depois de tomado, o planeta
nunca mais volta a ser da Tropa.

**Espaço**: encontros mais frequentes (a cada ~1–2 min) e mais piratas; nave pirata derrubada dá 2–4 Méritos, às vezes
Essência de Poder e diamante; a capitânia dá 8–12 Méritos, 6 Essências, diamantes e às vezes Relíquia.

# 0.19 — Construtos das Tropas, animações e polimento

**Construto próprio de cada Tropa** (aparece na roda só para o anel daquela Tropa; libera com afinidade "Tolerante"):

| Tropa | Construto | O que faz |
|---|---|---|
| Verde | Aríete de Vontade | cunha gigante que atravessa tudo em linha reta e arremessa |
| Amarelo | Onda do Pavor | explosão de medo em volta: **Pavor** — jogador não faz construtos, tela treme e escurece, coração bate; criaturas fogem |
| Vermelho | Jorro de Ira | (segurar) cone de plasma que queima |
| Azul | Luz da Esperança | cura aliados, Regeneração, tira o Pavor; fere mortos-vivos e Lanternas Negros |
| Violeta | Cristal do Amor | prende o alvo num cristal; ao quebrar, **Encanto** (criaturas param de brigar, jogadores ficam fracos) |
| Índigo | Salto Índigo | teleporta para onde olha; quem está na chegada sente náusea e fraqueza |
| Laranja | Garras da Avareza | até 4 garras sugam vida (e carga de anel de outros Lanternas) |
| Preto | Mãos dos Mortos | mãos de ossos brotam do chão: prendem, Wither, roubam vida |
| Branco | Explosão da Vida | cura e protege aliados, limpa efeitos ruins, arrasa inimigos |

O Amarelo é imune ao próprio Pavor. Aliados (mesma guilda, Lanternas aliados, bichos domados) não são atingidos.

**Animações de lançar** (terceira e primeira pessoa): estocada (punho, rajada, aríete, mão, gancho...), golpe por cima
da cabeça (martelo, mãos dos mortos), empurrão com os dois braços (parede, escudo, ondas), varrida (lâminas) e mira
contínua (laser, picareta, napalm: o braço aponta para onde você olha). O anel solta um clarão na cor da Tropa.

**Laser do punho**: sai da mão de verdade, "corre" até o alvo ao ligar, é redondo com miolo branco, duas espirais
girando, pulsos correndo e clarões no punho e no ponto de impacto (com faíscas). Para quem atira, o fim do feixe é
calculado no próprio jogo (gruda na mira sem atraso).

**Polimento**: construtos em "luz sólida" com contornos nas arestas, entram com um pulo de escala, deixam imagens
fantasmas quando se movem (punho, rajada, aríete, lâminas) e rastro de partículas; punho com dedos, polegar e antebraço;
martelo com onda de choque em anel; escudo com malha de luz; corrente do gancho com elos alternados; textura nova e
animada dos blocos de construto (parede, ponte, jaula); o Preto brilha num cinza-violeta (antes sumia).

# 0.20 — A Porta Estelar

**Como liberar**: nível 32 e afinidade **Confiável** (3) com o anel → os Guardiões chamam (linha "A Porta Estelar"):
1. **O Chamado da Porta** — falar com o Guardião de Oa.
2. **Os Caminhos do Vazio** — visitar Odym, Korugar e Zamaron (com nível 32 e afinidade Confiável).
3. **A Primeira Porta** — voltar ao Guardião de Oa. Pronto: o poder está liberado.

**Como usar**: tecla **N** abre a tela da Porta Estelar com a Terra e todos os planetas já visitados (com busca).
Escolha e aperte "Abrir a porta". Custa 300 de carga; espera de 3 minutos entre portas.

**A animação**: a câmera vai para a terceira pessoa; o Lanterna sobe no ar e estende o braço; a energia corre do anel
até a frente dele e a porta nasce (colunas subindo, arco se fechando, redemoinho de luz no meio); ele voa para dentro e
a tela clareia; do outro lado a câmera fica de frente e ele sai de outra porta, que se fecha atrás dele. A chegada
procura chão firme e seco perto da base do planeta (ou perto de onde se pousa num planeta gerado). Ninguém fere quem
está atravessando. Se o planeta ainda está carregando, a animação de chegada espera o chão aparecer.

# 0.21 — Comandos de teste (só operador / cheats ligados)

`/lantern help` mostra tudo no jogo. Todos os argumentos têm autocompletar com Tab.

| Comando | O que faz |
|---|---|
| `/lantern ring <corps>` | Equipa o anel de qualquer Tropa (green, yellow, red, blue, violet, indigo, orange, black, white). O antigo vai para o inventário. O Preto já vem "dominado". |
| `/lantern full` | Carga cheia, poder ligado, zera recargas dos construtos e a espera da Porta Estelar. |
| `/lantern level <1-50>` | Muda o nível da Tropa (ao subir dá as recompensas de posto). |
| `/lantern affinity_level <0-5>` | Afinidade do anel equipado (libera os construtos). |
| `/lantern technique <id\|todas>` | Técnicas dos Capitães: olhar, bastiao, onda, salto, armadura, comando. |
| `/lantern power <portal\|autorecarga\|honra\|genese\|tudo>` | Porta Estelar, autorrecarga (Prova da Emoção), Guarda de Honra (3º espaço), Gênese, ou tudo (nível 50, afinidade máxima, todas as técnicas e planetas visitados). |
| `/lantern death <corrupt\|dominar\|faminto\|alimentar\|limpar>` | Linha da Morte / Anel Preto e a fome do Lanterna Negro. |
| `/lantern mission_start <id>` · `missao_concluir <id>` · `missao_abandonar <id>` | Missões (concluir dá recompensas e abre a próxima da linha). |
| `/lantern mission_clear` · `missao_concluidas_limpar` | Abandona todas as ativas / apaga o histórico para refazer. |
| `/lantern visit <planet\|todos>` | Marca planetas como visitados (aparecem na Porta Estelar). |
| `/lantern hostile_corps <corps\|limpar>` | Inimizade com uma Tropa (como se tivesse invadido o planeta dela). |
| `/lantern summon <what> [amount]` | pirata, capitao, mercador, eco, alvo_treino, broto, lanterna_<tropa>, oficial_<tropa>, boss_<nome>. |
| `/lantern ship <type> [paint]` | Item de nave. |
| `/lantern kit <rings\|materiais\|reliquias\|guilda\|naves\|tudo>` | Itens. |

Os comandos antigos continuam: `escolher`, `xp`, `afinidade`, `respeito`, `encontro`, `genese`, `contratos`, `interior`,
`reconstruir`, `resetar`, `/guild admin ...`.

# 0.22 — Perfil, trajes, voo de combate e correções

**Perfil do Lanterna (tecla H, ou as abas da tela K)**
- *Estatísticas*: Tropa, posto, nível com XP, guilda, vida, armadura, dureza, resistência contra jogadores, carga,
  afinidade, força dos construtos, desconto de carga, velocidade de voo, recarga sem bateria, Porta Estelar, técnicas,
  missões concluídas, planetas visitados, chefes derrotados, Guarda de Honra, Tropas inimigas e a linha da Morte.
- *Visual*: o uniforme que o anel veste — Padrão da Tropa, os dois trajes "segunda pele" da sua Tropa ou nenhum — e a
  altura da máscara (de -2 a +2 pixels, em passos de 1/4), com o rosto ampliado para acertar nos olhos da skin.
  Fica salvo no jogador e todos os jogadores veem.

**Trajes "segunda pele"**: 18 trajes (2 por Tropa), também como itens vestíveis (72 peças na aba do mod):
Patrulheiro e Sentinela (Verde), Espectro e Arauto do Terror (Amarelo), Berserker e Sangue Fervente (Vermelho),
Tesoureiro e Saqueador (Laranja), Aurora e Estrela-Guia (Azul), Peregrino e Xamã (Índigo), Safira e Coração Estelar
(Violeta), Ossuário e Ceifador (Preto), Gênese e Fênix (Branco).

**Tela K** e **HUD de missões** redesenhados (objetivo atual em destaque com barra, seta relativa à sua visão, marcador
com o que fazer em cima). O marcador vai em cima do NPC (ou da criatura a derrotar) quando ele está carregado por
perto, e os pontos com altura (Palácio, salas) ficam na altura certa. "Fale com" mostra o nome do NPC (antes aparecia o
nome interno, ex.: no "O Chamado de Oa" do Palácio).

**Voo**: nos planetas, sem Ctrl, é o voo de combate — vai direto para onde você manda (23 blocos/s), para no ar ao
soltar, S recua, A/D deslizam, dois toques em A/D esquivam. Com Ctrl, o impulso chega a 48 blocos/s com curvas mais
fechadas. No espaço continua igual.

**Piloto automático**: S cancela em qualquer fase (inclusive a viagem do anel novo); desligar o voo (V) também cancela.
O anel abre caminho quebrando os blocos na frente (não quebra baús, blocos inquebráveis, nem as cidades e o Palácio).
Durante o piloto o anel protege de batidas, quedas e falta de ar; a primeira viagem do anel novo não causa mais dano
no espaço.

**Naves**: o laser, o punho, a rajada, o aríete, o martelo, as lâminas e o napalm do anel ferem naves (piratas,
cargueiros, capitânias) — energia do anel rende 2,2x contra casco. Não acerta a sua própria nave nem a que você pilota.

**Recarga sem bateria** (depois da Prova da Emoção): ~1,2% da carga a cada 2 s, o dobro parado no chão sem voar,
e a emoção da Tropa recarrega o dobro de antes.

# 0.23 — Hiperpropulsão nos planetas, moradores que voltam e polimento

**Hiperpropulsão nos planetas**: em impulso máximo (Ctrl + W, ~48 blocos/s), segure por 1,5 s: o anel rompe a
barreira e dispara a **70 blocos/s** (o Branco e o Preto um pouco mais). Curvas mais abertas; soltar W ou Ctrl,
entrar na água ou bater em algo desliga na hora. Gasta o triplo de carga, como no espaço. Pose nova: os dois
punhos à frente.

**Moradores que voltam**: os NPCs de missão (Capitães e Anciões do Palácio, Comandante, Instrutor, lojistas e guardas
das cidades, os Guardiões e o Instrutor da base de Oa, o líder e o Guardião emissário de cada planeta) só nasciam uma
vez. Agora, com um jogador por perto, a lista é conferida a cada 30 s e quem faltar volta ao lugar dele (só o que falta:
não duplica). Era isso que deixava "Fale com a Capitã Qiri Nox" sem ninguém no Palácio.

**Uniforme**: com o uniforme do anel vestido, a segunda camada da skin (cabelo, chapéu, jaqueta, mangas, calça) fica
escondida onde o uniforme cobre. Ela é maior que o uniforme e aparecia por cima como faixas pretas (ou da cor do
cabelo) em cima e embaixo da máscara.

**Polimento**: ícones novos dos 36 itens de uniforme (renderizados do próprio modelo 3D, no mesmo estilo dos trajes);
barra de carga que desliza e mostra em branco o que foi gasto; painel de missão entra deslizando ao trocar de missão,
objetivo cumprido pisca em verde; aviso de missão nova "salta"; a seta do objetivo não fica mais em cima da barra de
itens. O inglês (en_us) foi traduzido por completo (antes ~800 textos estavam em português no jogo em inglês).

# 0.24 — Primeira pessoa, laser e correções

- **NPCs repetidos (0.23)**: o vigia da base procurava o Mestre Toran e os Guardiões perto de Y 0 e não achava ninguém
  (a base fica em cima do terreno), então criava outro a cada 30 s. Agora procura do fundo ao teto do mundo e, ao
  passar perto, **apaga os repetidos** (fica 1 Instrutor e 3 Guardiões em Oa; 1 líder e 1 Guardião nos outros
  planetas; nas cidades e no Palácio, a quantidade certa de cada função).
- **Laser do punho em terceira pessoa (F5)**: saía do lado esquerdo; agora sai da mão do anel.
- **Primeira pessoa**: com o anel ligado, o braço que você vê usa a manga do uniforme (o mesmo escolhido no Perfil:
  padrão, traje A ou B). Ao ligar/desligar o anel, a manga se forma da mão até o ombro (e se desfaz ao contrário),
  com uma faixa de luz da cor da Tropa atravessando a tela e as bordas brilhando.
- **Trajes "segunda pele"**: as faces escondidas dos modelos (mapeadas num pixel do canto) estavam brilhando na
  camada de brilho e apareciam como placas por cima da cabeça e do corpo. O pixel foi apagado nas 18 _glowmask.

# 0.25 — A cidade dos nativos

Em cada planeta das Tropas (menos Gênese), **a oeste da base** (centro em X -210, Z 0), nasce a cidade do povo do
planeta (Veltari em Oa, Brakkari em Ysmault, Aelínos em Odym, Ghallos em Okaara, Skrell'Vath em Korugar, Ves'Kai
em Nok, Zaëlith em Zamaron, Silentes em Ryut). É construída quando um jogador chega perto, nas cores do planeta:

- disco de 117 blocos com 12 raios de luz no chão, anéis e avenidas para os quatro lados, mureta de vidro;
- **Torre da Luz** no centro: agulha de vidro com nervuras e núcleo de luz, ~90 blocos, anéis flutuantes e uma coroa
  larga a 60 blocos;
- **8 torres-cálice**: hastes finas com raízes de apoio e um casulo de vidro no alto (38 a 56 blocos), cada uma
  ligada à Torre da Luz por uma ponte aérea;
- **4 portais** em arco nas avenidas, **16 casas-cúpula** com cama e luz, postes e 16 agulhas de luz na borda;
- 12 nativos moram lá; se faltarem, o vigia repõe (mínimo 10).

**Correções**
- Moradores de posto fixo (Capitães, Anciões, Comandante...) que se afastam mais que alguns blocos do posto voltam
  para ele: a Capitã Qiri Nox fica na ala dela, onde a missão "Diante do Conselho" aponta.
- Fontes do Palácio e da cidade com borda de bloco inteiro (com laje a água vazava); o Palácio seca a água que
  vazou. A cidade da Tropa ganhou uma faixa de 12 blocos em volta que segura a água de lagos e rios de fora (que
  descia pela muralha) e seca o que já entrou. Mundos antigos são consertados sozinhos ao passar perto.

# 0.26 — As megacidades dos povos

Cada planeta das Tropas ganhou uma cidade gigante do seu povo, a oeste da base (centro em **-480, 0**). Todas têm o
mesmo tamanho, mas cada uma tem arquitetura e cultura próprias.

- **Tamanho:** disco de 400 blocos de diâmetro, com muralha e 8 portões.
- **Centro:** praça de 80 blocos com o monumento do povo, de 125 a 210 blocos de altura.
- **Ruas:** 8 avenidas largas e 3 anéis de ruas.
- **Construções:** 8 marcos de 40 a 100 blocos, cerca de 40 prédios médios (salões, mercados, quartéis, pavilhões) e cerca de 150 casas em 4 bairros.
- **Moradores:** 40 nativos, e o vigia repõe quem faltar (mínimo 30).

| Planeta | Povo | Cidade | Monumento | Marcos, prédios e casas |
|---|---|---|---|---|
| Oa | Veltari | Cidade de Luz | Torre da Luz (≈210) com 3 coroas e raízes de apoio | torres-cálice com casulos de vidro ligados à Torre por pontes, torres de vidro, casas-cúpula |
| Korugar | Skrell'Vath | A Colmeia do Medo | Colmeia negra (≈205) com janelas âmbar, andares do ninho e espinhos em espiral | agulhas de espinhos, torres hexagonais, casulos meio enterrados, portões em presa |
| Ysmault | Brakkari | A Fortaleza de Gorrak | Coliseu de 110 blocos (arena, 14 fileiras, trono do campeão) e 4 torres de chifres de 110 | torres de vigia com chifres, quartéis, casas-bunker, muralha de 20 com ameias, veios de magma |
| Odym | Aelínos | A Cidade das Marés | Farol de Pérola (≈195) com fitas de onda em hélice sobre uma concha gigante | sobre a água, em palafitas: jardins de coral, torres de conchas, casas-concha com passarelas |
| Okaara | Ghallos | O Mercado dos Cofres | Zigurate do Tesouro de 12 degraus, cofre de ouro e obelisco dourado (≈155), com salão do tesouro | torres-cofre de cúpula dourada, mercados cobertos com bancas, casas com terraço, barracas nas avenidas |
| Nok | Ves'Kai | O Santuário das Raízes | Árvore-Mãe (≈150), com copa de 130 blocos sobre a praça, raízes e lágrimas de luz | templos de 6 degraus, casas longas e cabanas sobre estacas com telhado roxo, jardins |
| Zamaron | Zaëlith | O Jardim de Cristal | Coração de Cristal de 100 x 100 entre duas agulhas gêmeas de 150, ligadas por um arco de luz | pares de agulhas com pontes, pavilhões octogonais, casas em pares, canteiros de flores |
| Ryut | Silentes | A Necrópole Silenciosa | Obelisco do Silêncio (170) dentro do Colosso: costelas e espinha de osso de 170 blocos, com o crânio na entrada norte | grupos de obeliscos com fogo das almas, mausoléus grandes e pequenos com bigornas, lápides |

**Como a cidade é construída**

- O mundo da área é carregado em segundo plano (lotes de 48 chunks), e a obra é feita em pedaços de até ~15 ms por tick. A cidade aparece em cerca de 1 minuto.
- No fim, a obra drena a água que escorreu dos lagos para o chão aplainado.
- Mundos que já tinham a cidade pequena da 0.25 (em -210, 0) na primeira visita: ela é desmontada, os nativos se mudam para a cidade nova e a megacidade é construída (site `megacidade`).

## Baterias Centrais (0.26)

Cada Tropa tem a sua **Bateria Central** gigante na megacidade do planeta, numa praça própria a sudeste do centro
(no lugar de um dos marcos, entre duas avenidas), com a câmara virada para o norte. Ryut não tem (Morte e Vida não
usam bateria).

| Planeta | Bateria | Tamanho (L x A x C) |
|---|---|---|
| Oa | Lanterna da Vontade (verde) | 15 x 32 x 17 |
| Korugar | Gaiola do Medo (amarela) | 15 x 28 x 17 |
| Ysmault | Coração Vulcânico da Fúria (vermelha) | 16 x 31 x 17 |
| Okaara | Relicário da Avareza (laranja) | 16 x 32 x 17 |
| Odym | Farol da Esperança (azul) | 15 x 34 x 17 |
| Nok | Totem da Compaixão (índigo) | 15 x 29 x 17 |
| Zamaron | Cristal do Amor (violeta) | 21 x 35 x 23 |

- **Corpo:** o modelo é desenhado pelo núcleo (GeckoLib, animações `misc.idle` e `misc.ativo`). Os blocos invisíveis da casca dão o corpo, então dá para bater, subir e entrar.
- **Portal:** fique 2 s no campo de energia da câmara para ir à dimensão de energia da Tropa (`lanterna:fonte_<tropa>`). Lá, a plataforma de chegada tem no centro o círculo de volta.
- **Quem atravessa:** quem está usando o anel da Tropa daquela Bateria, quem tem a tag `bateria_<tropa>` (`/tag NOME add bateria_verde`) ou operadores. Os outros são empurrados para fora.
- **Itens de construção (criativo):** `bateria_central_<tropa>`, um clique no chão e a Bateria inteira aparece. Também dá para usar `/place template lanterna:bateria_central_<tropa>`.
- **Origem:** o pacote veio da branch `entrega/baterias-centrais`. Os modelos, ossos e animações são os do pacote, sem mudar nomes. Só o modid passou a ser `lanterna`, inclusive dentro das estruturas `.nbt`.

## A Fonte, a Árvore da Luz e os Corações (0.27)

### O Chamado da Fonte (missões `fonte_<tropa>_1..3`)
- Começa sozinho quando o jogador tem afinidade **Unida** (nível 4) e nível 20 com o anel de uma Tropa que tem Bateria.
- **1 · O Chamado:** vá até a Bateria Central do planeta da Tropa.
- **2 · A Provação:** clique na Bateria. Cada Tropa testa a sua emoção na praça:

| Tropa | Provação |
|---|---|
| Verde (Vontade) | aguentar 3 ondas sem sair de 16 blocos da Bateria |
| Amarela (Medo) | caçar 10 sombras em 3 minutos |
| Vermelha (Fúria) | vencer um campeão em duelo |
| Laranja (Avareza) | entregar à Bateria o item mais valioso que você carrega |
| Azul (Esperança) | proteger 3 Aelínos de um ataque pirata por 90 s (2 têm de sobreviver) |
| Índigo (Compaixão) | curar um pirata ferido com comida, em vez de matá-lo |
| Violeta (Amor) | trazer de volta o Zaëlith perdido na cidade |

- **3 · O Juramento:** clique de novo na Bateria; o juramento da Tropa (texto original) aparece verso a verso. Recompensa: **Selo da Fonte** daquela Tropa e 10 de Essência.
- Sem o selo (ou a tag `bateria_<tropa>`, ou ser operador), o portal da Bateria não deixa passar.

### Dentro da Fonte
- **Pressão:** dá para ficar **2 horas reais** lá dentro. Avisos em 50/75/90/97%. No limite, a Fonte expulsa o jogador (anel zerado, efeitos ruins) e o portal fica fechado para ele até a pressão baixar da metade (ela cai fora da Fonte).
- **Banho de Luz:** 10 minutos lá dentro (uma vez por visita) enchem o anel e dão **+150% de carga** (anel a 250%), gasta antes da carga normal, e uma **aura** na cor da Tropa enquanto durar.
- **Essência da Fonte:** +2 por minuto lá dentro; também vem das provações, do evento das Baterias e dos chefes. Paga os nós da Árvore da Luz.
- **Salas** (construídas na primeira visita, em volta da plataforma):
  - **Arquivo** (oeste): púlpito com o livro de memórias dos Lanternas antigos daquela Tropa (5 páginas, texto original).
  - **Forja de Construtos** (leste): 4 alvos de treino para testar construtos.
  - **Salão do Conselho** (norte): bancos em roda e o quadro de contratos.
  - **Ilha do Coração** (sul, a ~140 blocos, no fim da ponte): o altar (farol) onde o chefe desperta.

### Árvore da Luz (tecla P)
- Três ramos por Tropa (**Ataque**, **Proteção**, **Domínio**), 7 degraus. Custos por degrau: 3, 5, 8, 11, 15, 20, 28 de Essência. Precisa do Selo da Fonte da Tropa e do degrau de baixo do mesmo ramo.
- Cada Tropa tem **10 construtos novos** (70 no total) e passivas (dano +15% ×2, carga máx. +20% ×2, custo −10%, recarga −15%, duração +30%, regeneração do anel +50%, couraça, voo +20%).
- Os construtos novos aparecem num anel externo da roda (Z) só depois de liberados. Bosses e NPCs usam o mesmo motor.
- Todas as texturas de construto (corpo de energia, brilho, bloco) e os ícones da roda/HUD foram refeitos.

### Os Corações das Emoções (chefes das Fontes)
- Clique no altar da Ilha do Coração com **8 nós** da Árvore da Luz daquela Tropa. Depois de derrotado, o Coração leva **20 minutos** para despertar de novo.

| Fonte | Chefe | Vida |
|---|---|---|
| Verde | Colosso de Jade | 1500 |
| Amarela | Mãe das Sombras (voa) | 1300 |
| Vermelha | Serpente Escarlate | 1420 |
| Laranja | Rei Faminto | 1600 |
| Azul | Arcanjo da Aurora (voa) | 1330 |
| Índigo | Cervo Sereno | 1380 |
| Violeta | Rainha de Cristal (voa) | 1300 |

**Força (0.27.1):** armadura 16 e resistência 8, imunes a empurrão. Os golpes são muito pesados, mas lentos e anunciados:
- **Construto:** 22 de dano (28 na fase 2) antes da armadura, a cada 8,5 s (6,5 s na fase 2). O chefe para 1,5 s e concentra a luz, e um círculo marca o chão embaixo do alvo: dá para fugir.
- **Corpo a corpo:** 34 de dano, a cada 3 s (2,25 s na fase 2).
- **Golpe supremo (fase 2):** a cada 30 s, 3 s de aviso ("concentra toda a emoção! Saia de perto!"), depois solta os três construtos da fase 2 juntos.
- **Nunca mata de um golpe:** ninguém perde mais de 60% da vida máxima para o chefe em 1 s; o que chega menos de 1,5 s depois de um golpe vale só um quarto; e quem está com mais da metade da vida fica com pelo menos 1 coração.

- Cada um luta com os construtos da sua emoção e, na metade da vida, muda de fase: invoca aliados, acelera e troca de golpes.
- **Primeira vitória:** 60 de Essência e o **Coração da Emoção**: +10% de dano e +20% de carga máxima com o anel daquela Tropa, para sempre. Vitórias seguintes: 15 de Essência.
- Modelos 3D próprios (GeckoLib, 70–215 cubos), com textura, brilho e animações `misc.idle`, `move.walk`, `attack.strike`, `attack.special`, `misc.phase2`.

### Evento de servidor: A Bateria Enfraquece
- A cada ~2–3 horas reais, piratas atacam a Bateria Central de um planeta onde há jogadores. Todos no servidor recebem o aviso com as coordenadas.
- 4 ondas (crescem com o número de jogadores; capitão pirata na última). Piratas a menos de 7 blocos da Bateria a drenam (barra no topo).
- Enquanto dura: anéis daquela Tropa recarregam pela metade.
- **Bateria resistiu:** recarga +50% por 30 min para aquela Tropa e 8–12 de Essência para quem defendeu. **Caiu:** recarga −50% por 30 min.

### Comandos de teste (operador)
`/lantern source <seal|pressure|bath|essence|trial|oath|tree [all|reset]|event|boss|go [island]|reset> [value]`

`/lantern max` (com o anel equipado): nível máximo, afinidade máxima, todas as técnicas e poderes (Porta Estelar, autorrecarga, Guarda de Honra, Gênese, planetas visitados), Selos e Corações das 7 Fontes, as 7 Árvores da Luz completas, 9999 de Essência, pressão zerada e anel a 250% de carga.

# 0.28 — Combate contra os Lanternas NPC, cidades mais cheias e onde nascem os Ecos

## Combate contra os Lanternas NPC
- **IA nova** (`LanternaEntity.CombateGoal`): o Lanterna NPC fica a 10–13 blocos, um pouco acima do alvo e de frente
  para ele, e troca de manobra a cada 1–3 s: pairar mirando, deslizar de lado ou investir (e socar se chegar perto).
  Antes do laser ele **para e concentra a luz por meio segundo** (som e brilho na cor da Tropa): dá para ver, desviar e
  acertar. Quando apanha, às vezes dá uma esquiva curta. Sem linha de visão, sobe e contorna. Não fica mais rodando em
  círculos a 9 blocos/s.
- **Caixa de acerto no voo**: voando, o corpo fica deitado; a caixa fica mais larga (≈1,15 a 1,9x) para bater com o
  que se vê.
- **Compensação de atraso** (`combate/Mira`): a tela mostra os outros alguns ticks atrás de onde estão no servidor.
  O laser do punho, os projéteis (punho, rajada, aríete) e os construtos da Árvore da Luz agora contam também onde o
  alvo estava nos últimos 4 ticks, e a caixa cresce um pouco com a velocidade dele (no máximo +1,1 bloco; contra
  jogadores, no máximo +0,35).
- Medido no teste automático (jogador mirando onde o cliente mostra o NPC, laser seguro por 12 s): ~85% dos pulsos
  acertavam sem a compensação e ~100% com ela; o NPC (1024 de vida) cai em ~10 s com tudo no máximo.

## Cidades mais cheias
- **Bairro novo nas megacidades**: a cidade procura sozinha lotes vazios nos bairros (sem prédio, marco ou monumento;
  postes e enfeites pequenos saem) e constrói até **70 casas a mais**, no estilo do povo, a 16 blocos umas das outras.
  Cidades que já existiam ganham o bairro novo na primeira visita (site `megacidade_densa`).
- **Mais moradores**: 90 nativos por megacidade (antes 40); o vigia repõe até 75. A conta agora é feita só nas casas
  carregadas (antes contava a cidade inteira e criava gente a mais a cada visita; os que sobram vão embora).
- **Cidade da Tropa**: 12 cidadãos a mais andando pelas ruas e 4 guardas a mais nos cantos.

## Onde nascem os Ecos Cinzentos (`lore/world/ZonasDeNascimento`)
| Lugar | Nasce? |
|---|---|
| Megacidade do povo e Palácio dos Guardiões | nunca |
| QGs (cidade da Tropa, base e arena do planeta) | raramente (8% da chance normal) |
| Oa | só perto de árvores (floresta) |
| Odym (planeta de água) | só nas ilhas (areia, grama, terra) |
| Outros planetas (sem árvores) | em chão natural, fora das construções |

Missões, contratos e chefes que criam Ecos de propósito continuam funcionando em qualquer lugar.

# 0.29 — Naves: pouso, dano, chave que chama e sons

## Correções
- **Dano de queda ao pousar**: o jogo somava a "altura de queda" da nave enquanto ela descia (mesmo devagar) e, ao
  tocar o chão, aplicava o dano em quem estava sentado. A nave agora não sofre nem repassa dano de queda.
- **Naves das Tropas e os anéis**: os Lanternas NPC sentados dentro da nave "seguravam" o laser e os tiros (o feixe
  parava neles e a nave nunca levava dano). Agora quem está dentro fica protegido pelo casco e o tiro acerta a nave.
  Além do laser, punho, rajada, aríete, martelo, lâminas e napalm, agora também ferem naves: os 70 construtos da Árvore
  da Luz (projéteis, raios, explosões, áreas, armadilhas), a Onda do Pavor e a Explosão da Vida.
- **Sair da nave depois de renascer**: renascendo no beliche e saindo pela porta, o jogador caía no spawn da Terra sem
  a nave. Cada nave de jogador agora avisa onde está (a cada 2 s), e a porta da sala leva para o lado dela, no
  planeta/dimensão onde ela estiver (se o lugar ainda está carregando, sai ao lado, em chão firme). A volta também
  sobrevive à morte.

## Chave da Nave (o chip de acesso)
- **Não cai quando o jogador morre**: volta para o inventário ao renascer (com ou sem `keepInventory`).
- **Chamar a nave**: com a chave na mão, clique direito. A nave sai de onde estiver (qualquer planeta, a Terra ou o
  espaço), entra pelo céu atrás de você **em reentrada** (fogo, brasas e fumaça, som de rugido), faz uma curva,
  freia e pousa a ~12 blocos à sua direita, já com a porta aberta. No espaço ela chega na mesma altura.
- Espera de 45 s entre chamadas. Não chama se outro jogador estiver pilotando, se você estiver dentro de uma nave,
  ou se ela já estiver perto (menos de 40 blocos).
- Naves de mundos antigos passam a ser encontradas depois que forem carregadas uma vez (a nave avisa onde está).

## Sons próprios das naves (feitos para o mod)
| Som | Quando |
|---|---|
| Motor | sempre que a nave voa por perto (mais alto e mais agudo com a velocidade e no turbo; naves grandes mais graves) |
| Turbo | ao ligar o turbo |
| Decolar / Pousar | ao sair do chão e ao pousar |
| Reentrada | quando a chave chama a nave |
| Porta | abrir e fechar a porta |
| Tiro | disparos das naves |
| Chamado | ao usar a chave |


## 0.30 — O Juramento, o Comunicador e a Câmera do Lanterna

### Juramento falado (primeira missão)
Quando um anel escolhe alguém (Verde, Amarelo, Vermelho, Laranja, Azul, Índigo, Violeta), a primeira missão agora é
**O Juramento**: ir até a Bateria Central da Tropa (praça das Baterias, em Oa) e clicar nela com o anel.
Abre a tela do juramento, com 4 versos originais de cada Tropa. O jogador **recita em voz alta**:
cada palavra só acende enquanto o microfone capta voz por tempo suficiente para dizê-la (palavras longas pedem mais).
O jogo não reconhece a fala, só detecta que há voz. Texto em português ou inglês, conforme o idioma do jogo.
- Com Simple Voice Chat: usa o microfone do SVC (no modo push-to-talk, segure a tecla de falar).
- Sem SVC: usa o microfone do sistema direto. Sem microfone nenhum: segurar ESPAÇO enquanto fala.
- Concluído: coluna de luz na Bateria, aviso para o servidor, +400 de afinidade e a linha segue para o líder da Tropa.
- Anéis Preto e Branco não têm Bateria Central: a linha deles começa como antes.
O juramento do Chamado da Fonte (etapa 3) também passou a ser falado.

### Comunicador do anel (F4)
- F4 abre o comunicador: lista de Lanternas online, Ligar / Adicionar (até 4 na ligação), Desligar.
- Chamada chegando: aviso no meio da tela e toque; F4 atende, Shift+F4 recusa (30 s para atender).
- Painel da ligação no canto: rostos, quem está falando (anel verde e barrinhas), duração.
- **Holograma**: cada pessoa na ligação aparece como uma figura de luz na cor do anel (linhas de varredura, disco de
  projeção, nome). Em primeira pessoa flutua à frente-esquerda da visão; em terceira pessoa é projetada pelo anel ao lado
  do personagem. Gesticula quando a pessoa fala.
- Voz: com o mod **Simple Voice Chat** instalado (servidor e jogadores), a ligação vira um grupo de voz privado, valendo
  a qualquer distância e em qualquer dimensão. Sem SVC, a ligação funciona (painel e holograma), mas sem áudio.

### Câmera do Lanterna (terceira pessoa melhorada)
- Câmera por cima do ombro, suavizada, que se afasta ao voar rápido e se encolhe ao bater em parede.
- Mira própria em terceira pessoa, mostrando onde o olhar do personagem realmente acerta (fica vermelha sobre alvos).
- F6 liga/desliga, F7 troca o ombro, Alt + roda do mouse ajusta a distância. Lembra a escolha (config/lanterna-camera.txt).
- Pilotando naves continua a câmera própria das naves.

### 0.30.1 — Inclinação da nave
- Quem está sentado na nave (piloto, passageiros, Lanternas NPC) inclina junto com ela nas curvas e ao subir/descer:
  o assento se move com o casco e o corpo gira junto.
- Em primeira pessoa, a visão do piloto inclina de lado nas curvas (um pouco menos que o casco, para não enjoar).


## 0.31 — Favores dos Ves'Kai e o Cajado da Compaixão

### Lágrimas Índigo mais fáceis
- A Gratidão Ves'Kai virou **Moeda de Gratidão**. Ganha de duas formas:
  - curando um Ves'Kai ferido (como antes);
  - fazendo **favores**: cada Ves'Kai (morador comum, não ferido) pede um favor por dia. Fale com ele e aceite.
    Até 3 favores ao mesmo tempo. Ao concluir, paga 2 ou 3 moedas.
- Favores possíveis: frutos brilhantes (12), bagas doces (16), velas (6), lã branca (8), fragmentos de ametista (8),
  garrafas de mel (3), pães (8), derrotar Ecos Cinzentos (6), derrotar zumbis (8).
- Trocas com os Ves'Kai (Shift + clique direito):
  1 moeda → 1 Lágrima Índigo · 4 moedas → 5 Lágrimas · 6 ametistas → 1 Lágrima ·
  10 frutos brilhantes + 1 moeda → 2 Lágrimas · 1 maçã dourada → 2 moedas (e as trocas antigas).

### Cajado da Compaixão
- No slot de bateria: fica **preso nas costas**, na diagonal (antes ficava reto na mão esquerda).
- Segurando o cajado: fica **em pé na frente do corpo, segurado com as duas mãos**, balançando de leve ao andar.
- Recarga Índigo (R): sem portal. O cajado se forma na mão do lado oposto ao anel, a mão do anel sobe e **encosta o
  anel no cristal do topo**, a luz gira em volta e entra no anel, e o cajado volta para as costas.
  Em primeira pessoa o cajado sobe pela esquerda e a mão vai até o cristal.

### 0.31.1 — Juramentos das Tropas
Cada Tropa tem um juramento de 4 versos, escrito para o mod (texto original, inspirado na intenção dos juramentos
dos quadrinhos, sem copiar as frases): Verde (vontade), Amarelo (medo), Vermelho (fúria), Laranja (ganância),
Azul (esperança), Índigo (compaixão), Violeta (amor), Preto (morte) e Branco (vida).
- Aparece no chat, na cor da Tropa, toda vez que o anel é recarregado (bateria, R, cajado).
- É o mesmo texto que se recita em voz alta na Bateria Central (primeira missão do anel).


## 0.32 — A Terra: Vila Aurora e a Base Vigília

### O começo da história (antes do anel)
Uma vila pequena, a Vila Aurora, é construída uma vez por mundo a uns 300 blocos do ponto de nascimento, em terreno
firme. Tem praça com fonte, seis casas, moradores, e um observatório branco com cúpula na ponta leste. Embaixo do
observatório (alçapão no centro da torre) fica a Base Vigília, laboratório escondido da Dra. Lívia Andrade, que rastreia
o que cai do céu. No terraço ao lado do observatório há um altar de ensaio do Ritual da Bateria.

Personagens (humanos, modelo de jogador com skins próprias): Dra. Lívia Andrade (cientista), Téo Brandão (assistente),
Sgt. Rui Tavares (segurança) e cinco moradores. Se morrerem, voltam ao posto quando alguém passa pela vila.

Linha "terra" (jogador novo, sem anel, recebe a primeira sozinha; os moradores também oferecem):
1. **Luzes sobre Aurora**: falar com o Sgt. Rui na porta do observatório.
2. **A Base Vigília**: descer pelo alçapão e falar com a Dra. Lívia (ganha picareta de ferro e escudo).
3. **Estrelas Cadentes**: de noite, estrelas caem perto do jogador (uma por minuto, mais ou menos) abrindo crateras
   com uma Rocha Estelar (picareta de ferro; dá 1 a 2 Fragmentos Estelares) e trazendo Contaminados (zumbis
   brilhando, mais fortes). Juntar 3 fragmentos (ela devolve 4 e um bloco de ametista).
4. **O Sinal**: a Dra. Lívia dá um mapa da cratera do anel caído; pegar o Anel Apagado.
5. **O Ritual da Bateria**: fazer a Bateria Cinzelada e carregá-la no ritual.
6. **O Anel Escolhe**: encostar o Anel Apagado na bateria carregada. O anel escolhe a Tropa e começa a linha dela
   (juramento na Bateria Central).
Fora da missão, estrelas cadentes ainda caem de vez em quando à noite (fragmentos nunca acabam).

### Bateria Cinzelada (mais difícil)
- Receita: 2 Fragmentos Estelares, 1 bloco de ametista, 2 obsidianas, 1 lanterna, 2 pedras cinzeladas e 1 lingote de ouro.
- Ela nasce vazia. **Ritual da Bateria**, em 3 etapas:
  1. Altar: de noite, a céu aberto, a bateria sobre um bloco de ametista, com 4 velas acesas nos cantos (2 blocos na
     diagonal, mesma altura). Clique nela com um Fragmento Estelar.
  2. Carga (1 minuto): coluna de luz do céu e 3 ondas de Contaminados. Ficar a até 24 blocos.
  3. Vontade: agachar do lado dela (até 3 blocos) por 5 segundos.
  Falha (amanhecer, morrer, se afastar, quebrar) apaga as velas e perde o fragmento. Pronta, ela brilha dourada.
- Só a bateria carregada acorda o Anel Apagado.

### Animações
- Escudo de força: desenhado colado na posição suave do dono (não dá mais "pulinhos" ao andar).
- Criaturas, povos e chefes: a animação de andar acompanha a velocidade real (pés não patinam), ciclos de andar com
  balanço do corpo, giro do tronco e cabeça estabilizada; respiração no parado; golpes e especiais com curvas
  suaves (Catmull-Rom) no lugar de movimentos lineares. Lanternas NPC com ações suavizadas.


## 0.33 — Oficina de Construtos

**Alt+Z** abre a Oficina: uma tela para desenhar o próprio construto em 3D, cubinho por cubinho (grade 16x16x16,
até 900 cubinhos), na cor do anel. Guarda em 8 espaços e põe num preset (Alt+1..4), igual aos construtos normais.

Tela:
- Vista 3D no meio: botão esquerdo usa a ferramenta (arrastar continua), botão direito arrastando gira, roda dá zoom.
  Chão em grade e uma seta mostrando a FRENTE do desenho.
- Ferramentas: Lápis (B), Borracha (E), Pintar (P), Caixa (C, dois cliques nos cantos). Espelho (M) desenha dos dois
  lados ao mesmo tempo. 4 tons (1-4): cor do anel, clara, escura e quase branca. Camada do ar (PgUp/PgDn) para pôr
  cubinhos soltos no alto. Desfazer/Refazer (Ctrl+Z/Ctrl+Y), Salvar (Ctrl+S).
- Modelos para começar: Espada, Machado, Escudo, Flecha, Martelo, Carro, Muralha.
- Tamanho de 0,5x a 2x. Testar (Espaço) mostra a animação ali mesmo.

Comportamentos (cada um com as animações prontas: montar a partir da base com clarão, desmontar de fora para dentro):
- **Arma** (20 s): fica na mão; clique esquerdo golpeia em arco (prepara, varre com rastro de luz, volta). Alcance e
  dano crescem com o tamanho. O braço acompanha.
- **Escudo** (14 s): flutua na frente seguindo o olhar; segura flechas e corta 70% do dano que vem da frente.
- **Disparo**: voa para a mira girando no próprio eixo e estoura no impacto.
- **Queda do céu**: aparece no alto em cima da mira, com um anel de aviso no chão, cai de ponta-cabeça e achata no
  impacto (dano grande em área).
- **Veículo** (60 s): você monta; W/S anda, olhe para virar; flutua, inclina nas curvas e atropela.
- **Estrutura** (15 s): sobe do chão onde você mira; segura flechas e empurra inimigos.
Usar de novo a arma, o escudo ou o veículo desfaz. Custo de carga = base do comportamento + 1 a cada 120 cubinhos.
O desenho é sincronizado: todo mundo por perto vê o mesmo construto.

## 0.34 — Oficina: forma lisa e animações novas
- A grade agora é 32×32×32 (cubinhos com metade do tamanho, até 4000). Desenhos antigos são ampliados sozinhos.
- **Liso** (padrão, tecla L): a peça vira uma superfície contínua por cima dos cubinhos, sem degraus. Desligado,
  volta ao estilo de blocos com contorno.
- **Pincel** 1, 2 ou 3 cubinhos de lado (teclas [ e ]).
- Os construtos ganharam luz: sombra pela direção da face, borda acesa contra o olhar, reflexo e halo; a cor do
  anel fica viva (antes saíam esbranquiçados).
- Animações: fio de luz da mão até a peça e faixa de luz subindo enquanto monta; cópias de luz no golpe da arma e
  atrás do disparo; rastro de velocidade, quique e onda de choque na queda do céu; propulsores no veículo;
  ao desmontar uma faixa apaga a peça e ela estilhaça em faíscas.
- Modelos prontos refeitos com formas arredondadas (espada, machado, escudo, flecha, martelo, carro, muralha).

## 0.35 — Energia da Emoção, Mineradora Planetária e integrações
A Essência de Poder agora vem de uma operação de mineração nos planetas conquistados (o NPC Minerador virou o
**Forjador da Guilda**: ele forja os Anéis de Recruta e as melhorias dele aceleram as mineradoras do planeta).

**Cadeia própria (sem nenhum outro mod)**
1. **Gerador Emocional**: produz Emoção Bruta (fluido) com a emoção do lugar. Começa na emoção da Tropa do anel de
   quem colocou; agachar + mão vazia troca.
   - Vontade (verde): jogadores quebrando/colocando blocos por perto + um pouco sempre.
   - Medo (amarelo): monstros vivos por perto (até 8).
   - Raiva (vermelho): criaturas morrendo por perto (mais vida, mais emoção).
   - Avareza (laranja): consome ouro, esmeralda, diamante e bloco de ouro.
   - Esperança (azul): pouco, sem parar.
   - Compaixão (índigo): queima Lágrimas Índigo.
   - Amor (violeta): jogadores juntos por perto e animais nascendo.
2. **Refinaria Emocional** (encostada no gerador): 1000 mB + 1 redstone = 1 Cristal Emocional (8 s).
3. **Conversor de Luz**: Cristal = 60 mil FE, Núcleo = 300 mil FE; empurra FE para tudo encostado.
4. **Mineradora Planetária**: só num planeta da sua guilda. Gasta 100 FE/tick; a cada leva (3 min de trabalho no
   nível 1, mais rápido nos níveis do Forjador) dá Essência de Poder, e 40% das vezes um minério do tipo do planeta.
   Monta uma torre de perfuração e um braço escavadeira animados. Com o planeta descarregado, recupera o trabalho
   quando ele carrega de novo (até 24 h, limitado pela energia guardada — 4 milhões de FE).
   - Ataques: com um jogador por perto, o barulho atrai criaturas (em média a cada 25 min). Encostadas na máquina
     elas tiram 1% a cada 2 s; com 0% ela para. Conserto: barra de ferro (+10%).
   - Se o planeta for tomado por outra guilda, a mineradora passa a trabalhar para a nova dona.

**Integrações (todas opcionais)**
- **Mekanism** (10x energia): Câmara de Reação Pressurizada (1000 mB + redstone + hidrogênio) → Cristal Bruto;
  Purificação (oxigênio) → Cristal Puro; Enriquecimento → 2 Núcleos (300 mil FE cada). Rocha Estelar no
  enriquecimento → 3 fragmentos. Cabos do Mekanism (e de qualquer mod de FE) ligam direto na mineradora; o
  Entangloporter leva a energia da base até o planeta.
- **Create**: misturador aquecido (1000 mB + redstone → 3 cristais) e moedor (Rocha Estelar → 2-3 fragmentos).
- **JEI**: receitas da refinaria e do conversor e páginas de explicação de cada máquina.
- **Curios**: o anel pode ir no espaço "ring" e a bateria no "belt" (o espaço próprio do mod continua valendo).
- Configuração em `energia`: multiplicador do gerador, FE/tick da mineradora, horas offline, ataques e intervalo.

## 0.36 — Cerimônias de escolha do anel
A entrega do anel virou uma cena de cinema desenhada no mundo (todo mundo por perto vê), com o modelo 3D do anel de
cada Tropa, câmera que dá a volta e termina no close da mão erguida, névoa e cor do céu do ritual e tremor:
- **Verde** (dormir a noite toda): o anel risca o céu como um cometa com rastro, dá duas voltas em você, um círculo de
  luz se desenha no chão e uma coluna verde sobe.
- **Vermelho** (matar muitos): o chão racha, um poço de plasma ferve, seis colunas de fogo pulsam com o coração e o
  anel sobe do poço.
- **Amarelo** (encarar o Warden): o mundo apaga, olhos amarelos abrem e piscam no escuro, raios caem cada vez mais
  perto e um raio traz o anel.
- **Azul** (curar o aldeão zumbi): aurora no céu, ondas calmas no chão e o anel desce devagar como uma estrela.
- **Violeta** (filhotes com o bicho domado): cristais crescem em volta, pétalas caem em espiral e um botão de cristal
  se abre com o anel dentro.
- **Índigo** (salvar o Golem): um feixe desce do céu, ondas como na água, lágrimas sobem e o anel desce no feixe.
- **Laranja** (o tesouro sobre o ouro): um redemoinho de moedas gira cada vez mais rápido e se funde no anel.
- **Negro** (morrer sob o Wither): tentáculos de sombra saem da terra, almas giram e se juntam no anel.
- **Branco** (fusão): os sete anéis orbitam e se fundem num anel branco; flores de luz se abrem no chão.
Todas terminam com o anel parando na frente do peito e encaixando no dedo da mão erguida: clarão, onda no chão e a luz
subindo pelo corpo. A cerimônia dura pelo menos 10 s (configurável para mais).

## 0.37 — Jade Viva, Chamado do Mogo e aura de energia
**Mogo** (planeta vivo, Lanterna Verde; o planeta, a história e a Segunda Chance vêm na próxima etapa).
- **Jade Viva**: clique com ela em cima da bateria verde no inventário (até 3).
  I: +25% de carga · II: +50% e a bateria recarrega o anel aos poucos · III (Selo do Mogo): +75% e o Chamado.
- **Chamado do Mogo** (bateria com o Selo na mão, botão direito mirando em alguém até 96 blocos):
  uma jaula de barras de luz prende o alvo (nem pérola do Ender tira), o Mogo surge no céu com a faixa de jade acesa,
  carrega e dispara um raio gigante. Mata na hora (jogadores incluídos) e abre um poço no terreno (não passa da
  bedrock). Gasta metade da carga do anel; recarga de 1 hora (tempo real). Quem chama vê com câmera de cinema; todos
  por perto veem o planeta, o raio e sentem o tremor.
- O Mogo **se recusa** contra os chefes (os guardiões corrompidos): "Eu não ergo a minha luz contra quem um dia a
  carregou ao meu lado." — sem gastar carga nem tempo.
- Comandos (operador): `/lantern mogo reset` (zera o tempo do Chamado), `/lantern mogo jade` (3 Jades),
  `/lantern mogo seal` (põe o Selo na bateria verde da mão).
- **Aura de energia** (0.37.1): com o anel ligado, energia líquida na cor da Tropa envolve cada parte do corpo em
  formas arredondadas que ondulam sem parar; transparente no meio, acesa nas beiradas; no alto da cabeça e dos ombros
  sobe em línguas como chama, e uma faixa de luz corre pelo corpo. Junto com o contorno.

## 0.38 — O planeta Mogo
O Mogo fica no espaço (perto de -4600, 350, -3800). **Só os inimigos dos Verdes não pousam** (Amarela, Vermelha,
Laranja, Negra): a nave ou o jogador é empurrado de volta para o espaço com um aviso do planeta. As outras Tropas e quem
não tem anel podem visitar. No pouso há uma clareira com o Coração de Jade; a faixa de jade atravessa o planeta.

**Linha do Mogo** (só Lanternas Verdes; o convite chega no nível 18). O Mogo fala pouco, em frases curtas:
1. **A Chegada pelo Cinturão** — perto do Mogo, uma tempestade de rochas vem na direção da sua nave. Desvie e pouse.
2. **A Corrida da Ferida** — no pouso, 8 focos amarelos aparecem ao longo da faixa de jade (para o leste). Você tem
   2min10s para quebrar todos; a terra corrompida se espalha em volta deles. Falhou? recomeça. Recompensa: Jade Viva.
3. **O Chão que se Move** — a ponte do cânion (ao sul) desaba de trás para frente e pedaços à frente afundam e voltam.
   O Mogo segura o voo: só a pé. Caiu, volta ao começo.
4. **A Prova do Mogo** — na arena ao norte o planeta luta com você: pedras arremessadas, linhas de raízes que rompem o
   chão e guardiões de terra. Quebre os 4 olhos de cristal. Ninguém morre ali: o Mogo levanta você na borda.
   Recompensa: Jade Viva.
5. **O Cerco** — a oeste, três torres da faixa. Três levas da Tropa Amarela (com naves a partir da segunda) atacam as
   torres. Perdeu as três, recomeça.
6. **O Mergulho no Núcleo** — a fenda (a sudeste) desce até o núcleo; o Mogo segura sua queda. Lá embaixo está a
   **Ferida**. Na metade da vida ela se fecha num casulo que nada atravessa: com qualquer bateria verde na mão,
   botão direito — o primeiro Chamado, o raio desce do teto da câmara. Recompensa: Jade Viva (a terceira completa o Selo)
   e o **Vínculo**.

**Segunda Chance** (Vínculo + anel verde): ao morrer, uma vez por dia (tempo real), o Mogo aparece no céu, segura você
num feixe calmo e te puxa até o pouso dele. Não vale contra o próprio raio do Mogo.
Comandos (operador): `/lantern mogo go`, `/lantern mogo mission <1-6>`, `/lantern mogo second` (recarrega).

## 0.38.1 — Naves, Ecos em Odym e o Anel da Avareza
- **Sair da nave**: o jogador sai do lado da porta (ou do outro lado, atrás, na frente), sempre fora das caixas da
  nave e em chão firme se houver; com a nave no ar, sai ao lado dela na mesma altura. Vale também para a porta da sala.
- **Colocar a nave**: ela aparece à frente de quem colocou, virada para onde ele olha, sem nenhuma parte pegando no
  jogador ou no terreno (anda para a frente e, se preciso, sobe um pouco).
- **Hitbox das naves**: com a nave girada, cada peça vira uma grade de caixas menores que seguem o formato (antes
  eram caixas enormes ou cortadas na diagonal).
- **Ecos Cinzentos em Odym**: só nas ilhas (areia do planeta, a céu aberto, acima do mar, longe da beira, fora das
  cidades), nunca na água. Como Odym é quase todo mar, de tempos em tempos um Eco sobe do mar numa ilha perto de
  quem está lá (no máximo 3 por perto).
- **Anel da Avareza**: `/lantern orange` mostra o modo; `/lantern orange single` (padrão: um só Lanterna Laranja
  por mundo), `/lantern orange many` (qualquer um pode fazer o ritual), `/lantern orange unlock` (tira o dono).

## 0.38.2 — Aura contínua
A aura do anel ligado agora é um único halo de luz macio em volta da silhueta inteira do personagem, na cor da Tropa:
forte e claro colado na borda, sumindo para fora, com uma leve ondulação viva. Saiu a aura por partes do corpo.
(O efeito Brilho do Minecraft, de flechas espectrais, também passa a aparecer com esse halo macio.)

## 0.38.3 — O uniforme escorre
Ao ligar o anel, o uniforme não sobe mais em faixa dos pés à cabeça: ele **escorre pelo corpo como líquido**, a partir
da mão do anel. Sobe pelo braço, chega no ombro, se espalha pelo peito e daí sobe o pescoço até a cabeça, desce pelo
outro braço e pelas pernas. A frente é irregular (avança em línguas) e a beirada brilha na cor da Tropa; faíscas
pequenas acompanham a frente. A camada rente à skin vai pixel por pixel e as peças 3D seguem a mesma frente. Leva
cerca de 1,8 s. Ao desligar, o líquido recua de volta para a mão. Saiu a nuvem de pó verde ao ligar.

## 0.38.4 — Máscaras novas e trajes de energia
- As máscaras dos trajes "segunda pele" foram refeitas (meia-máscara esculpida, olhos amendoados acesos; formas
  clássica, angular para Medo/Fúria e de baile para Amor). A meia-caveira do Ossuário ficou igual.
- **Trajes de energia** (`traje_<tropa>_energia`): um por Tropa, base escura colada com os músculos em placas na cor da
  Tropa e fibras de energia acesas; emblema grande no peito e máscara dominó. Viram a terceira opção de traje na
  Personalização (Padrão, A, B, **Energia**, Sem uniforme) e também existem como itens vestíveis (36 peças novas).

## 0.38.5 — Aura que ilumina
Na Personalização (aba Visual) há duas opções novas, salvas no jogador e vistas por todos:
- **Aura: ligada/desligada** — o halo em volta do corpo quando o anel está ligado.
- **Iluminar** (só com a aura ligada) — o jogador carrega uma luz de tocha (nível 14) que anda com ele, e o chão e as
  paredes que essa luz alcança ganham a cor da Tropa: vermelho para a Fúria, verde para a Vontade, azul, violeta,
  amarelo, laranja, índigo, branco e preto. Paredes no meio cortam a luz, como uma tocha. De dia a cor aparece pouco; no
  escuro, toma conta. A luz é de verdade (afasta monstros) e some ao desligar, sair, morrer ou trocar de mundo.

## 0.38.6 — Baterias-lanterna, anéis HD e máscaras
- **Baterias Centrais** (7 Tropas) e **baterias de mão** no formato de lanterna (entrega `baterias-lanternas`); a da Morte
  agora é uma lanterna negra (`bateria_morte_preto`).
- **Anéis em alta definição** (entrega `aneis-hd`): mesmos símbolos, aro redondo, sinete detalhado; texturas novas em
  `textures/item/ring/`. O `power_ring.json` e as texturas `espectro_*` continuam.
- **Máscaras dos trajes por cima da segunda camada da skin** (entrega `mascara-segunda-camada`): o cabelo/chapéu da skin
  continua aparecendo; só Ossuário (preto A), Sentinela (verde B) e Saqueador (laranja B) escondem a camada da cabeça.

## 0.39.0 — O uniforme vira a skin
O uniforme do anel (padrão da Tropa, trajes A e B e de Energia) não é mais uma armadura 3D por cima do corpo: ele é
**pintado pixel por pixel na própria skin do jogador**, no mesmo modelo, sem espessura nenhuma.
- Cada uniforme/traje 3D foi "achatado" para o layout de skin em alta resolução (4x) pelo script
  `tools/achatar_trajes.py` (texturas em `textures/skin_traje/`, versões para braço largo e fino). Se um traje 3D
  mudar, rode o script de novo.
- Só a camada de baixo da skin é trocada. A **segunda camada da cabeça (cabelo, chapéu, barba...) fica sempre por
  cima**, então a máscara do mod fica por baixo dela, como se fosse da própria skin. A jaqueta, as mangas e a calça da
  segunda camada somem enquanto o uniforme está vestido.
- As partes que brilham (lentes, emblema, fibras de energia) continuam acesas no escuro.
- A transformação continua escorrendo como líquido a partir da mão do anel, agora pixel por pixel na skin, com a
  beirada acesa na cor da Tropa (shader `traje_pele`). Em primeira pessoa o braço segue igual.
- As peças de traje vestidas como armadura de verdade (itens) continuam 3D.

## 0.39.1 — Relevo e peças 3D de volta
- **Altura da máscara** (Personalização) volta a funcionar com o traje na skin: a pintura da cabeça desliza para cima
  ou para baixo em passos de 1/4 de pixel (até 2 px).
- **Relevo na segunda camada**: o que no traje 3D era saliente (placas, ombreiras, frisos, a máscara) vai também para a
  segunda camada da skin, um pouco acima do corpo, como a jaqueta de uma skin. Na cabeça, essa camada fica entre a
  cabeça e o cabelo/chapéu do jogador, então o cabelo continua por cima.
- **Peças 3D**: o que sai do corpo mais do que uma skin consegue mostrar (asas da Fênix, auréola da Gênese, espinhos,
  chifres, cristais, moedas, tiras de pano...) continua 3D por cima da skin, e entra na transformação junto com o
  líquido.

## 0.39.2 — Waypoints e o Mogo que anda
- **Waypoints**: o marcador de missão ia para o fundo do mundo (embaixo da bedrock) porque o cliente lia um mapa de
  altura que o servidor não manda. Agora usa o chão de verdade (e guarda a altura já vista); vale para a Terra e para
  todos os planetas das Tropas. O "suba para o espaço" aponta para o alto à sua frente (a seta apontava para baixo).
- **Textura do Mogo**: planeta verde com a faixa de jade no equador e o quadrado com o símbolo do anel verde (o mesmo
  desenho do anel do jogo), dos dois lados.
- **O Mogo anda**: dá uma volta lenta pelo espaço (~30 min por volta). Toda vez que alguém entra no espaço vindo da Terra
  ou de outro planeta (e não há mais ninguém lá), ele aparece num lugar diferente. Quem sai do próprio Mogo o encontra
  onde estava.
- **Rastro do Mogo** (construto do anel Verde, nível 2): no espaço, marca o Mogo na tela por 30 s com a distância e
  solta um rastro de luz na direção dele; fora do espaço, diz em que ponto do espaço ele está.
- **Defesa do Mogo**: a Tropa da **Morte** ele sempre ataca quando chega perto (feixe de luz enorme, dano igual ao laser
  de um Lanterna oficial, nunca mata). As outras Tropas inimigas não pousam, mas ele só revida se atirarem nele
  (fica bravo por 20 s). Os Verdes ele não ataca.

## 0.39.3 — Mogo vivo, Índigo e a Fome do Anel Preto
- **Textura do Mogo**: planeta vivo — continentes de floresta e campo, montanhas, mares, rios, nuvens e polos de gelo —
  com a faixa de jade e o quadrado com o símbolo do anel verde.
- **Recarga do Índigo em primeira pessoa**: o braço não é mais jogado para trás; ele sobe até o cristal do cajado na base
  do braço normal, e o anel aparece na ponta da mão.
- **A Fome do Anel Preto**: o Lanterna Negro que passa os dias da configuração (padrão 3) sem ceifar um portador de anel
  não enfraquece mais — ele fica **faminto**. O anel toma o controle: o jogador não mexe mais o boneco (teclado e mouse
  travados, tela escura com a borda vermelha) e é levado para um planeta de Tropa ao acaso (Oa, Korugar, Ysmault, Odym,
  Zamaron, Nok ou Okaara — nunca a Gênese nem Ryut). Ele voa sozinho até qualquer ser vivo (criaturas, NPCs, aliados ou
  não; jogadores não) e mata até se saciar: **25 a 30 mortes**. Sem ninguém por perto por 15 s, o anel o leva para outro
  planeta. Saciado, o controle volta e a fome some por mais uns dias. Comando de teste: `/lantern frenzy [stop]`.

## 0.39.4 — Textos que cabem na tela

- **Bateria Cinzelada:** clicar nela explica no chat, com título e passos numerados (vazia: o Ritual da Bateria; em andamento; cheia). Não repete em menos de 4 s.
- **Mensagens no meio da tela:** a barra de ação, o título e o subtítulo não quebram linha no Minecraft. Quando não cabem na largura da tela, vão inteiros para o chat (sem repetir em 6 s); título e subtítulo aparecem cortados com "…".
- **HUDs e menus em interface grande** (testado em 427x240 e 480x270): HUD do anel (posto, afinidade, status em várias linhas), painel de missão (objetivo atual e dica quebram em linhas), aviso de missão nova, roda de construtos (a ficha vai para o lado ou a roda encolhe), diário (altura se ajusta, abas visíveis), perfil, oficina (modo compacto), árvore da luz (ficha do nó dentro da tela), mapa estelar, comunicador, ligação, guilda, quadro de contratos, portal e diálogo.
- As técnicas (Y, U, I) não ficam mais por cima da barra de construtos.

## 0.39.5 — Inglês completo

- Com o jogo em inglês, nada mais aparece em português (fora os nomes próprios e os nomes dos comandos, como /lantern mission_complete).
- Trajes: Specter, Herald of Terror, Guiding Star, Genesis, Phoenix, Pilgrim, Shaman, Treasurer, Plunderer, Ossuary, Reaper, Patroller, Sentinel, Boiling Blood, Sapphire, Star Heart.
- Guildas das Tropas (e o dono "Conselho da Tropa") são traduzidas na hora de mostrar; guildas de jogadores mantêm o nome que o jogador deu.
- Livro do Arquivo da Fonte com nome traduzido; moradores da Terra com título traduzido (Dra./Dr., Dona/Ms., Seu/Mr.), inclusive em mundos antigos.
- Respostas e ajuda dos comandos de teste (/lantern help, cheio, maximo, nivel, missao_*, poder, morte, fonte...) traduzidas.
- Descrição do mod e comentários do lanterna-common.toml em inglês e português.

## 0.39.6 — Máscara, energia, Nok e Odym

- **Máscara:** novo cartão na Personalização ("Máscara: usando/retirada"). Sem máscara, a cabeça fica com a skin do jogador (rosto, cabelo, chapéu) e as peças 3D da cabeça somem.
- **Anel sem energia (0%):** a aura em volta do corpo apaga, a luz do "Iluminar" apaga e as partes do traje que brilham (lentes, emblema, fibras) ficam apagadas, para todos os jogadores verem. O Anel Branco nunca descarrega.
- **Minérios:** Fragmento de Pavor em Korugar (24 veios de 8, de y -60 a 72; antes 10 de 6 só abaixo de 0). Lágrima Índigo em Nok (20 veios de 7 e 60 gotas no teto das cavernas; antes 8 de 5 e 30).
- **Ves'Kai feridos:** textura própria (curativos, cortes, cores apagadas, brilho fraco), ficam ajoelhados apoiados no cajado com as duas mãos e não andam até serem curados. Antes, por um defeito, nenhum Ves'Kai nascia ferido. Agora 35% dos moradores nascem feridos, a base de Nok mantém até 4 feridos em volta (até 12 Ves'Kai) e a cidade de Nok tem 60% mais moradores.
- **Odym:** Ecos Cinzentos sobem nas ilhas a cada 14 s (antes 25 s), até 5 por perto (antes 3), mais vezes em dupla, e o spawn normal ficou mais frequente.

## 0.40.0 — Construtos que se formam, Broca e trocas

- **Trocas:** nenhum povo tranca a troca por falta de respeito (nem Tropa inimiga). Cada ponto que falta (e cada ponto negativo) deixa tudo 20% mais caro, até +200%, e o povo avisa. Cada troca feita assim devolve 1 de respeito. Só não negociam: Guardiões em serviço, Zaëlith de luto e quem viu você matar um dos seus nos últimos 5 minutos. Shift + clique abre a troca mesmo com o povo bravo com sua Tropa.
- **Ves'Kai:** 3 Lágrimas Índigo → 1 Maçã Dourada; 4 Maçãs Douradas → 9 Moedas de Gratidão (além de 1 → 2). Ves'Kai de mundos antigos recebem as trocas novas.
- **Formação dos construtos:** parede, ponte e jaula aparecem bloco a bloco: primeiro as arestas de luz crescem, depois o miolo enche e dá um clarão. Um fio de luz fino sai do anel, corre até o construto e encaixa nele (anel de encaixe na ponta) enquanto ele se forma. Martelo, mão, punho, rajada, aríete e cristal: a energia espirala até o lugar e o fio do anel encosta neles ao nascer.
- **Picareta:** agora fica na frente da mão, apontada para a mira, batendo; ligada ao anel pelo fio.
- **Broca (novo construto, todas as Tropas, nível 2, segure a tecla):** um míssil de luz com aletas na cauda e três coroas dentadas na ponta girando em sentidos alternados. Vai até a parede (até 4,5 blocos) e abre de uma vez um túnel 3x3 com 2 de fundo (5x5 no nível 4); não pega obsidiana e blocos mais duros. Custa 2 de carga por tick e mais pelos blocos quebrados.

## 0.41.0 — Sóis, buracos negros, Mogo distante e correções

- **Anel Branco (BUG 01):** quem está juntando os sete anéis (missão Gênese ativa ou já feita) pode falar com qualquer Guardião ou líder de planeta: ele lista no chat o que falta (anel e/ou relíquia de cada planeta, e onde conseguir). O Guardião de Oa oferece a próxima linha de qualquer planeta que falta; os outros, a do próprio planeta. Não depende mais de nível, de outra linha ativa nem de falar com o Guardião certo (Ysmault, Nok).
- **Prova da Bateria (BUG 02):** inimigos e ondas nascem sempre num chão livre a pelo menos 12 blocos da Bateria Central, perto da altura do jogador, fora de líquidos e nunca em cima dos blocos da bateria.
- **Anel Verde dormindo:** 6% por noite (antes bem mais) e só a partir da 4ª noite dormida (config `chance_verde_por_noite` e `noites_minimas_verde`).
- **Anel Negro no single-player:** a chance de corromper ao morrer sobe 0,4% a cada morte sem corromper (até +10%; volta a zero quando corrompe). Morrer para um Lanterna Negro conta como o Ceifador. Em Ryut, a cada 45 s, Lanternas Negros (até 2 por perto) caçam quem tem anel e nível suficiente.
- **Armaduras de outros mods:** o nível não soma mais pontos de armadura (que o Minecraft limita a 30 e brigava com armaduras de outros mods). Agora o nível dá **defesa**: corta até 35% do dano depois da armadura, junto com qualquer armadura. O perfil e a mensagem de subir de nível mostram a defesa.
- **Mogo distante:** agora fica a 25–45 mil blocos do centro (uns 20 a 30 s de hiperpropulsão) e muda de lugar sozinho a cada 20 minutos quando ninguém está nele ou perto dele. Mundos antigos: na primeira vez que o servidor abre, ele já vai para longe. Nunca fica perto de planetas, sóis ou buracos negros.
- **Sóis:** além do Sol grande (Hélio), estrelas amarelas, laranja, brancas, azuis (pequenas e furiosas) e gigantes vermelhas aparecem nos setores vazios do espaço, longe do centro. A gravidade delas é muito mais forte que a dos planetas e puxa até 3 raios de distância (mesmo acelerando). A até 1,6 raio queimam (fogo e dano que atravessa a resistência do anel); entrar nelas é morte.
- **Buracos negros:** esfera preta com disco de acreção girando e anel de luz. Puxam tudo em até 40 vezes o raio do horizonte, cada vez mais forte; perto do horizonte as forças de maré machucam e quem passa dele morre (nem a Segunda Chance do Mogo salva). O Abismo fica entre Nok e Odym; os outros estão espalhados.
- **Avisos:** o painel do espaço mostra o sol ou buraco negro mais perto (seta, nome e distância; pisca em vermelho dentro do alcance) e a barra de ação avisa quando a gravidade pega. A hiperpropulsão freia sozinha ao chegar perto, e é ela que tira você de lá. Naves, criaturas e itens soltos também caem.
- **Texturas dos planetas:** Oa, Korugar, Ysmault, Odym, Zamaron, Nok, Okaara, Ryut, Gênese e o Sol redesenhados em 1024x512 (relevo, continentes, mares, calotas, nuvens e detalhes de cada mundo). Planetas gerados com o dobro da resolução e relevo.

## 0.42.0 — Visão de longe, Lanternas lendários e Hanks

- **Visão de longe no espaço:** o servidor manda 5 vezes por segundo onde estão os outros jogadores do espaço (até 9 mil blocos), sem carregar chunk nenhum. Até 64 blocos aparece o jogador de verdade; até ~450, o boneco com a skin dele inclinado no voo e a aura da Tropa; mais longe, uma luz na cor da Tropa (sempre grande o bastante para ser vista) com o rastro do voo. Quem pilota nave aparece como uma luz maior. Nome e distância aparecem embaixo de cada um. Entre os pacotes a posição é prevista pela velocidade, então dá para acompanhar até alguém em hiperpropulsão.
- **Planetas lendários (fixos, a 50 mil blocos do centro, cada um num setor):** Vigília Esmeralda (Hal Jordan, Verde), Cofre de Larfleeze (Larfleeze, Laranja), Fornalha Rubra (Atrocitus, Vermelho), Remanso Azul (Santo Andarilho, Azul), Silêncio Índigo (Índigo-1, Índigo), Coração Violeta (Carol Ferris, Violeta) e Necrópole (Mão Negra, Negro). Aparecem no mapa estelar; o chão de cada um fica numa região própria do mundo do tipo do planeta. Na primeira visita a arena é montada no pouso (disco com pilares de luz na cor da Tropa e trono).
- **Os lendários:** trajes próprios (capas, golas, ombreiras), barra de chefe, vida alta (850 a 1024), golpes fortes, uma onda de energia a cada 8–12 s, e não saem da arena. Sozinhos por 30 s, voltam ao trono e se curam.
  - **Tropa inimiga:** luta de verdade. Aos 66% e 33% de vida chamam dois Lanternas da Tropa. Ao morrer, todos que lutaram (até 128 blocos) ganham 1.500 de experiência, a Insígnia do lendário, 3 Fragmentos Lendários e 3 diamantes; o servidor anuncia. Ele volta em 30 minutos.
  - **Mesma Tropa ou aliada:** clique nele para um duelo de treino. Ninguém morre: o jogador para em meio coração e o lendário em 12% da vida. Vencer dá 500 de experiência, 1 Fragmento Lendário e a Insígnia (garantida na primeira vitória, 25% depois); perder dá um pouco de experiência e regeneração. Um duelo a cada 20 minutos por lendário; no máximo 3 minutos de duelo.
  - **Sem anel:** o lendário não briga.
- **Hanks:** o planeta-máquina que a Tropa Amarela construiu. Anda pelo espaço como o Mogo (volta de 40 min, a 40–55 mil blocos do centro, muda de setor a cada 25 min se ninguém estiver nele ou perto). Mundo próprio: placas de metal escuro com veios de luz amarela, torres, respiros, três núcleos de energia e a cidadela do Sinestro ao norte do pouso. Não tem ar (só com o anel). Quem é de Tropa inimiga dos Amarelos é atacado por sentinelas Amarelas a cada 40 s.
- **Missões Amarelas (nível 25+, oferecidas sozinhas):** O Planeta-Máquina (achar e pousar em Hanks), Os Três Núcleos (ficar 5 s junto de cada núcleo: leste, oeste e sul) e A Prova de Sinestro (vencer o duelo na cidadela). Recompensas: Méritos, Fragmentos Lendários e Fragmentos de Pavor.
- **Itens novos:** Insígnia de cada lendário e Fragmento Lendário (moeda da próxima saga).
- **Comandos de teste:** `/lantern legendary <id> go|revive`, `/lantern hanks go`, `/lantern hanks mission <1-3>`.

## 0.43.0 — HUD limpo, corações numa linha e nível 150

- **HUD do anel (canto de cima, à esquerda):** só o essencial: cor e nome da Tropa, nível, barra de bateria com a porcentagem e um fio dourado de experiência. Voo, bateria de bolso e anel desligado viram etiquetas pequenas que só aparecem quando importam. Afinidade, posto e o caminho de casa ficam no perfil e no diário.
- **Painel de missão:** título com o andamento (ex.: 2/3), só o objetivo de agora (com barra quando tem contagem) e a distância com seta. Objetivos feitos e próximos ficam no diário (M); a dica de caminho aparece no marcador da tela.
- **Painel do espaço:** os 3 corpos mais perto, o sol ou buraco negro mais próximo e o aviso de oxigênio só quando falta.
- **Corações numa linha só:** a vida não empilha mais várias fileiras. Uma fileira de 10 corações troca de cor a cada 20 de vida (vermelho, laranja, amarelo, verde, ciano, azul, roxo, rosa, branco); a camada de baixo aparece por trás. No meio vai o número (vida/máxima) e a absorção aparece em dourado. Envenenado, murchando ou congelado mudam a cor. O que se perde fica um instante em branco.
- **Nível máximo 150:** a Prova da Emoção continua no nível 50. Do 50 em diante cada nível custa 2.100 + 25 por nível. Vida extra, força dos construtos e a defesa do nível (até 60% no 150) continuam subindo. Lendários dão mais experiência: 4.000 ao derrotar, 1.200 ao vencer um duelo.
- **Armadura do anel:** quem tem um anel ganha 20 de armadura, 12 de dureza e 40% de resistência a empurrão (como netherite completa), mesmo sem armadura; soma com qualquer armadura (o Minecraft limita em 30 de armadura e 20 de dureza).

## 0.44.0 — Lendários com nomes e raças próprias

Os oito Lanternas lendários agora são personagens do próprio mod, cada um o maior campeão da sua Tropa, com raça e visual novos (as arenas, os planetas, as recompensas, os duelos e o Hanks continuam iguais; o nome muda sozinho nos mundos antigos e quem já nasceu ganha o corpo novo ao carregar):

| Tropa | Lendário | Raça | Planeta |
|---|---|---|---|
| Verde | Kael Ardent | humano | Vigília Esmeralda |
| Amarela | Tarvok, o Ordenador | vekthar: pele cinza, crista óssea alta, olhos dourados | Hanks (cidadela) |
| Vermelha | Grath, a Fúria Rubra | brakhul (corpo grande): pele carvão com rachaduras de fogo, chifres e presas | Fornalha Rubra |
| Laranja | Mizzuk, o Guarda-Tesouro | gobrin (corpo pequeno): orelhas enormes, nariz comprido, olhos amarelos | Cofre Laranja |
| Azul | Irmão Aurel | serenim: pele azul-clara, olhos brancos que brilham, barbatanas e gema na testa | Remanso Azul |
| Índigo | Nhalé, a Silente | nhai: pele escura, tatuagens índigo que brilham, coque alto | Silêncio Índigo |
| Violeta | Seraphine Vale | humana | Coração Violeta |
| Negra | Malachar Dusk | humano corrompido (pele cinza, veias negras, olhos brancos que brilham) | Necrópole |

As raças novas são só dos lendários: não aparecem nos NPCs comuns. A missão Amarela de Hanks agora é "A Prova de Tarvok".

## 0.45.0 — Sóis e buracos negros mais bonitos

- **Espaçamento:** dois sóis ou buracos negros gerados nunca ficam a menos de 22 mil blocos um do outro (antes podiam ficar a uns 5 mil).
- **Cores:** nove tipos de estrela com a mesma chance: gigante vermelha (a maior), laranja, amarela, branca, azul (pequena e furiosa), ciano, verde, violeta e rosa. Antes quase todas pareciam vermelhas ou amarelas, porque a textura era laranja e puxava tudo para essa cor; agora a textura é neutra e cada estrela fica na cor dela.
- **Sóis:** superfície granulada com manchas e filamentos, miolo quase branco e borda mais escura e quente, um brilho por cima da superfície, coroa, raios de luz finos girando devagar e um halo grande.
- **Buracos negros:** sombra preta densa (um disco opaco), disco de acreção grosso e turbulento girando mais rápido perto do centro, o lado em que o gás vem na sua direção mais brilhante, a luz de trás do disco curvada por cima e por baixo da sombra (lente), anel de fótons fino colado na sombra e um brilho quente em volta.

## 0.46.0 — Bosses das Tropas

Cada planeta de Tropa ganhou um segundo chefe, sem tirar o que já existia:

| Boss | Planeta | Vida | O que faz |
|---|---|---|---|
| Karvhul, o Forjador Rubro | Ysmault | 650 | Martelada em área com fogo, correntes que puxam; na fase 2 entra em fúria (mais rápido) |
| Vesk Morrath, o Carcereiro | Korugar | 540 | Agarra, golpe de pernas com veneno; na fase 2 espalha cegueira e fraqueza em volta |
| Ghor'Maddu, a Arca Viva | Okaara | 680 | Pinça, chuva de moedas que empurra; engole itens do chão, se cura e cresce (até 8 vezes) |
| Seraphel do Vitral | Odym | 560 | Flutua, raio de luz, se cura; só toma dano cheio quando fica vulnerável (5 s a cada 15 s) |
| Gêmeos Velados | Nok | 600 | Gancho que puxa, dividem a dor (15% volta para quem bate); na fase 2 se separam e batem em área |
| Calithe, Rainha do Espelho | Zamaron | 560 | Investida, estilhaços em área; espelho que devolve flechas e projéteis (4 s a cada 12 s) |
| Morthaal, Coletor de Lanternas | Ryut | 900 | Ceifada em arco com wither, solta almas (3 espíritos por 25 s) |
| Verdan, o Arquiteto | Oa | 480 | Martelo em área, ergue uma prisão de vidro em volta do alvo (5 s); na fase 2 ataca bem mais rápido |

- **Como chamar:** depois de vencer o chefe do planeta naquele mundo, use o altar do planeta agachado (shift + usar) com 8 minérios do planeta e nível do planeta + 5.
- **Fase 2** aos 45% de vida, com aviso na tela; barra de boss na cor da Tropa.
- **Morte:** o boss tomba (animação de 2 s) e o corpo fica 3 s antes de sumir.
- **Recompensa:** 1200 de XP para quem lutou, o drop do planeta, 2 fragmentos lendários e 4 diamantes.
- **Ovos de spawn** de todos no modo criativo, para testar.

## 0.47.0 — Inteligência (fase 3), comandos em inglês e espaço maior

### Conversa com o anel
- **Chat:** comece com `anel,` / `ring,` (ou `@anel`, `@ring`). A mensagem não vai para os outros: só você e o anel.
  Sem vírgula (`anel me leve para Oa`) também funciona para pedidos claros; frases comuns ("anel verde é demais") seguem no chat.
- **Voz:** aperte **Ç** (tecla `;` no teclado americano; muda em Controles) e fale. Usa o reconhecimento de fala do
  próprio Windows: o ditado livre precisa de "Reconhecimento de fala online" ligado (Configurações > Privacidade > Fala);
  sem ele, o anel entende uma lista de frases (destinos e comandos). No Mac e no Linux, use o chat.
- **O anel fala:** as respostas saem em voz alta com as vozes do Windows (Mac: `say`; Linux: `espeak-ng`), cada Tropa
  com um tom. Desliga em `config/lanterna-client.toml` (`voz_do_anel`).
- **O que ele entende (PT e EN, com erro de digitação):** "me leve para Zamaron" / "take me to Korugar" (liga o piloto
  automático), "me leve para casa" (planeta da sua Tropa), "pare", carga, nível, missão, onde estou, distância até um
  lugar, perigos por perto (com direção), ligar/desligar, voar/pousar, recitar o juramento, quem é você, ajuda, piadas,
  "fale sobre <planeta>". Cada Tropa responde do seu jeito.

### NPCs que conversam
- Fale no chat olhando para um morador, um Lanterna NPC, um pirata ou um alienígena (até 6 blocos): ele responde no
  jeito do povo dele (Brakkari grosseiros, Ghallos espertinhos, Silentes calados...).
- Lembram de você (contam as conversas e cumprimentam pelo nome). Elogio dá +1 de respeito com o povo (uma vez a
  cada 10 min); ofensa tira 1, e Brakkari e piratas partem para a briga.

### Chefes mais espertos (todos os chefes de planeta, das Tropas e os lendários)
- **Ameaça:** escolhem o alvo por dano causado, distância e vida baixa; em grupo, trocam de alvo.
- **Quem foge:** longe por ~4 s, o chefe salta até você (rastro de energia).
- **Quem voa:** no alto por ~3 s, um raio puxa você para o chão (com dano).
- **Esquiva** de flechas e tiros (mais nas fases 2 e 3). **Escudo** levantado demais é quebrado.
- **Fúria** depois de 3 min de luta: +15% de velocidade e +25% de dano.

### Lanternas lendários
- Escalam com quem luta: vida efetiva = 1,4 × (1 + 1,6 × nível/150) × (1 + 0,8 × (jogadores − 1)); dano =
  1,7 × (1 + 1,4 × nível/150) × (1 + 0,15 × (jogadores − 1)). O pico da luta fica até ele se curar sozinho.
- A onda vem mais vezes com mais gente; os ajudantes passam de 2 para até 6. A barra mostra o nível e quantos lutam.

### Juramento por escrito
Na tela do juramento, **TAB** troca para o modo escrito: digite cada palavra (sem precisar de acento, maiúscula ou
pontuação). Letra errada recomeça a palavra.

### Comandos em inglês
`/lanterna` virou **`/lantern`** e `/guilda` virou **`/guild`**, com todos os subcomandos e opções em inglês
(ex.: `/lantern choose <corps>`, `/lantern ring <corps>`, `/lantern source oath`, `/guild create <name>`).
`/lantern help` lista tudo.

### Espaço
- Os planetas das Tropas ficam 4x mais longe da Terra (12 a 26 mil blocos) e a pelo menos 10 mil blocos uns dos outros.
  O Abismo foi junto (entre Nok e Odym). Planetas gerados e sóis não nascem colados nos planetas das Tropas.
- O Sol gigante perto da Terra (que não dava para alcançar) saiu.

### Correções
- Piloto automático da nave: ao sair da nave depois da viagem, você sai no planeta de destino, ao lado da nave
  (antes voltava para o mundo de onde partiu e a nave ficava no outro).
- Tiros de plasma acertando certos chefes travavam o jogo no cliente.

### Estruturas
- **Arenas do desafio** (todos os planetas): piso desenhado, 8 colunas com capitel ligadas por arcos, estandartes da
  Tropa, arquibancada de 3 degraus com 4 portões, braseiros e obeliscos em volta do altar.
- **Bases dos planetas:** colunas, toldo com lanternas penduradas, bancos, braseiros e estandartes.
- **Oa:** 12 colunas com arcos em volta da praça dos Guardiões. **Gênese:** 7 colunas (uma por Tropa) com arcos;
  a Rachadura do Nulo ganhou ruínas.
- **Arenas lendárias:** 10 colunas com arcos, estandartes, braseiros, obeliscos ao lado do trono e piso desenhado.
- Mundos antigos ganham isso sozinhos na próxima visita (a arena é refeita; os NPCs das bases ficam onde estão).

## 0.48.0 — Cidades únicas, Cidade Aurora, o núcleo de Hanks e voz offline

**Precisa de um mundo novo.** Mundos criados antes continuam com o desenho antigo (o mod guarda qual desenho o mundo usa e não mexe no que já existe).

- **Uma cidade por planeta das Tropas** (cerca de 440 blocos de diâmetro, mais o anel de 600 com a arena): tudo nasce junto com o terreno, nas threads de geração do mundo. Antes o servidor construía bloco a bloco e travava de 30 a 60 segundos; agora o tick fica entre 10 e 30 ms.
  - Centro: o marco do povo (torres, prédios, praças) e mais de 130 casas, com a mesma densidade de antes.
  - Quartel da Tropa ao sul, com a Bateria Central: o guardião e o mestre ficam fixos em volta dela. A arena fica na borda leste.
  - Casas mobiliadas: cama, baú e barril com itens do planeta (flores e lírios em Zamaron, ouro e mercadorias em Okaara...), bancada, fornalha ou defumador, a oficina de cada povo, estante, vasos, mesa, tapete e luz.
- **Oa**: o Conselho dos Guardiões mora no palácio central, que tem as mesmas portas por nível. A ilha voadora saiu. Os 3 Guardiões da chegada e o mestre ficam atrás da Bateria Central.
- **Cidade Aurora** (Terra) no lugar da Vila Aurora:
  - praça com fonte e o monumento da estrela cadente;
  - prefeitura com torre do relógio, mercado, escola, clínica, padaria e hortas;
  - 8 casas e 10 sobrados mobiliados;
  - o observatório, a Base Vigília e o terraço do Ritual no fim da avenida leste.
  - Em mundo normal ela nasce com o terreno, a 330 blocos ou mais do spawn. Em mundo plano é construída aos poucos na primeira entrada, como era antes.
- **Hanks**:
  - a superfície agora é mecânica: placas, blocos elevados, máquinas, trincheiras e poços de lava que soltam a energia do planeta;
  - a cidadela do lendário continua lá;
  - embaixo fica o núcleo, uma cúpula gigante com a esfera de energia, avenidas, pilares e prédios. É a cidade viva dos Lanternas Amarelos, que patrulham quem desce até lá. Um poço com escada leva até ela.
- **Voz com Vosk embutido**: segure a tecla de falar com o anel (Ç/;) enquanto fala.
  - Na primeira vez o mod baixa o modelo pequeno do idioma (português ~31 MB, inglês ~40 MB) para `config/lanterna/vosk`. Depois funciona sem internet, em Windows, Mac e Linux.
  - Se o Vosk não carregar, o reconhecedor do Windows continua como reserva.
  - O jar ficou ~26 MB maior por causa das bibliotecas nativas.

## 0.48.1 — Voz do anel com som de gente

- O anel agora fala com uma **voz neural** (Piper, de código aberto), bem mais natural que as vozes antigas do sistema. Roda no próprio computador e funciona sem internet.
- Na primeira fala, o mod baixa o programa do Piper do seu sistema (~20 MB) e a voz do idioma do jogo (~63 MB) para `config/lanterna/piper`. Enquanto isso, o anel usa a voz do sistema.
- Português: `pt_BR-faber-medium`. Inglês: `en_US-ryan-medium`. Dá para trocar em `config/lanterna-client.toml` (`voz_neural_pt`, `voz_neural_en`; outras opções: `pt_BR-cadu-medium`, `pt_BR-jeff-medium`, `en_US-lessac-medium`, `en_US-joe-medium`...).
- Cada Tropa tem um tom: a voz fica um pouco mais grave (Vermelha, Negra, Amarela) ou mais aguda (Azul, Violeta, Branca), sem mudar a velocidade. Segue o volume geral e o de "Vozes" do jogo.
- Se algo não funcionar neste computador, o anel volta sozinho para a voz do sistema. `voz_neural = false` desliga a voz nova.

## 0.48.2 — O anel tira dúvidas

Pergunte ao anel pelo chat (`anel, ...`) ou pela voz (segure Ç ou ;). Ele entende perguntas como "como eu faço...", "como consigo...", "onde acho...", "receita de...", "how do I...", "where can I find...".

- **Receitas:** "como faço uma fornalha", "receita da bateria cinzelada", "como eu faço a bateria verde". O anel lê as receitas de verdade do jogo, inclusive as de outros mods, e diz:
  - os ingredientes e a arrumação na bancada;
  - ou a fornalha, o alto-forno, o defumador, a fogueira, o cortador ou a mesa de ferraria;
  - e quantas outras receitas existem.
- **Missões:** "como faço essa missão" explica a missão que você está acompanhando. "como passo da missão o juramento" procura a missão pelo nome. A resposta traz:
  - a descrição e os passos, com o que já foi feito;
  - uma dica do tipo de objetivo;
  - onde fica (outro planeta, ou a distância e as coordenadas).
- **Assuntos do mod** (`assets/lanterna/anel/duvidas.json`, 52 assuntos em português e inglês):
  - como conseguir o anel e o ritual de cada Tropa;
  - Bateria Cinzelada, Fragmentos Estelares, Cidade Aurora e a cratera;
  - recarga, voo, teclas, construtos, Oficina, afinidade, nível e postos;
  - missões, forja, chefes e Bosses das Tropas, lendários;
  - espaço, sóis e buracos negros, naves, contratos, respeito e trocas, Tropas inimigas, morte;
  - juramento, Fonte, Árvore da Luz, Corações, Prova da Emoção, Porta Estelar, técnicas, palácio;
  - Mogo, Hanks, guildas, energia, comunicador, câmera, voz, comandos, Lágrimas Índigo, perfil, armadura e cidades.
- Correção: "O Juramento do Medo" e "O Juramento do Amor" (estava "da").

## 0.48.3 — /lantern choose

- `/lantern choose <tropa> [jogador]` voltou a funcionar. O comando procurava o argumento com outro nome ("tropa" em vez de "corps") e dava "erro inesperado" em qualquer servidor ou mundo.

## 0.48.4 — O anel entende mais perguntas

- Frases que o anel não reconhecia como pedido agora também são procuradas nas dúvidas. Antes, ele respondia "Não entendi".
- Exemplos que passaram a funcionar:
  - "qual a receita do anel vazio", "o que eu preciso pra forjar o anel" e "onde fica a cidade aurora";
  - "como eu subo de nível rápido", "quais são as tropas" e "o que é o mogo";
  - só o nome do assunto, como "jade viva" ou "lendários".
- Perguntas que antes viravam um comando agora são respondidas como pergunta:
  - "quem são os inimigos da tropa verde" não procura mais perigos por perto;
  - "tem como eu voar?" não sai voando;
  - "bateria cinzelada" não mostra mais a carga.
  
  Pedidos sobre você mesmo continuam funcionando como antes: "qual a minha carga", "onde estou" e "voar".
- "me ajuda com a missão do juramento" acha a missão pelo nome.
- Assuntos novos: as 9 Tropas e os minérios de cada planeta.
- As perguntas sem resposta ficam guardadas em `config/lanterna/perguntas_sem_resposta.txt`, só no computador do jogador, para melhorar as respostas nas próximas versões.

## 0.48.5 — Praça da Bateria, marcadores e moradores (cidade única)

- **Praça da Bateria Central** (no quartel da Tropa) ganhou o que ficava na base antiga:
  - a **Forja do Espectro** e a **bateria da Tropa**, a oeste da Bateria Central (Nok e Ryut não têm a bateria comum);
  - **3 alvos de treino**, a leste.
  
  Tudo é reposto sozinho quando alguém chega perto, inclusive em mundos já criados na 0.48.
- **Marcadores das missões:** num servidor, as missões nasciam depois de o mundo abrir e guardavam os pontos antigos. Agora elas nascem antes, e os pontos são traduzidos para o desenho novo. O juramento e o Chamado da Fonte apontam para a Bateria Central do quartel, não mais para a praça antiga da megacidade.
- **Nativos nas cidades:**
  - em servidores com distância de simulação pequena, quase nenhuma casa contava e a cidade ficava vazia; agora contam todas as casas carregadas;
  - uma obra em andamento em outro lugar (a Cidade Aurora num mundo plano, por exemplo) não segura mais a chegada dos moradores.

## 0.48.6 — O anel entende melhor a fala

- **Nomes do mod na voz:** o reconhecimento de fala só conhece palavras comuns, então os nomes do mod chegavam errados. Agora cada pedaço da frase é comparado pelo **som** com os nomes do mod (`ia/Vocabulario`), e o nome certo entra no lugar. Exemplos:

  | O Vosk ouviu | Vira |
  |---|---|
  | "noque", "no que", "nock" | Nok |
  | "zamarão", "sama rom" | Zamaron |
  | "coro gar" | Korugar |
  | "is malte" | Ysmault |
  | "o cara" | Okaara |
  | "o dim" | Odym |
  | "riute" | Ryut |
  | "ranks" | Hanks |
  | "jeneses" | Gênese |

  - Depois de "para", "pra", "em" ou "sobre", a comparação aceita mais diferença, porque o que vem depois é quase sempre um lugar.
  - Nomes curtos (Oa, Nok) só trocam com o mesmo som: "de novo" e "nó" continuam como estão.
- **Várias tentativas do Vosk:** ele devolve as 6 frases mais prováveis, e o anel fica com a primeira que vira um pedido que ele entende.
- **Sinônimos** viram uma forma só:
  - "meu planeta", "seu planeta", "planeta natal", "minha base" e "o quartel" viram **casa**;
  - "me manda pra", "bora pra", "vamos pra", "quero voltar pra", "volta pra" e "me teleporta pra" viram **me leve para**;
  - em inglês, "go home", "go back to", "send me to" e "take us to" também funcionam.
- **Um assunto por planeta:** a Tropa e a emoção, o povo, o chefe e o drop, o minério, o nível para forjar e o ritual da forja, além de Gênese. "O que dropa o Vigia Partido" agora responde com Oa.
- Mais verbos de pergunta: "como arrumo", "como arranjo", "como tenho", "como volto", "como curo"...
- Conferido num **servidor dedicado** com um jogador conectado, num mundo novo:
  - a forja e a bateria estão na praça da Bateria Central;
  - os 3 alvos de treino ficam a leste;
  - os moradores chegam;
  - o marcador do juramento aponta para a Bateria Central do quartel.
- Teste: `-Pmp=1` conecta o cliente de teste a um servidor em `localhost:25565` (cena `pracamp`).

## 0.48.7 — Acabamento das construções

As construções eram desenhadas bloco a bloco sem olhar os vizinhos, e por isso pareciam "scriptadas". Esta versão corrige isso (`cidade/Acabamento`).

- **Vidros finos, grades, cercas, muros e escadas:** o jogo refaz as ligações quando o pedaço do mundo termina de nascer. O vidro emenda no vidro e na parede, a cerca na cerca e a escada faz a quina. Na Cidade Aurora, quase todos os vidros finos ficaram ligados.
- **Lampiões:**
  - ficam pendurados quando há teto em cima e de pé quando há chão embaixo;
  - soltos no ar, ganham uma corrente até o teto ou um poste de cerca até o chão;
  - os lampiões que eram usados como "bloco de luz" dentro do teto agora ficam pendurados embaixo dele;
  - os das portas ficam presos num braço da viga.
- **Tochas de pé sem chão** viram tochas de parede.
- Depois de todas as peças de um pedaço do mundo, os lampiões são conferidos de novo, porque uma peça vizinha podia apagar o apoio de outra. A limpeza das árvores não apaga mais troncos descascados, que são os das construções.
- **Mercado da Cidade Aurora:** postes de tronco, toldo listrado (cor e branco) caído para a frente, balcão de laje, caixotes e lampião pendurado.
- **`/lantern acabar [raio]`** (operador, raio padrão de 64 e máximo de 128) conserta o que já foi gerado em volta de quem chamou. Na Cidade Aurora antiga, os lampiões soltos caíram de 226 para 8 e os vidros ficaram ligados.

## 0.48.8 — Voz consertada, água, fome, Terra e mira

- **Voz do anel** (vídeo de teste do jogador):
  - **Pausas:** o Vosk fecha um trecho a cada pausa, e só o último trecho chegava ao anel. Por isso, falando devagar, o começo da frase sumia ("antes", "desarmar o"...). Agora todos os trechos são guardados e juntados. Se a junção não vira um pedido que o anel entende, ele tenta as outras frases prováveis de cada trecho.
  - **Acentos no Windows:** a biblioteca do Vosk entrega UTF-8, mas no Windows o texto era lido como cp1252, e "faço" virava "faÃ§o" e "nó" virava "nÃ³". Agora o texto volta aos bytes originais e é lido como UTF-8.
  - **Nomes curtos:** depois de "para/pra/pro/em", Oa também é reconhecido como "um", "boa", "ora" e "piora", e Nok como "nó", "nós", "noque" e "nock".
  - **Cores:** "o planeta dos lanternas azuis", "da tropa vermelha", "dos roxos" e "the blue lantern planet" viram o planeta daquela Tropa.
  - **Receitas no chat:** a arrumação aparece curta, como `PPP / P-P / PPP (P = Pedregulho)`. Na voz, o anel fala só os ingredientes.
  - Soltar a tecla espera 0,45 s (antes, 0,25 s) para não cortar a última palavra.
- **Anel na água:**
  - ligado, ele dá o ar: o fôlego não acaba e gasta 1 de carga por segundo submerso, como no espaço;
  - voando com o anel não se "nada" mais: o Ctrl acelera de verdade (cerca de 26 blocos/s no teste) e o corpo não fica de cabeça para baixo;
  - a água freia menos o voo.
- **Fome:** com o anel no dedo, a fome e a saturação ficam sempre cheias.
- **Entrar na Terra:** a metade de baixo da Terra fica abaixo do chão do espaço (−500). Quem descia por ali era puxado de volta pelo servidor a cada tick, e servidor e cliente se desencontravam: o jogador ficava preso, aparecendo parado em outro lugar para os outros. Agora:
  - descendo dentro do contorno da Terra, o jogador entra nela;
  - fora dele, o cliente para de descer antes do chão.
- **Mira da câmera (F5):** só um ponto na cor da Tropa, sem tracinhos e sem contorno.

## 0.48.9 — Praça da Bateria sem as fontes

- As quatro fontes de água nas diagonais da praça da Bateria Central saíram, em todos os planetas das Tropas.
- Em mundos já gerados, elas somem sozinhas quando alguém chega perto da Bateria Central: a água vira chão da praça (no mesmo xadrez) e a coluna do meio sai.
- Só água e os blocos da própria fonte são mexidos, e a água que tinha escorrido pela praça também é limpa.

## 0.48.10 — Entrar no cargueiro mercador

- Antes, o cargueiro mercador dos encontros no espaço dizia "essa nave não é sua" e não deixava entrar.
- Agora, clicando na nave, qualquer jogador entra no porão. O mercador espera lá dentro, num lugar livre perto da entrada (um por nave), e negocia com Shift + clique direito. A porta leva de volta para onde a nave estava.
- Quem entra faz o cargueiro esperar até 10 minutos antes de ir embora.

## 0.48.11 — O anel ouve o microfone certo

- **Por que o anel ouvia uns jogadores e outros não:** o anel gravava do "dispositivo de gravação padrão" do Windows. O Simple Voice Chat escolhe o microfone à parte, então quando o padrão do Windows é outro (a webcam, um microfone desligado, o "Mixagem estéreo"...), o anel gravava silêncio e dizia "não ouvi nada", mesmo com o voice chat funcionando.
- **Escolha do microfone:**
  - `microfone = "auto"` (o padrão) usa o mesmo microfone escolhido no Simple Voice Chat, lido de `config/voicechat/voicechat-client.properties`; sem ele, o padrão do sistema.
  - **`/lanternmic`** (no cliente, cada jogador o seu) lista os microfones; `/lanternmic <número>` escolhe e `/lanternmic 0` volta ao automático.
- **Formatos:** microfone que não grava em 16 kHz mono agora grava no formato dele (48 ou 44,1 kHz, estéreo...) e é convertido.
- **Volume:** microfone baixo ganha até 4x de volume antes do reconhecimento.
- **Aviso:** se a gravação foi só silêncio, o anel avisa qual microfone ouviu e sugere o `/lanternmic`. A lista de microfones também vai para o log.

## 0.48.12 — Chefes mais duros, lendários no nível 60 e o arsenal da Morte

- **Chefes (todos, menos os lendários):** vida +60%, dano +35% e mais armadura. A cada 8 a 14 segundos de luta (mais rápido na segunda fase) eles usam um poder de controle, em rodízio, com um brilho e um som de aviso um segundo antes:
  - **Silêncio:** quem está perto fica 4 a 6 s sem fazer construtos;
  - **Prisão:** o alvo fica preso no lugar por 2,5 a 3,5 s, entre correntes de luz, e sem voo;
  - **Queda:** quem está perto perde o voo por 3,5 a 5 s (cai); o voo volta sozinho depois.
- **Morrow (Odym):** os cinco faróis voltaram. Na troca de fase, se a arena não tiver os faróis, cinco sobem do chão em pentágono, apagados; é preciso reacender cada um com uma Pérola do Amanhã.
- **Lendários:**
  - lutam sempre no **nível 60** (a força só sobe com o número de jogadores), batem mais forte e usam muito mais construtos: martelo, rajada de três punhos, chuva de disparos em volta do alvo, prisão de luz e silêncio do anel;
  - só dá para enfrentá-los a partir do **nível 50**. Jogador de Tropa inimiga abaixo disso que chega perto ou bate é derrubado num golpe, mas não morre: sobra pouca vida e ele é arremessado para fora do planeta, no espaço;
  - jogador de Tropa aliada abaixo do 50 que pede um duelo ouve que ainda não é hora de treinar.
- **Anel Branco:** a afinidade dos sete anéis usados no Altar Branco é somada (até o máximo) e vai para o anel Branco. Ele também faz **todos os construtos das outras Tropas, menos os da Tropa da Morte**, inclusive os da Árvore da Luz sem precisar comprar os nós. Na roda, cada Tropa é uma página: a rodinha do mouse ou as setas trocam.
- **Tropa da Morte, construtos novos:**
  - **Farejar:** lista quem carrega um anel até 400 blocos (distância e direção), solta um rastro de fumaça até cada um e faz os mais perto brilharem; mostra também quem tem anel em outros mundos;
  - **Drenar Vida:** suga a vida do alvo na mira e cura você com metade;
  - **Mortalha:** nuvem negra que cega, seca e deixa lentos os inimigos, e abafa anéis inimigos por 2 s;
  - **Túmulo:** cripta de luz negra que prende e seca o alvo.
- **Arenas com muro:** as arenas dos chefes nas cidades ganharam muro em volta (com portão para a estrada), e a estrada até elas ganhou muretas. Em mundos já gerados o muro sobe sozinho quando alguém chega perto da arena e a água que tinha entrado sai. O tanque de dentro da arena de Odym continua (é do Morrow).
- **Voz:** falar com o anel pela voz foi desligado; agora é só pelo chat. O anel continua respondendo em voz alta.
- **PvP:** o laser confere o acerto a cada tick (antes só de 4 em 4) e leva em conta onde o outro jogador esteve nos últimos 0,4 s, como nos jogos de tiro. O dano por segundo é o mesmo.

## 0.49.0 — Guia do Portador

- **Guia do Portador** (tecla **F9**, ou **/guia** / **/guide**): um tutorial que se folheia dentro do jogo, em português ou inglês conforme o idioma do jogo.
  - **14 capítulos:** Bem-vindo · O Anel e a Bateria · Voo, Espaço e Planetas · Construtos · As Nove Tropas · Missões, Nível e Contratos · Chefes e a Forja · Os Lendários · Receitas · Naves e Comércio · O Anel Branco · A Tropa da Morte · Prepare-se · Transmissão Interceptada.
  - As **teclas** aparecem com o nome que o jogador usa de verdade (se ele trocou o V por outra, o guia mostra a nova).
  - As **receitas** são as do jogo, desenhadas na grade 3x3: ingrediente com várias opções vai trocando, e passar o mouse mostra o nome.
  - Cada página lida fica marcada; o capítulo completo ganha um ✔, e o guia abre onde o jogador parou. O progresso fica no computador de cada um (`config/lanterna_guia.json`).
  - Quem ganha o anel e nunca abriu o guia vê um aviso discreto embaixo do painel do anel por alguns segundos.
  - **Prepare-se** lista o que já existe no mod e vai importar na próxima saga; **Transmissão Interceptada** é um gostinho, com trechos tarjados, do que vem por aí.
  - O texto fica em `assets/lanterna/guia/guia.json`, fácil de revisar ou ampliar.
- **Luz do traje no chão:**
  - debaixo d'água o tom da Tropa cobria só um pedacinho do fundo, porque a conta de "até onde a luz chega" não sabia que a água apaga a luz duas vezes mais rápido. Agora o fundo fica todo tingido, sumindo suave;
  - a conta parte do bloco de luz de verdade (que às vezes fica nos pés ou acima da cabeça), então a borda do círculo não falha mais;
  - lajes, caminho de terra, terra arada, neve fina e tapetes agora ganham a cor no tampo;
  - com alga ou capim marinho na altura da cabeça, a luz procura um lugar livre do lado em vez de não acender.
- **Voo debaixo d'água:** as bolhas saem só andando e atrás do corpo (antes eram 4 por tick em volta do corpo todo e tapavam a visão).
- O anel, quando perguntado sobre voz ou sobre os lendários, agora responde com as regras novas (só chat; lendários no nível 60, mínimo 50) e conhece o guia ("anel, como jogar?").

## 0.49.1 — As marcas da Morte

- **Anel corrompido** (morreu e o anel voltou corrompido, linha "A Morte"): o anel ganha **rachaduras brancas** e umas poucas **manchas cinzas**; o traje fica com **partes cinzas** espalhadas, como se a cor estivesse morrendo. Vale também para quem já estava corrompido antes desta versão (o anel se marca sozinho).
- **Convertido em Lanterna Negro:** quem é corrompido ao ser **morto por um Lanterna Negro** (jogador com o Anel Preto ou Lanterna Negro de Ryut) não passa pela linha da Morte: **renasce já como Lanterna Negro**.
  - O anel que ele usava fica **todo preto**, com **rachaduras brancas** e o **símbolo da Tropa de antes** em tom de osso.
  - O traje continua o **da Tropa de antes**, mas em **preto e branco**, com contraste forte (o que brilhava vira branco).
  - Os poderes, a roda de construtos e o dever de ceifar são os da Tropa Negra. O jogo guarda a Tropa de antes no anel (para a próxima saga).
  - Todo o servidor recebe o aviso: "fulano caiu para um Lanterna Negro... e se ergueu como um deles".
- Quando o Anel Preto de verdade é forjado em Ryut (fim da linha da Morte), as marcas do anel antigo somem.
- Teste (operador): **/lantern corrupcao 0|1|2** — limpa, corrompe ou converte o próprio anel.
- As texturas do traje são feitas na hora a partir das originais, inclusive dos trajes personalizados e das peças 3D; os anéis têm modelos próprios (`models/item/ring/corrompido/` e `.../negro/`).

## 0.49.2 — PvP de nível alto e a Morte intocável

- **Por que ninguém morria no nível 150:** quatro reduções se empilhavam em cada golpe entre jogadores: o corte dos poderes (60%), a resistência por nível de quem apanha (50%), a armadura de netherite do anel (~77% em golpes pequenos) e a defesa do nível (60%). Sobravam menos de 2% do golpe (um golpe de 25 virava ~0,5 de vida, contra 138 de vida e a regeneração do anel).
- **PvP agora** (só entre jogadores; contra monstros nada muda):
  - os poderes do anel passam com 40% da força (`pvp_dano`), armas comuns passam inteiras;
  - a diferença de nível pesa de −40% a +25% (`pvp_diferenca_nivel`);
  - o dano acompanha o nível de quem apanha (`pvp_igualar_nivel`), porque a vida cresce mais que a força dos poderes;
  - quem tem anel segura **40%** do golpe (`pvp_defesa_anel`), mais até 15% pela armadura de verdade vestida por cima; a armadura do anel e a defesa do nível não contam de novo;
  - um golpe nunca tira mais que 30% da vida (`pvp_teto_golpe`).
  - Medido no jogo: mesmo nível, **14 golpes** para derrubar, no 30, 60, 100 ou 150. Nível 150 contra 30: 6 golpes; 30 contra 150: 42.
  - `pvp_resistencia_por_nivel` não é mais usado.
- **Lanterna Negro:**
  - o mais forte do jogo em tudo: **dano ×2,0** (Branco ×1,7), **+20 corações** (Branco +10), armadura +7 e dureza +5 (Branco +6/+4), voo ×1,45 (Branco ×1,4), defesa contra jogadores +25% (Branco +20%), e continua roubando vida a cada golpe;
  - **nenhum portador de anel o fere**, a não ser o **Anel Branco** ou um portador de **nível igual ou maior** que o dele. Quem tenta vê: "O Lanterna Negro não sente o seu golpe". Lanternas NPC também não o ferem (os lendários, que lutam no nível 60, ferem quem está até o nível 60). Monstros, chefes e quem não tem anel ferem normalmente.
  - Medido: nível 150 Negro contra nível 100 Verde: imune; contra 150 Verde: 16 golpes; contra Branco: fere em qualquer nível.

## 0.49.3 — O Arauto e os Portadores Negros

- **O Anel Preto é um só por mundo/servidor.** Ele é forjado uma única vez, em Ryut, e quem o forja vira o **Arauto da Morte** (o servidor inteiro recebe o aviso). Depois disso a forja de Ryut recusa qualquer outro: "O Anel Preto é um só, e ele já tem dono".
  - Em mundos de antes desta versão, o primeiro jogador visto com o Anel Preto de verdade fica registrado como o dono.
  - **/lantern anelpreto** mostra o dono; **/lantern anelpreto liberar** libera a forja (por exemplo, se o anel se perdeu).
- **O Arauto da Morte** continua com tudo o que a 0.49.2 deu ao Anel Preto: dano ×2,0, +20 corações, armadura +7, dureza +5, voo ×1,45, roubo de vida, e só o Anel Branco ou um portador de nível igual ou maior o fere.
- **Portadores Negros:** quem é corrompido ao ser morto pelo Arauto (ou por um Lanterna Negro de Ryut) não vira um segundo Anel Preto:
  - continua **da própria Tropa, com os mesmos poderes**;
  - o anel fica **todo preto**, rachado, com o símbolo da Tropa; o **traje da Tropa fica preto** (detalhes em cinza e branco); os **construtos, a aura e o painel ficam pretos**;
  - ganha só os **dois dons menores da Morte: Farejar e Drenar Vida** (Ceifa, Mortalha e Túmulo são só do Arauto);
  - fica um pouco mais forte, bem abaixo do Arauto: **+4 corações**, dano dos poderes **×1,15** e rouba um pouco de vida (6%);
  - **não** é imune como o Arauto, não forja o Anel Preto e não converte ninguém.
  - Quem tinha virado "Lanterna Negro" na 0.49.1 volta sozinho para a própria Tropa, já como Portador Negro.
- **/lantern converter <jogador>** (operador): transforma o jogador em Portador Negro na hora (precisa estar usando um anel; Branco e Preto não podem ser tingidos). **/lantern corrupcao 2** faz o mesmo em você.

## 0.49.4 — A Terra inteira no espaço

- A Terra ficava com o centro em y = −1000 (raio 600): a metade de baixo passava do "chão" do espaço (−500) e ela aparecia cortada. Agora o centro está em **y = 150**: ela vai de −450 a 750, inteira acima do chão.
- Quem sai da Terra chega **acima dela e um pouco de lado** (y ≈ 810), olhando para os mares e continentes, e não mais por baixo.
- As calotas polares eram uma faixa lisa, que de cima parecia um disco cinza: agora são gelo com borda irregular, algumas fendas e o mar continuando até elas.
- Nada muda no resto: entrar na Terra voando para dentro dela continua levando ao mundo normal (testado).

## 0.49.5 — Os núcleos de Hanks à vista

- Na missão **Os Três Núcleos** (Hanks), a cidade sem fim e toda parecida deixava os núcleos quase impossíveis de achar.
  - O **marcador da missão** (o losango na tela e a distância no painel) agora aponta o **núcleo apagado mais perto**, com o número dele e quantos já foram ligados. Ao ligar um, ele pula sozinho para o próximo.
  - Cada **núcleo apagado** solta uma **coluna de luz dourada** de 90 blocos, a cada 2 segundos, visível de longe por cima dos prédios. Só quem está nessa missão vê.

## 0.49.6 — Purificação, e o Arauto sempre por cima

- **Linha da Purificação** (começa sozinha quando o anel se corrompe, junto com a linha da Morte):
  1. **A Luz que Resta:** ir a Odym e falar com o líder dos Aelinos.
  2. **Lágrimas e Pérolas:** 8 Pérolas do Amanhã e 8 Lágrimas Índigo.
  3. **Os Ecos do que Foi:** desfazer 12 Ecos Cinzentos e ter respeito 4 com os Aelinos.
  4. **A Prova da Esperança:** vencer o chefe de Odym.
  5. **Renovar o Juramento:** ir a Oa e falar com os Guardiões.
  - Ao terminar: o anel fica limpo (sem rachaduras), a linha da Morte é cancelada e as **próximas 10 mortes não corrompem** (menos pelas mãos do Arauto).
  - **Prazo:** 6 horas **de jogo** (`horas_purificacao`, só conta com o jogador online). O anel avisa com 50%, 75%, 90% e 97% do prazo. Se acabar, **a Morte toma o jogador de vez: vira Portador Negro**.
  - Quem já estava fundo na linha da Morte (missões 6 a 8) com o Anel Preto ainda sem dono não perde pelo prazo. Se o Anel Preto já tiver dono quando ele chegar à última missão da Morte, vira Portador Negro (antes ficava travado).
  - Quem já estava corrompido antes desta versão ganha a linha e o prazo ao entrar.
- **Morto pelo Arauto da Morte: corrupção 100%**, em qualquer nível, mesmo recém-purificado ou já corrompido: volta como Portador Negro. (Lanternas Negros de Ryut continuam com a chance da config.)
- **O Arauto não apanhava como devia:**
  - a proteção só valia contra quem estava com o anel no dedo: quem tirava o anel (ou nem tinha) batia à vontade. Agora **nenhum jogador de nível menor o fere**, com ou sem anel; só o Anel Branco, ou quem tem nível igual ou maior;
  - o igualador de nível do PvP olhava a vida total, e os +20 corações do Arauto faziam ele levar **mais** dano. Agora a vida a mais dos anéis supremos não entra na conta;
  - o Arauto segura **60%** do golpe de jogadores (antes 25%) e **30%** contra o Anel Branco.
  - Medido (nível 150, golpe de 25): sem anel nível 100 → imune; Verde 149 → imune; Verde 150 → 38 golpes para derrubar o Arauto; Branco 150 → 20 golpes. (Verde contra Verde no 150: 14.)


## 0.50.0 — Combate novo e trocas de mundo

- **Trocas de mundo (o "quica-quica")**: ao sair de um planeta pelo alto, o servidor às vezes ainda via o jogador na posição antiga (perto de x=0 z=0). Desde que a Terra subiu no espaço (0.49.4), esse ponto fica **dentro da Terra**, então o jogador "pousava" na Terra; e, ao sair dela, o embalo do voo e a gravidade o devolviam, num entra-e-sai sem fim. Agora:
  - nos primeiros segundos no espaço ninguém pousa, e quem aparece dentro de um planeta longe do ponto de chegada volta para o lugar certo;
  - ninguém cai de novo, por 15 s, no planeta de onde acabou de sair;
  - o embalo do voo não passa de um mundo para outro, e a gravidade dos planetas não puxa nos primeiros 20 s;
  - a Terra devolve o jogador 45 blocos abaixo do teto (antes 20).
- **Defesa no botão direito**: com a mão vazia e o anel ligado, segurar o botão direito levanta o escudo do anel (o antigo Alt+4). Cada golpe gasta carga (3 por ponto de dano) e manter custa 1 de carga por segundo. Soltou, some; sem carga, quebra por 2 s. Portas, baús e alavancas continuam funcionando com o botão direito. O escudo saiu da roda e dos atalhos (presets antigos com o escudo viram outro construto).
- **Laser no PvP**: contra jogadores, o laser fere 2 vezes por segundo e cada acerto tira no máximo 3,5% da vida máxima (entre 1 e 2,5). Medido: 2,0/s em nível 1, 4,5/s em nível 60 e 3,6/s em nível 150.
- **Teleguiados**: todo construto arremessado trava no alvo mais perto da mira (jogador, Lanterna, monstro ou chefe) e vai virando até acertar.
- **Jaulas, correntes e afins** pegam o inimigo mais perto da mira mesmo sem mirar exatamente; a jaula agora é fechada, com grades finas.
- **Correntes**: o gancho com alguém na mira agarra e puxa o alvo; as correntes da Árvore da Luz também puxam. Quem voa perde o voo enquanto é puxado e recebe o voo de volta sozinho quando a corrente acaba (criaturas voadoras caem e voltam a voar).
- **Mogo** ataca, não deixa pousar e não atende o Chamado de quem a Morte tocou (anel corrompido, Portador Negro ou Arauto), mesmo sendo Verde.
- **Ryut** não tem mais cidade nem Tropa: só o **Santuário da Forja** (a Forja do Espectro e o Coletor) e o altar do Devorador de Ecos. Mundos antigos: na primeira vez que abrem nesta versão, o planeta antigo é guardado em `dimensions/lanterna/ryut_cidade_antiga` (nada é apagado) e Ryut nasce de novo.
- **Hanks** revisado: o piloto automático e a saída de Hanks não mandam mais para outro planeta, os núcleos e o marcador conferidos, e a criação dos Lanternas do Núcleo e das sentinelas protegida contra falhas.


## 0.50.1 — Ajustes

- **Resistência a construtos (PvP)**: contra os poderes do anel de outros jogadores (construtos, técnicas, tiros), o jogador resiste 40% a mais (`pvp_resistencia_construtos`, padrão 0.4). O dano dos construtos não mudou e armas comuns não são afetadas. Medido (nível 60 contra nível 60, golpe de 25): de 9 para 15 golpes.
- **Defesa do botão direito**: depois de soltar, 1,5 s de recarga (o aviso mostra quanto falta).
- **Prova da Bateria Central** (Chamado da Fonte, etapa 2): a prova e o ataque à Bateria ainda usavam a praça antiga do mapa (-388, 38). Nos mundos da cidade única a Bateria fica no quartel (0, 130); a prova começava e acabava na hora com "você se afastou". Agora usam o lugar da Bateria deste mundo.
- **Missão da Gênese que não chegava**: quem forjava os anéis fora da ordem das missões, ou já tinha feito o treino de nível pedido, ficava sem missão nenhuma (a linha pedia um planeta já concluído ou um treino já feito e nada começava). Agora:
  - um planeta conta como feito também se você já tem o anel dele (menos o da sua Tropa, que ainda pede o boss), ou se já juntou os anéis da fusão;
  - o treino de nível pode ser pedido de novo;
  - a cada 10 s, quem está sem nenhuma missão da linha principal recebe a próxima (a Gênese continua do passo em que parou: Juramento da Vida, fusão, ir à Gênese, forjar o Anel Branco, vencer o Nulo).


## 0.50.2 — Comandos em inglês

Os comandos que ainda estavam em português agora são em inglês (os nomes antigos deixam de existir):

| Antes | Agora |
|---|---|
| `/lantern acabar [raio]` | `/lantern repair [radius]` |
| `/lantern converter <jogador>` | `/lantern convert <player>` |
| `/lantern anelpreto [liberar]` | `/lantern blackring [free]` |
| `/lantern corrupcao <0-2>` | `/lantern corruption <0-2>` |
| `/guia [capitulo]` | `/guide [chapter]` |

Também ficaram em inglês as opções de `/lantern summon` (pirate, captain, merchant, echo, training_dummy, sprout, lantern_<corps>, officer_<corps>), de `/lantern ship` (lancer_ship, pirate_ship, patrol_ship, freighter_ship, pirate_flagship) e de `/lantern technique` (gaze, bastion, wave, leap, armor, command). O `/lantern help` mostra tudo.


## 0.50.3 — Chefes em inglês nos comandos

No `/lantern summon`, os chefes agora têm nome em inglês. A barra do chefe, que aparece quando você chega perto, continua na língua do jogo (em português: "Devorador de Ecos").

| Chefe | Comando |
|---|---|
| Vorgath, Mammok, Thessara, Morrow, Nyrielle | `boss_vorgath`, `boss_mammok`, `boss_thessara`, `boss_morrow`, `boss_nyrielle` |
| Vigia Partido | `boss_broken_sentinel` |
| O Penitente Sem Rosto | `boss_faceless_penitent` |
| Devorador de Ecos | `boss_echo_devourer` |
| O Nulo | `boss_the_null` |
| Colosso de Jade | `boss_jade_colossus` |
| Mãe das Sombras | `boss_mother_of_shadows` |
| Serpente Escarlate | `boss_scarlet_serpent` |
| Rei Faminto | `boss_starving_king` |
| Arcanjo da Aurora | `boss_archangel_of_dawn` |
| Cervo Sereno | `boss_serene_stag` |
| Rainha de Cristal | `boss_crystal_queen` |
| Karvhul, o Forjador Rubro | `boss_karvhul_crimson_forger` |
| Vesk Morrath, o Carcereiro | `boss_vesk_morrath_jailer` |
| Ghor'Maddu, a Arca Viva | `boss_ghormaddu_living_hoard` |
| Seraphel do Vitral | `boss_seraphel_stained_glass` |
| Os Gêmeos Velados | `boss_veiled_twins` |
| Rainha Calithe do Espelho | `boss_calithe_mirror_queen` |
| Morthaal, o Coletor de Lanternas | `boss_morthaal_lantern_collector` |
| Verdan, o Arquiteto | `boss_verdan_the_architect` |

As mensagens de confirmação no chat (invocar, nave, técnica) também mostram os nomes em inglês que você digitou.


## 0.51.0 — Os estágios da corrupção e o Ritual da Purificação

### Três estágios
| Estágio | Anel | Traje | Quando |
|---|---|---|---|
| 1 | rachaduras brancas, poucas manchas cinzas | algumas manchas cinzas | ao renascer com o anel corrompido |
| 2 | bem mais escuro, manchas pretas, ainda manchas da cor da Tropa, rachaduras brancas por toda parte | mais cinza que colorido; a luz do anel (aura, contorno, construtos) também perde a cor | na metade do prazo, ou morto de novo pelo Arauto |
| 3 | Portador Negro: preto com rachaduras brancas e o símbolo da Tropa | preto e branco | o prazo acabou |

- **Prazo**: 30 minutos de jogo (`minutos_purificacao`, padrão 30; só conta com o jogador jogando).
- **Morto pelo Arauto da Morte**: o anel se corrompe na hora (100%, em qualquer nível, mesmo recém-purificado), mas o jogador recebe a mesma linha da Purificação e o mesmo prazo. Quem já estava corrompido pula para o estágio 2. Morto por um Lanterna Negro de Ryut ou por um Portador Negro (na chance de corromper), também tem a linha.
- `/lantern corruption <0|1|2|3>`: 0 limpo, 1 e 2 os estágios (com a linha da Purificação), 3 Portador Negro.

### O Ritual da Purificação
A linha agora tem seis passos: 1) Odym, falar com o líder; 2) 8 Pérolas do Amanhã e 8 Lágrimas Índigo; 3) 12 Ecos Cinzentos e respeito dos Aelinos; 4) o chefe de Odym; 5) Oa, falar com os Guardiões, que entregam o **Altar da Purificação**; 6) **O Ritual da Purificação**.

- **O altar**: um dais de mármore com quatro cristais nos cantos, a laje de pedra com runas onde o portador se deita (a cabeceira fica para o lado em que você olha ao colocar) e, na cabeceira, o pedestal do anel. Dá para fabricar outro: Pérola do Amanhã em cima; ametista, Lágrima Índigo e ametista no meio; três blocos de quartzo embaixo.
- **O que pede**: 2 Pérolas do Amanhã, 2 Lágrimas Índigo e 1 Maçã Dourada.
- **A cena** (10 s): o anel sai do dedo e flutua sobre o pedestal, brilhando na cor da Tropa; o portador se deita na laje; a câmera gira em volta do altar (sem a interface, só os títulos); os cristais e o anel lançam luz sobre o corpo, uma espiral da cor da Tropa desce, a fumaça da Morte sai; "A Morte resiste"; e, num clarão, "Purificado". O anel volta limpo e ligado, e as próximas 10 mortes não corrompem (a não ser pelo Arauto).
- Interrompido (sair do jogo, morrer, quebrar o altar), o altar devolve o que foi oferecido.


## 0.52.0 — O anel da Vida completo, o Nulo e o altar refeito

### Anel da Vida (Branco)
- **Todos os construtos de todas as Tropas**, inclusive os da Morte (Ceifa, Farejar, Drenar Vida, Mortalha, Túmulo), já liberados: o anel da Vida conta como afinidade máxima (nada fica trancado na roda) e não precisa das Árvores da Luz. A roda ganhou a página da Morte.
- **Purificar** (construto só do Branco, recarga de 10 minutos, que não some ao sair do jogo): aponte o anel para um jogador corrompido ou Portador Negro (até 16 blocos; sem ninguém na mira, pega o corrompido mais perto em 6 blocos). Os dois ficam presos numa cena que todos em volta veem: o portador do Branco estende o anel, um fio de luz branca vai até o peito do outro, que é erguido do chão; uma espiral branca sobe em volta dele enquanto a fumaça da Morte sai; e, numa explosão branca, ele volta ao normal (anel limpo, traje e poderes da própria Tropa, proteção das próximas 10 mortes). O Arauto da Morte não pode ser purificado.

### O Nulo
- **Maior**: cerca de 6 blocos de altura.
- **Cinco fases** (80%, 55%, 30% e 12% da vida), cada uma anunciada com título:
  1. ecos sem cor e golpes "sem cor";
  2. copia os chefes que já caíram; o vazio puxa todos e corta o voo;
  3. a rachadura se fecha com você dentro; ele come a luz dos anéis (carga);
  4. eclipse: duas cópias de uma vez, aparece atrás do alvo, fica mais rápido;
  5. desespero: ondas de vazio sem parar, ninguém voa, ataques mais rápidos.
- **Poderes de controle** (silêncio, prisão, queda) dos outros chefes, em dobro a partir da fase 3; a cada fase, todos perdem o voo e são empurrados.
- **Golpe**: além do golpe normal, tira uma parte da vida de quem apanha, sem ligar para armadura (12% na fase 1 até 20% na fase 5, no máximo 22 de uma vez). Medido num Branco nível 60 (86 de vida): 6 a 7 golpes para cair.
- **Resistência**: só o anel da Vida o fere, e só 60% do golpe (50% na fase 4, 42% na fase 5).

### Altar da Purificação
- Modelo refeito: as peças maiores que um bloco ganharam texturas certas (antes apareciam pedaços de outras texturas, como listras laranjas).
- O portador fica deitado **na laje** do começo ao fim (antes ficava no chão onde clicou e, no meio, ia para o lado). O anel flutua em cima do pedestal da cabeceira.


## 0.52.1 — Ajustes

- **Travamento ao criar o mundo**: o lugar da Cidade Aurora é escolhido quando o mundo nasce, testando até 80 lugares entre 330 e 560 blocos do spawn. Cada teste calculava a altura do terreno em 81 pontos (e o bioma carregando o pedaço do mundo), com o servidor parado: ~19,5 s numa máquina de teste (até um minuto em outras). Agora são 9 pontos por lugar e o bioma vem do gerador, sem carregar nada: ~1,2 s. A cidade continua nascendo com o terreno, só quando alguém chega perto.
- **Cápsula Estelar** (Anel Caído): o baú do meteoro virou um baú do mod em que cada jogador vê o próprio conteúdo (sorteado para ele na primeira vez que abre), como o baú do Ender. Em servidor, todos que vão à mesma cratera acham o seu Anel Apagado. Não quebra no modo sobrevivência. Crateras de mundos antigos: quem está em "O Sinal" e chega perto do baú comum da cratera vê o baú virar Cápsula Estelar.
- **Anel da Vida**: sem os construtos da Morte (Vida e Morte não se misturam); continua com todos os das outras Tropas, já liberados.
- **Nulo**: cinco vezes a vida de antes (pela resistência: o jogo limita a vida em 1024), golpe menor (6% a 11% da vida de quem apanha, até 14), golpes, ecos, cópias e ondas mais espaçados, poderes de controle em dobro só na fase 5, e pelo menos 90 s em cada fase (a vida não passa do ponto da próxima fase antes disso).
- **Mogo e Hanks**: tirar e pôr o anel (ou morrer) não oferece de novo a missão. A marca de "já oferecida" agora fica guardada de verdade, e quem já tem ou já fez qualquer missão da linha nunca recebe o convite outra vez.


## 0.52.2 — Hiperpropulsão por nível

| Anel | Espaço, nível 1 | Espaço, nível 75 (máximo) | Planetas |
|---|---|---|---|
| Tropas comuns | 1.800 blocos/s | 3.000 blocos/s | 70 blocos/s |
| Preto | 1.800 blocos/s | 4.000 blocos/s | 100 blocos/s |
| Branco | 1.800 blocos/s | 4.500 blocos/s | 100 blocos/s |

A progressão é linear do nível 1 ao 75 (no nível 40, uma Tropa comum chega a ~2.430). Medido em voo: 1.890, 2.555 e 3.150 blocos/s (níveis 1, 40 e 75, com o embalo), Preto 4.000 e Branco 4.496. Os freios automáticos perto de planetas, sóis e buracos negros continuam iguais.


## 0.52.3 — Rota do piloto automático

- No espaço, o piloto automático traça uma **rota** antes de partir: em vez de ir reto e frear perto de cada planeta, sol ou buraco negro no caminho, ele contorna cada um pelo lado, com a folga exata em que os freios automáticos começariam (a folga cresce com a velocidade do anel). A rota é refeita a cada 4 s.
- Nas curvas da rota a hiperpropulsão continua ligada (antes ela se apagava a cada mudança de direção).
- O **mapa estelar** mostra a rota tracejada na cor do anel, com os pontos de desvio em branco.
- Medido numa viagem de 67 km (Tropa comum, nível 75): **28 s com a rota, 36 s indo reto**. O que sobra de freada é a chegada ao planeta (que é de propósito, para pousar) e um ou outro desvio muito apertado entre dois planetas vizinhos.
- Tudo é calculado no jogo de quem voa: não pesa no servidor.


## 0.52.4 — Sem a voz do anel

- A voz do anel saiu do mod: o reconhecimento pelo microfone (Vosk, que vinha embutido com bibliotecas nativas para Windows, Mac e Linux e baixava um modelo na primeira vez) e a fala das respostas (Piper, baixado na primeira vez, ou as vozes do sistema). Desde a 0.48.12 só a fala das respostas ainda funcionava.
- O anel continua conversando pelo chat ("anel, ..."), com as mesmas respostas, receitas e piloto automático.
- O Juramento continua igual (o microfone só mede se você está falando; dá para escrever com TAB).
- O arquivo do mod ficou bem menor e não baixa nem executa nada fora do jogo. O config/lanterna-client.toml de versões antigas pode ser apagado.


## 0.52.5 — Correções: Nok, Odym e Zamaron

- **Prova da Compaixão (Bateria Central de Nok):** os guardas da cidade viam o pirata ferido e o matavam, e a prova falhava sem você fazer nada. Agora o pirata ferido fica sob a proteção da prova: os guardas não o atacam (e largam o alvo se já estavam mirando nele). Só os Ecos da prova o ameaçam, e você ainda falha se o matar. Os guardas continuam lutando contra os Ecos.
- **Morrow (Odym):** na fase 2, os cinco Faróis de Pérola eram postos em volta do altar, que fica na beira do lago: dois caíam no fundo da água e um ficava fora do muro da arena. Agora o pentágono é em volta do centro da arena, no chão, perto da borda do lago e longe do altar. Nos mundos em que a luta já aconteceu, os faróis antigos são desmontados na próxima luta. O Morrow também não nada mais para fora do muro.
- **Zamaron:** os bichos não viajam pelo espaço com você, então o Ritual do Amor ficava difícil para quem joga sozinho. Agora há lobos, gatos e papagaios selvagens em Zamaron (nascem pelo planeta e sempre há alguns em volta da base, prontos para domar: osso, peixe cru e sementes). O ritual conta qualquer bicho domado seu a até 12 blocos (antes eram 8; o lobo que segue você às vezes ficava para trás e derrubava o ritual), e o papagaio no seu ombro também conta.

## 0.53.0 — Árvore das Emoções e Dois Anéis (começo do caminho para a Noite Mais Densa)

**Árvore das Emoções (Anel da Vida)** — botão "Emoções" na aba Lanterna.
- Os 7 aspectos: Raiva, Avareza, Medo, Vontade, Esperança, Compaixão e Amor. Cada um começa com 3 construtos daquela Tropa no Anel da Vida.
- **Despertar** (nível 1): a Insígnia do Lanterna lendário daquela Tropa (é gasta).
- **Fortalecer** (níveis 2 a 6): 3, 5, 8, 12 e 16 Fragmentos Lendários (44 por aspecto). Os fragmentos caem dos lendários e dos Bosses das Tropas. Não há missões de ir e voltar: é o farm dos chefes.
- Cada nível abre mais construtos daquela Tropa (no 6, todos) e dá +1,5% de força ao Anel da Vida (até +63%).
- **Treinar** um aspecto: o anel continua branco, mas o traje vira o daquela Tropa e a luz (construtos, aura, painel) fica na cor dela. Treinar de novo o mesmo aspecto volta ao branco.
- Os 7 aspectos no 6: "A Vida responde a todas as emoções" — e algo que dormia desde a queda do Nulo abre os olhos (o gancho da Noite Mais Densa, que vem depois).

**Dois Anéis**
- Com os 7 aspectos despertos, 20 fragmentos preparam o corpo. Fica para sempre, mesmo sem o Anel da Vida.
- Aparece um 2º slot de anel na aba Lanterna, ao lado do anel. Vale um anel de outra Tropa emocional (do próprio jogador, sem corrupção).
- O 2º anel empresta só os construtos de **defesa, cura e ajuda** da Tropa dele (os de ataque continuam só os da sua Tropa).
- Metade do traje (o lado esquerdo: braço, perna, metade do tronco e da máscara) toma a cor do 2º anel.

Próximos passos (quinta): o ritual em que o Anel da Vida se desfaz nos 7 anéis, fica só o da Tropa do jogador e os outros 6 partem para o espaço; o despertar do Ser da Morte; os chefes da Noite Mais Densa.


## 0.53.1 — Cenas do Anel da Vida e o segundo anel na mão

- O **segundo anel** aparece no dedo da outra mão (a que não é a principal), para todos verem.
- **Cena do segundo anel** (~5 s, qualquer cor): faíscas da cor do anel vêm de todos os lados e se juntam num núcleo na outra mão; um clarão, e o anel surge no dedo crescendo; a metade do traje se refaz na cor dele (o líquido escorrendo); as duas luzes sobem trançadas em volta do corpo e fecham numa onda dupla no chão.
- **Cena do treino** (~4 s, igual para todos os aspectos): um clarão desfaz o traje, uma espiral dupla da nova cor sobe pelo corpo enquanto o traje novo escorre na cor da Tropa, e uma onda no chão fecha a cena. Vale também para voltar ao branco.
- Quem passa pela cena fica parado, sem painéis, com câmera de cinema girando em volta; quem está perto vê os efeitos e ouve os sons.


## 0.54.0 — O começo da saga do Necron

**Quando começa:** assim que você termina a Árvore das Emoções (os 7 aspectos no nível 6) com o Anel da Vida no dedo. Uns 6 segundos depois do título "A Vida responde a todas as emoções", a cena começa sozinha. Quem já tinha terminado a Árvore antes desta versão vê a cena ao entrar no mundo com o Anel da Vida.

**A cutscene (~76 s, não dá para pular na primeira vez):**
1. No espaço, o **Embrião da Vida** brilha e bate como um coração; fios escuros são puxados para dentro dele e a luz se apaga.
2. Você aparece no espaço, com a Terra lá embaixo. Você estende a mão; o Anel da Vida trinca e se desfaz em **sete anéis** (as sete Tropas) que giram em volta de você... e partem para o espaço.
3. Só o anel da **sua Tropa** (a do seu primeiro anel) volta para o dedo.
4. **Ryut** racha, brilha roxo pelas fendas e se parte ao meio. De dentro sai o **Necron**: rosto de caveira com restos de carne, túnica rasgada, uma foice com uma **pérola negra** (a bateria da Morte).
5. Ele voa pelo espaço até a **Terra** e cai como um cometa negro.

**O que muda no jogo:**
- O Anel da Vida some. No lugar dele fica o anel da sua Tropa de origem, **com a mesma afinidade** que o Anel da Vida tinha, e a bateria daquela Tropa (se o slot estava vazio).
- A Árvore das Emoções, os níveis e os **Dois Anéis** continuam (o corpo preparado é para sempre). Se o seu segundo anel era da mesma Tropa do anel que voltou, ele vai para o inventário.
- O Altar da Vida (Gênese) não responde mais a você: a Vida dorme.
- Enquanto assiste, você não leva dano. Se sair do jogo no meio, a divisão acontece mesmo assim.
- Em servidor, cada jogador vê a própria cena.

**Comandos:** `/lantern saga replay` (rever a cena, dá para sair com Esc) · `/lantern saga start` e `/lantern saga reset` (operador, para testes).


## 0.54.1 — O chamado de Ryut

- Quando os 7 aspectos chegam ao nível 6, aparece o **chamado de Ryut** na tela (uma transmissão roxa e chiada). Uns segundos depois o Anel da Vida liga o **piloto automático até Ryut**, sozinho. Não dá para cancelar (S, J, mapa), nem desligar o voo ou o anel: o anel segue o chamado.
- Chegando perto de Ryut, a cutscene começa (o jogador fica parado no espaço enquanto assiste).
- Se Ryut já se partiu (outro jogador do servidor já viu a cena), a cena começa onde você estiver, como uma visão.
- **Ryut partida:** no espaço, Ryut aparece rachada ao meio, sem atmosfera, com a fenda roxa e pedaços de rocha boiando. Não dá mais para pousar (o planeta empurra você para fora) e ela some do mapa estelar. Quem estava lá dentro é jogado para o espaço.
- O Necron foi refeito com muito mais detalhe.

## 0.54.2 — A cratera do Necron

- Onde o Necron caiu (longe do spawn da Terra; as coordenadas aparecem no chat e a missão "A Queda do Necron" mostra o caminho) há uma região enorme de **terra morta**: chão de cinza e terra das almas, túmulos, árvores secas, espinhos de basalto, teias, fogo das almas, cinza caindo e uma névoa cinza-roxa.
- No meio, a **cratera do impacto** e, no fundo dela, a **Bateria Central da Tropa da Morte**: uma lanterna gigante de pedra negra, vidro escuro e núcleo roxo, com a alça e a pérola negra no topo.
- O **Necron** flutua na frente da bateria. Quem chega perto é atacado (foice e raio da Morte, que seca a vida). Ninguém consegue feri-lo por enquanto.
- **Servos do Necron** aparecem em volta: Lanternas Negros corrompidos e mortos-vivos carregando anéis da Morte.
- **A regra da saga:** a luz de um anel só é engolida pelos servos do Necron. Só quem usa **dois anéis ao mesmo tempo** (o segundo no punho, pelos Dois Anéis) consegue machucá-los.
- Missões: "A Queda do Necron" (chegar à terra morta) e "O Ser da Morte" (enfrentá-lo; continua na próxima versão).
- Comandos de operador: `/lantern saga impact` (ir até a cratera).


## 0.54.3 — A fuga

- Na **primeira vez** que a sua vida cai abaixo de um quarto perto do Necron (na terra morta), você não morre: começa a **cena da fuga**.
  - A tela turva, o coração bate forte; o Necron ergue a foice.
  - Um **Lanterna da sua Tropa** desce do céu num clarão, ergue um escudo de luz e segura o golpe.
  - Ele segura você e voa para longe e para cima, com os raios da Morte passando atrás.
  - Tudo escurece. Você acorda no **planeta da sua Tropa**, com a vida cheia.
- O Lanterna explica: o Necron nasceu quando o Nulo caiu; ele foi à Terra para absorver o **Embrião da Vida** e ter poder sem fim; os servos dele já atacam as **Baterias Centrais** das Tropas; a luz de um anel só some neles; só **dois anéis ao mesmo tempo** os ferem. O anel do dedo guarda os ataques; o do punho empresta a defesa, a cura e a ajuda da Tropa dele; a roda de construtos junta os dois.
- O Lanterna fica no planeta depois da conversa.
- Nova missão **Duas Luzes**: forjar um segundo anel, de qualquer Tropa e em qualquer planeta, e colocá-lo no punho (o segundo slot da aba Lanterna).
- Depois da primeira fuga, morrer perto do Necron é morte normal.


## 0.55.0 — O ataque à sua Tropa

- No fim da conversa da fuga, a câmera sobe para o céu: uma **fenda da Morte** (um redemoinho preto e roxo) se abre sobre a **Bateria Central da sua Tropa**, e a voz do Necron ameaça: a sua Tropa será a primeira a se apagar. O Lanterna manda você forjar o segundo anel.
- A fenda fica aberta no céu do planeta até a bateria ser defendida.
- Ao completar **Duas Luzes** (dois anéis ao mesmo tempo), começa a missão **A Defesa da Tropa**.
- **A batalha:** volte ao planeta da sua Tropa com os dois anéis e chegue perto da Bateria Central.
  - Três **ondas** de servos caem da fenda (8, 11 e 14). A última traz o **Arauto do Necron**, um Lanterna Negro mais forte.
  - Três **Lanternas da Tropa** descem para lutar junto.
  - Servos perto da bateria **sugam a força dela** (a barra vermelha no alto da tela).
  - Venceu as três ondas: a fenda se fecha e a missão termina.
  - A força chegou a zero: os servos recuam para a fenda; dá para tentar de novo depois de 30 segundos. A sua Tropa nunca cai.


## 0.55.1 — Pedidos de ajuda e as Tropas que caem

- Depois de defender a Bateria Central da sua Tropa, **Lanternas de outras Tropas vêm pedir socorro**. É uma cena no mundo: o Lanterna desce do céu, pousa na sua frente e conta que uma fenda do Necron se abriu sobre a Bateria Central dele. A fenda se abre e começa a missão de defender aquela bateria (as mesmas três ondas).
- **Ordem:** até três pedidos, das Tropas Vermelha, Amarela, Laranja e Verde, nessa ordem, pulando a sua. Entre um pedido e outro, uma Tropa cai.
- **As que caem:** Amor (Zamaron), Índigo (Nok) e Esperança (Odym). Se a sua Tropa for uma delas, ela não cai.
- **A queda** é uma cena no espaço: o planeta brilha com a luz da Tropa, fios escuros chegam de todos os lados, a atmosfera fica roxa, o planeta escurece e a luz se apaga num último clarão.
- **O planeta caído:**
  - a Bateria Central fica meio destruída (vidro quebrado, pedra negra e obsidiana rachando a bateria, espinhos de pedra negra em volta);
  - o poder não se perdeu: a forja continua funcionando e dá para fabricar o anel lá;
  - a terra em volta da cidade morre (cinza, mato seco, teias, fogo das almas);
  - o planeta todo fica com névoa e cinza, e servos do Necron rondam a cidade.
  Fica assim até a próxima saga.
- As quedas valem para o mundo todo. Se outro jogador já socorreu uma Tropa, ou ela já caiu, esse passo é pulado.
- Depois de tudo, o Necron se volta para a Terra: missão **A Terra Escurece** (continua na próxima versão).


## 0.55.2 — Polimento das cenas

- **O Necron voando pelo espaço** (na cutscene): agora vai deitado, de cabeça para a frente, olhando o caminho, com um braço esticado à frente e a foice puxada para trás ao longo do corpo. A túnica, o capuz e os farrapos escorrem para trás e tremulam com o vento. A câmera ficou mais perto.
- **O resgate:** o jogador sobe suave, sem trancos, e o Lanterna o segura de verdade, colado nele. A câmera persegue os dois por trás. O escudo agora é uma **cúpula de luz** na cor da Tropa, que acende quando a foice bate.
- **A fenda da Morte:** virou um **portal de verdade**, com espiral roxa girando em duas camadas, o olho escuro no meio, a borda acesa e faixas de luz caindo e balançando. Não usa mais as partículas do Minecraft.


## 0.56.0 — A Terra Escurece e a Última Luz

**A Terra Escurece** (missão depois das quedas)
- Cada vez que você volta para a Terra, vindo do espaço ou de outro planeta (com pelo menos 2 minutos entre uma volta e outra), a escuridão avança uma etapa. São **três etapas**:
  - a terra morta em volta da cratera cresce 70 blocos de raio por etapa;
  - o céu da Terra inteira fica mais cinza-roxo;
  - os servos rondam cada vez mais longe.
- Na terceira etapa, os Lanternas que ainda resistem chamam para a batalha final.

**A Última Luz** (a batalha final)
- Vá até a cratera com **dois anéis** e chegue perto do Necron.
- **15 Lanternas** das Tropas que não caíram descem do céu e lutam junto (atacam os servos e o Necron).
- O Necron finalmente sangra: 600 de vida, a barra no alto da tela. Só quem usa duas luzes, e os aliados, conseguem feri-lo.
- **Quatro fases**, cada uma com o poder de uma Tropa que ele derrubou:
  1. **O Amor roubado:** cristais caem do céu (círculos violeta no chão avisam antes); o abraço que puxa todo mundo para perto dele.
  2. **O Índigo roubado:** ele some e reaparece atrás de alguém, com a foice já descendo; chama ecos (servos).
  3. **A Esperança roubada:** um escudo azul-escuro que quase anula o dano (espere ele cair); lanças de luz em linha.
  4. **A Morte:** mãos negras saem do chão debaixo de cada um; uma onda de morte em volta dele que joga longe; mais servos.
- No começo de cada fase ele fica um instante sem levar dano (a troca de poder).
- **Controlada:** quem cai na batalha não morre. Os Lanternas puxam você para a borda da cratera, com vida e proteção. O Necron não recupera a vida, a não ser que todo mundo vá embora por mais de 30 segundos.
- **Vencendo:** o Necron se desfaz em luz, os servos somem, os aliados comemoram com fogos nas cores das Tropas, e a cratera fica quieta. Começa a missão **A Purificação** (na próxima versão).


## 0.56.1 — Equilíbrio da saga do Necron

- **Nível máximo: 250** (era 150). Do 150 ao 250 cada nível custa bem mais experiência (~757 mil XP no total, mais que o dobro do caminho do 50 ao 150). Cada nível continua dando vida (+0,8) e força (+1%); a defesa do nível para nos 60% (alcançados no 150).
- **Ao perder o Anel da Vida** (a divisão), o portador perde parte da força: o nível cai para **no máximo 90**. Quem já tinha passado pela divisão numa versão anterior perde uma vez, ao entrar no mundo.
- **A Morte machuca em qualquer nível:**
  - o Necron e os servos atravessam metade da defesa do nível;
  - depois de todas as defesas (nível, armadura, proteções do anel), o golpe de um servo ainda tira pelo menos **6%** da vida máxima, e o do Necron pelo menos **15%** (a foice tira 30%, o raio 16%);
  - na batalha final, os golpes avisados no chão crescem com a vida máxima de quem leva.
- **O Necron da batalha final** tem 1000 de vida e é absurdamente forte: o dano que ele recebe depende do nível de quem bate. No nível 90 entra só 12% do golpe; no 200 ou mais, o golpe inteiro. Sempre pela metade, porque ele é a Morte. Os aliados tiram só um quarto. É preciso farmar até o 200–250 para derrubá-lo.
- A força dos Lanternas lendários não mudou com o nível novo.


## 0.56.2 — Saga do Necron, Capítulo 2: A Queda (Vila Aurora)

Depois da cutscene da divisão, antes de ir à cratera:
1. **Pânico em Aurora:** fale com o **Sgt. Rui** no observatório da Vila Aurora. Ele viu o cometa negro cair, e coisas mortas com anéis pretos cercaram os sítios em volta da vila.
2. **Cercados:** quatro moradores (Seu Ari, Dona Neide, Lia e Beto) estão presos fora da vila, cada um cercado por três servos. Colunas de luz mostram onde eles estão.
   - Com um anel só você **não fere** os servos. Chegue até o morador, **clique nele** e fique perto por **3 segundos** (envolvendo-o em luz), mesmo apanhando. Se você se afastar, a luz se desfaz.
   - A bolha de luz leva o morador voando até a vila, e você já pode ir para o próximo.
   - O cerco some quando todos estão salvos.
3. **A Doutora:** fale com a **Dra. Lívia** na Base Vigília. Ela mediu a queda: não foi um meteoro, e o cometa deixou marcas pelo caminho.
4. **O Rastro do Cometa:** três **marcas de cristal negro** entre a vila e o lugar da queda. Um feixe roxo mostra a próxima. Fique perto de cada uma por 4 segundos para o anel ler; ele comenta cada uma. A última revela a cratera.
5. Depois, **A Queda do Necron** (chegar à terra morta) e **O Ser da Morte**, como antes.

Num mundo sem a Vila Aurora, a saga vai direto para a cratera.


## 0.56.3 — Saga do Necron, Capítulo 3: Duas Luzes

Depois da fuga, no planeta da sua Tropa:
1. **Duas Luzes:** forje um segundo anel, de qualquer Tropa, e coloque-o no punho.
2. **O Treino das Duas Luzes:** o **Mestre da Tropa** ensina na praça da Bateria Central: use 6 construtos, pelo menos **um de apoio do anel do punho**, e derrube 4 alvos de treino. O Mestre comenta quando você acerta o construto de apoio.
3. **O Duelo:** um duelo de treino com o Mestre. Quando ele está quase vencido, ele se rende. Se você cair, ele segura o golpe (é treino) e você tenta de novo.
4. **A Primeira Fenda:** uma fenda pequena do Necron se abre na Terra, perto da Vila Aurora (o portal no céu). Os servos caem dela, até 4 de cada vez. Com as duas luzes eles finalmente sangram: derrote **10** para fechá-la.
5. Depois começa **A Defesa da Tropa**, como antes.

## As falas e as vozes (preparadas)

- Cada fala de cutscene, de conversa com NPC e do anel tem a sua **chave** (a mesma do texto).
- **Sem voz gravada:** toca um falatório de sílabas curtinhas no ritmo da fala, no tom de quem fala: homem (grave), mulher (aguda), Lanterna (o tom de cada um), o anel (suave e brilhante) e o Necron (grave, rouco e com eco). O narrador fica em silêncio.
- **Com voz gravada:** coloque os áudios (.ogg) em `assets/lanterna/sounds/voz/pt_br/` e `.../en_us/`, com o nome igual à chave, e rode `python3 ferramentas/vozes.py`. A fala com áudio toca o áudio no idioma do jogo.
- A lista de todas as falas (quem fala, texto em português e inglês, nome do arquivo) sai em `docs/FALAS.csv` com `python3 ferramentas/falas.py`.


## 0.56.4 — Saga do Necron, Capítulo 4: As Âncoras da Morte

Depois da Primeira Fenda, antes da Defesa da Tropa:
- O Necron cravou **três âncoras** no planeta da sua Tropa, a uns 150 blocos da cidade. Elas prendem a fenda à Bateria Central. Cada uma solta um **feixe roxo** até o céu, visto de longe, e o diário marca onde estão.
- A âncora é uma coluna de pedra negra com veios de obsidiana chorona, o **núcleo** lá em cima, espinhos inclinados cravados no chão, correntes e lanternas das almas.
- Ao chegar perto, **5 servos** saem da sombra da âncora para guardá-la. Com algum guarda vivo, o núcleo **não quebra** (e as outras peças da âncora também não).
- Derrotados os guardas, **quebre o núcleo**: a âncora se parte num clarão.
- As três destruídas, a fenda fica fraca e começa **A Defesa da Tropa**.
- As âncoras são do mundo: destruída por um jogador, conta para todos.

## 0.56.5 — Saga do Necron, Capítulo 5: O Socorro

Quando uma Tropa pede ajuda (Capítulo dos Pedidos), o jogador não vai direto para a defesa: antes há uma missão própria naquele planeta, que depende da Tropa:
- **Prisioneiros** (Vermelha, Verde, Violeta): três Lanternas da Tropa estão presos em **jaulas da Morte** ao redor da cidade (a uns 95 blocos). Cada jaula tem 3 servos de guarda e uma **trava** de obsidiana chorona que só quebra depois que os guardas caem. Quebrada a trava, o Lanterna se solta, agradece e volta para a cidade.
- **Ladrões** (Amarela, Índigo): servos da Morte roubaram **pedaços da Bateria Central**. Cace os ladrões e recupere **4 fragmentos de bateria**.
- **Sobreviventes** (Laranja, Azul): três moradores (**Orin, Tessa e Kalu**) ficaram presos em postos fora da cidade, cercados por 3 servos cada. Clique no morador e fique ao lado dele uns 3 segundos, aguentando o ataque do cerco (se se afastar, a luz se solta): uma **bolha de luz** o leva voando até a cidade e o cerco daquele posto se desfaz.
- Os locais do socorro são do mundo (contam para todos). Terminado o socorro, começa **A Defesa da Tropa** daquele planeta.

## 0.56.6 — Saga do Necron, Capítulo 6: As Ruínas

Depois da cena de cada queda (Tropas do Amor/Violeta, Índigo e Esperança/Azul), um Lanterna da sua Tropa avisa que ainda há gente viva no planeta caído. Missão "As Ruínas da Tropa X":
- **Os escombros:** três Lanternas feridos estão soterrados em montes de pedra negra em volta da bateria quebrada, deitados numa cova. Um feixe da cor da Tropa mostra cada monte. Cave: a barra mostra quanto já saiu. Na metade, **servos saem das sombras**. Tirada quase toda a pedra, o ferido se levanta, agradece e voa para o que sobrou da bateria. O terceiro conta que o Carcereiro arrancou o núcleo da bateria.
- **O Carcereiro:** soltos os três, um Lanterna Negro maior aparece junto à bateria quebrada, com barra de chefe: **Velkara** (Zamaron), **Ossuth** (Índigo) ou **Grenmor** (Azul). A cada poucos segundos as almas giram em volta dele (aviso) e explodem numa **onda** que fere e empurra quem estiver perto; de tempos em tempos chama servos. Na metade da vida fica mais rápido e a onda vem mais seguido. Só se fere com as duas luzes.
- **O núcleo:** derrotado, o Carcereiro deixa cair o **Núcleo da Bateria** daquela Tropa. Leve-o até a Bateria Central da **sua** Tropa: ele fica guardado lá (vai servir na purificação). Se o núcleo se perder antes, ele volta a aparecer junto à bateria caída.
- Tudo é do mundo: montes, Carcereiro e núcleo guardado contam para todos os jogadores.
- A saga só segue para a Terra (as Tropas que resistem se reúnem) depois das ruínas de todas as Tropas que caíram.

## 0.56.7 — Saga do Necron, Capítulo 7: A Terra Escurece

Depois dos pedidos e das ruínas, o Necron volta toda a força para a Terra. Antes era só voltar três vezes à Terra; agora cada etapa é uma missão, e a cada uma terminada a terra morta em volta da cratera cresce e o céu escurece:
1. **Fendas sobre a Terra:** três fendas no céu (leste, noroeste e sul da Vila Aurora, a uns 250 blocos). Cada uma despeja servos; derrotados 6, ela se fecha.
2. **Notícias de Aurora → O Cerco de Aurora:** o Sgt. Rui conta que um exército marcha para a vila. A Dra. Lívia ligou um **escudo de luz na praça**. Três ondas de servos chegam pela borda da vila e marcham para o escudo; cada servo que chega perto o enfraquece (barra amarela). Entre as ondas o escudo recupera um pouco. Na última onda vem um **Arauto do Necron**. Se o escudo cair, o cerco recomeça do início.
3. **O Pulso Embaixo da Terra → O Pulso da Vida:** durante o cerco a Dra. Lívia captou um pulso de vida, como um coração enorme debaixo da terra, vindo do oeste. Lá, três **canteiros de flores** resistem no meio da terra morta (coluna de luz verde). Fique perto de cada um até o anel escutar o pulso. O último mostra um **poço** que desce ao **Santuário**: uma caverna funda de musgo, raízes e líquen, com o **Embrião da Vida** flutuando sobre um pedestal de musgo e azaleias.
4. **Proteger o Embrião:** o Necron sentiu o Embrião. Os servos saem das paredes do Santuário e andam até o pedestal; cada um que chega perto suga a vida dele (barra verde). Três ondas, com um Arauto na última (o Necron fala pela boca dele). Se a vida acabar, recomeça.
- Terminada a última etapa, começa **A Última Luz** (a batalha final).
- As fendas, o cerco, os canteiros, o Santuário e o Embrião são do mundo: contam para todos os jogadores. O Embrião continua dormindo no Santuário até a purificação.

## 0.56.8 — Ajustes da saga

- **Falas sem falatório:** os sons de sílabas que imitavam os personagens falando saíram. As falas continuam em texto; quando houver vozes gravadas, elas tocam (ferramentas/vozes.py).
- **Pedidos de ajuda diferentes:** cada Tropa pede ajuda do seu jeito (o Lanterna Vermelho com raiva, o Laranja meio ganancioso, o Amarelo orgulhoso, o Azul com esperança, o Índigo falando pouco, o Violeta com amor) e agradece com uma fala própria quando a bateria é salva.
- **Trégua contra a Morte:** de Ryut partida até a derrota do Necron, os Lanternas NPC de todas as Tropas (menos piratas e Lanternas Negros) atacam os servos do Necron, não brigam entre si e não atacam os jogadores (a não ser quem os provocar).
- **Laser com dois anéis:** com o segundo anel no punho, os dois braços se erguem e sai um feixe de cada mão: um na cor da Tropa do anel do dedo e outro na cor do segundo anel, juntos até o alvo. O dano do laser fica 25% maior.
- **Roda de construtos com abas:** com dois anéis, a roda mostra numa aba os construtos do anel do dedo e na outra os emprestados pelo segundo anel (na cor dele). Rodinha do mouse, setas ou Tab trocam de aba.

## 0.56.9 — Saga do Necron, Capítulos 8 e 9: A Última Luz e A Purificação

**Capítulo 8 — A Última Luz: o Chamado** (missão necron_6a, antes da batalha necron_6)
- Protegido o Embrião, o jogador precisa chamar as Tropas que ainda resistem. Em cada planeta de pé, uma coluna de luz da cor da Tropa mostra a Bateria Central; ficando perto dela uns 5 segundos, a bateria responde: uma coluna de luz grossa, seis Lanternas sobem para o céu rumo à Terra e o líder daquela Tropa fala (Atros dos Vermelhos, Vosk dos Laranjas, Kael dos Amarelos, os Guardiões de Oa, Irmão Lumo dos Azuis, Munk dos Índigo, Seren das Violetas).
- Três Tropas bastam para a batalha começar, mas cada Tropa a mais traz mais Lanternas: **3 por Tropa chamada** e **2 por Tropa caída cujo núcleo foi guardado** no Capítulo 6 (os sobreviventes das ruínas).

**Capítulo 9 — A Purificação**
1. **O Despertar** (necron_7): de volta ao Santuário, o coração do Embrião bate cada vez mais forte. Ele acorda, sai da Terra e voa até o céu sobre a cratera, crescendo e brilhando; a névoa se desfaz. Uma **onda de luz branca** se espalha: a Bateria Central da Morte vira a **Bateria Branca** (quartzo, calcita, vidro claro e o núcleo aceso) e a terra morta se cura pedaço por pedaço, do centro para fora: grama, musgo, flores, mudas, a lama volta a ser água, as árvores secas brotam folhas e os espinhos de basalto se desfazem. Os túmulos ficam, como memória.
2. **Os Irmãos Corrompidos** (necron_8): nos planetas que caíram, seis Lanternas corrompidos rondam a bateria quebrada. Derrotados, não morrem: a luz do Embrião os purifica e eles voam para a bateria. Depois vem o líder corrompido, com barra de chefe e onda de almas: **Aelira** (Zamaron), **Tovrek** (Nok) e **Irmã Calyx** (Odym). Purificado o líder, ele agradece, o núcleo guardado volta para casa, o vidro da bateria se acende na cor da Tropa, a terra em volta se cura e a Tropa deixa de estar caída.
3. **O Ritual da Terra** (necron_9): na Bateria Branca, um Lanterna de cada uma das sete Tropas desce do céu em roda, e as sete luzes sobem até o Embrião. Ele sobe para o espaço, livre. Título: "A Última Luz venceu".
- **Epílogo:** as Tropas voltam para casa. Ninguém percebe que a Bateria Central de Korugar tremeu... e, no fundo dela, uma coisa feita de puro medo abre os olhos (gancho para a próxima saga: Parallax).
- Tudo é do mundo: o Embrião, a Terra curada, os planetas restaurados e o ritual valem para todos os jogadores.
- O guia (F9) ganhou o capítulo "A Saga do Necron" (com spoiler) e o anel responde perguntas sobre a purificação, o núcleo e o laser com dois anéis.

## 0.57.0 — Saga do Necron, o segundo final: A Tentação e a linha corrompida

**A Tentação** (onde as duas linhas se separam)
- Durante a guerra (do Anel da Vida dividido até a derrota do Necron), quem morre para a Morte (o Necron, os servos dele, um Lanterna Negro, um jogador com anel negro ou o próprio Espectro) tem **35%** de chance de ouvir a voz dela. Na batalha final ninguém morre, mas quem cai tem **20%**. Ao renascer (ou na hora, na batalha), a tela escurece e a Morte pergunta, com as palavras dela; não dá para fechar sem responder.
- **"Não. Eu luto."**: a Morte prende os dois anéis (o do dedo e o do punho) onde o jogador caiu; se ele caiu fora da Terra, na borda da cratera (sem anel não se volta ao espaço). Uma **coluna roxa** e o diário mostram o lugar (missão "A Própria Sombra"). Ele precisa ir embora e voltar: ao pegar os anéis, o **Espectro** se levanta: o próprio jogador (a mesma skin, larga ou fina) com o traje negro da Morte e o **Anel da Morte** na mão, almas saindo do corpo, golpes fortes de perto e o **laser negro** de longe. Só o dono fere o próprio Espectro; a vida dele cresce com o nível do jogador. Se o jogador se afasta, o Espectro volta para a sombra e reaparece quando ele voltar. Vencido, a Morte não tenta aquela alma de novo por **3 mortes**.
- **"Sim. Eu aceito a Morte."**: o anel vira de **Portador Negro** (traje e luz pretos), as missões da linha do herói acabam para ele e começa a **linha corrompida**.

**A linha corrompida** (o Necron vence)
1. **O Juramento da Morte**: diante do Necron, na cratera. Ele fala três vezes e o jogador vira o **Arauto do Necron**. Os servos não o atacam mais; os Lanternas das Tropas, sim (a trégua não vale para ele).
2. **Apagar as Luzes**: em três Tropas que ainda resistem, ficar junto à Bateria Central por 30 segundos enquanto a luz dela escorre até o anel negro, com os **Defensores** da Tropa chegando de dois em dois. Cada bateria apagada **derruba aquela Tropa** para o mundo todo.
3. **O Coração da Vida**: no Santuário (a oeste de Aurora; uma coluna escura mostra o poço), os **oito últimos guardiões** do Embrião ("Você era um de nós!"). Vencidos, ficar junto ao Embrião até envolvê-lo na escuridão: o coração dele bate uma última vez e para; ele fica apagado, quase só a silhueta.
4. **A Noite Eterna**: diante do Necron com o Embrião apagado. Ele bebe a luz da Vida: uma **onda escura** sai da cratera, a terra morta chega ao máximo, **todas as Tropas caem** e a Terra fica escura para sempre. Título "O Necron venceu". Epílogo: escondidos, poucos Lanternas ainda guardam uma faísca e juram trazer o Arauto de volta, queira ele ou não (gancho para a próxima saga, em que o jogador será purificado sem escolha).
- Depois da Noite Eterna, a batalha final da linha do herói não começa mais (o Necron venceu para o mundo todo).
- Comando de teste: **/lantern saga tempt** (força a pergunta).

## 0.57.1 — O caminho para a próxima saga (Parallax)

- **O que fica guardado:** cada jogador guarda como terminou a saga do Necron: **herói** (fez o Ritual da Terra) ou **corrompido** (aceitou a Morte e o Necron venceu). O mundo guarda que o **Parallax despertou** (nos dois finais) e, no final corrompido, que os **últimos Lanternas juraram purificar o Arauto**.
- **A ideia da próxima saga (do dono):** quem seguiu o Necron é purificado pelos Lanternas que restaram, sem poder escolher; mas a alma purificada não volta vazia: **ele acaba se tornando o próprio Parallax**. Quem foi herói enfrenta o Parallax que acordou em Korugar.
- **Presságios até lá:**
  - no fim da Noite Eterna, por um instante, algo brilha amarelo no fundo do anel negro do Arauto... e sorri;
  - depois disso, de vez em quando (uns 15 minutos em média), o anel negro dele brilha amarelo e ele ouve sussurros ("Você tem medo de quê, Arauto?");
  - para o herói, ao chegar em Korugar, às vezes a Bateria Central treme, como se algo lá dentro estivesse acordado.
- O guia: "Prepare-se" agora fala da saga do Necron, e a "Transmissão Interceptada" (com spoiler) vem de Korugar: "O Medo Desperta — em breve".
- **/lantern saga next** mostra o caminho guardado do jogador e as marcas do mundo.

## 0.57.2 — Correção do resgate dos moradores

- No socorro com moradores cercados (Tropas Laranja e Azul), o resgate às vezes não andava depois do clique. Agora: basta ficar ao lado do morador (ou pairar perto dele com o anel) um instante para a bolha de luz começar, sem precisar clicar; a luz só se solta se você se afastar mais de 6 blocos na horizontal ou 4 na altura; e o resgate anda mesmo se a missão estiver em outro estado.

## 0.57.3 — A Morte não tem bateria

- O Anel Preto do **Arauto da Morte** e o anel do **Portador Negro** (inclusive o de quem aceitou a Morte na saga do Necron) não gastam carga: estão sempre cheios e nunca precisam recarregar, como o Anel Branco. A Morte não tem bateria.

## 0.58.0 — Saga do Necron: cutscenes e as missões que faltavam

**Cutscenes** (câmera de cinema no mundo, faixas pretas, legendas, transições e sons; o jogador fica parado e não leva dano):
- **A queda do Necron:** vencido, ele fica de pé encarando quem lutou ("Vocês... acham que acabou?"), cai de joelhos com a cabeça baixa e a foice escorregando ("A Morte não acaba. Ela só... espera."), e se desfaz em almas; a câmera sobe e mostra a cratera inteira.
- **O Despertar:** a câmera gira em volta do Embrião no Santuário enquanto o coração dele bate cada vez mais forte; ele sobe pelo poço até sumir no céu; num clarão branco o jogador vai para a borda da cratera e vê o Embrião descer do céu, enorme, e soltar a onda de luz. (O caminho do Embrião mudou: ele sobe sobre o Santuário e desce sobre a cratera, então quem estiver num lugar ou no outro vê.)
- **O Juramento:** de trás do Arauto, a figura imensa do Necron; um close do rosto dele, de baixo; a câmera gira por cima do Arauto ajoelhado e um clarão roxo fecha o juramento.
- **A Noite Eterna:** o Embrião apagado sai das mãos do Arauto e entra no peito do Necron, soltando almas; a câmera sobe enquanto a onda escura cobre a Terra.
- **O Espectro:** a sombra do jogador se levanta do chão, devagar, e encara o dono.
- **Parallax:** no escuro, um olho amarelo de pupila em fenda se abre, com faíscas de medo subindo (no fim do Ritual da Terra). No fim da Noite Eterna, a versão curta: o olho aparece no fundo do anel negro.

**A linha corrompida, mais longa** (entre Apagar as Luzes e a Noite Eterna):
- **A Caçada** (necron_c2b): quatro Lanternas fugiram para a Terra com notícias do Arauto. O anel negro os fareja (uma coluna cinza-roxa sobre cada um); cada fugitivo anda com dois companheiros e fala ao ser achado ("Volte, portador. Ainda dá tempo de voltar.").
- **Aurora Apagada** (necron_c2c): o Sgt. Rui enfrenta o Arauto ("A Lia ainda desenha você no caderno..."); quatro **Guardas de Aurora** (golens) defendem a praça; vencidos, ficar 15 segundos junto ao escudo de luz da Dra. Lívia até ele se apagar.
- **A Última Resistência** (necron_c3b), o clímax: apagado o Embrião, os últimos Lanternas descem sobre a cratera. Três ondas: oito Lanternas; dez com dois oficiais; e os **três líderes**, cada um com barra de chefe e uma onda da sua cor (o primeiro é o líder da Tropa que o Arauto traiu: "Eu te dei o anel. Eu te ensinei a voar."). Os servos do Necron lutam do lado do Arauto. Se ele cair ou sair da cratera, a resistência se reagrupa.

**Os epílogos:**
- **Herói — O Dia Seguinte** (necron_10): Aurora comemora com fogos nas cores das sete Tropas; o Sgt. Rui agradece, a Dra. Lívia conta que o pulso da Vida sumiu no espaço (e que há um sinal amarelo estranho vindo de Korugar) e entrega a **Medalha da Última Luz**.
- **Corrompido:** no fim da Noite Eterna, o **Fragmento da Noite Eterna** fica na mão do Arauto ("Às vezes, lá no fundo, brilha amarelo.").

## 0.58.1 — O Necron, em detalhe

O Necron ganhou um modelo novo, um pouco maior e muito mais detalhado: o crânio é arredondado e esculpido (sobrancelhas, órbitas fundas com uma brasa azul fria no fundo, maçãs do rosto, nariz, têmporas fundas), cheio de rachaduras, com restos de pele seca, couro cabeludo podre e fios de cabelo; os dentes são um a um, alguns faltando. No peito aberto, as costelas, o esterno e o coração da Morte; no ombro, uma ombreira com um crânio; no cinto, correntes e outro crânio pendurado. As mãos terminam em garras de osso. A foice tem a lâmina serrilhada, rebites, um crânio cravado na base e a pérola negra presa por garras.

## 0.58.2 — A Forma do Necron

O Arauto da Morte ganhou o dom mais temido do Anel Preto: por 60 segundos, ele **vira o Necron**. O corpo some e, no lugar, todos veem a figura do Necron, com o capuz, o crânio rachado e a foice com a pérola negra.
- **O Grito da Morte:** ao se transformar, uma onda de almas fere, empurra, cega e seca quem está perto.
- **A foice:** cada golpe corpo a corpo vira um corte em arco, que atinge os inimigos na frente e devolve um pouco de vida.
- **A aura da Morte:** os inimigos em volta secam e ficam lentos.
- Força, resistência, e os outros dons da Morte (Mãos dos Mortos, Drenar, Mortalha, Túmulo) ficam mais fortes e recarregam mais rápido.
- Libera com a afinidade Confiável; recarga de 3 minutos.

## 0.59.0 — Versões de teste da saga do Necron

A saga pode ser entregue em cinco partes para os testadores (veja docs/VERSOES_TESTE.md). A história não muda: cada
versão de teste só para num ponto e avisa que a continuação vem na próxima.

| Teste | Libera |
|---|---|
| 1 | Capítulos 1 e 2 (Vila Aurora, a cratera, o primeiro encontro com o Necron) |
| 2 | Capítulos 3 e 4 (Duas Luzes, treino, duelo, Âncoras) |
| 3 | Capítulos 5 e 6 (Socorro e Ruínas) |
| 4 | Capítulos 7 e 8 (a Terra escurece, a batalha final) e a Forma do Necron |
| 5 | Capítulo 9, epílogo, a Tentação e a linha corrompida |

## 0.59.1 — Emoções instáveis, a imersão na Bateria e o Necron revisto

**Emoções instáveis** (só depois que o Anel da Vida se parte, no começo da saga do Necron; pode ser desligado na config, `instabilidade_emocional`)
- A emoção do seu anel se acumula com o que você vive: levar dano, ferir, matar e ficar com pouca vida. Fora de combate, ela baixa sozinha.
- Cada Tropa sente mais uma coisa:
  - **Raiva** (vermelho): ferve mais rápido.
  - **Medo** (amarelo): cresce rápido com pouca vida.
  - **Avareza** (laranja): sobe a cada item recolhido.
  - **Amor** (violeta) e **Compaixão** (índigo): sobem quando alguém perto de você é ferido.
- **No limite, o anel exige controle:** aparece a tela do juramento (a mesma da Bateria Central) com os dois primeiros versos e **10 segundos** (20 escrevendo).
  - **Conseguiu:** +1 de **maestria** daquela emoção, e ela passa a demorar mais para transbordar. Com 10 de maestria você a domina; no futuro, poderá entrar em frenesi de propósito.
  - **Não conseguiu (ou fechou a tela):** **frenesi** por 20 s, com mais força e velocidade e constructos 30% mais fortes, mas a fome dispara. Depois, 10 s de cansaço (fraqueza e lentidão).
  - Depois de cada vez, a emoção fica alguns minutos sem pedir de novo.
- `/lantern emotion` mostra a emoção acumulada, o limite, a maestria e a imersão.

**Imersão na Bateria Central** (como o Larfleeze, que passou bilhões de anos ao lado do Ofidiano dentro da Bateria laranja; opção `imersao_bateria`)
- Cada entidade emocional mora na Bateria Central da sua Tropa. Ficar perto dela (até 24 blocos) com o anel daquela Tropa banha você na luz dela.
- O tempo acumula em 4 níveis: **30 min, 2 h, 5 h e 10 h**. Cada nível deixa os constructos 4% mais fortes, **para sempre** (até +16%).
- O preço: quanto mais imerso, mais instável a emoção (o limite baixa).

**Necron**
- A foice agora é como uma **bengala**: a mão fica à frente e a haste em pé, apoiada no chão à frente dele.
- O giro da foice saiu. No lugar: depois de uns 11 s parado, ele **pega uma caveira** na outra mão, ergue diante do rosto e **se alimenta**, com faixas de luz saindo da caveira para a boca dele; no fim, ela vira pó. Vale para o chefe e para a Forma do Necron; nas cutscenes, não.

**Segundo anel**
- A cena não dispara mais ao entrar no mundo, fecha qualquer menu aberto e esconde a mão de primeira pessoa.
- Ficou mais viva: você ergue a mão à frente do peito, as faíscas giram em espiral até ela, um aro de luz se fecha em volta do dedo e, no fim, os braços se abrem na onda.

## 0.59.2 — Frenesi de propósito e a aura de vapor

- **Frenesi de propósito:** com a emoção dominada (maestria 10), **Alt+G** solta o frenesi quando você quiser. É um frenesi controlado: a fome não dispara e o cansaço dura metade. Depois, 2 minutos de espera.
- **Imersão mais rápida:** os 4 níveis agora são **5 min, 15 min, 40 min e 80 min** perto da Bateria Central da sua Tropa.
- **Aura de vapor:** banhado pela luz, a aura fica maior e o corpo solta um vapor na cor da Tropa, como o suor evaporando de quem se exercita num dia frio. Acontece:
  - perto da Bateria Central da sua Tropa;
  - dentro da Fonte (a dimensão atrás da Bateria);
  - com a sobrecarga do Banho de Luz.

## 0.59.3 — O esqueleto de animação do Necron

- **Braços:** ombro (clavícula e ombreira) → bíceps → antebraço (cotovelo) → mão → dedos. A foice fica presa na mão direita; a caveira, na esquerda.
- **Pernas novas, de osso:** bacia → coxa → canela (joelho) → pé. A túnica se abre na frente e a barra subiu acima das canelas, para os passos aparecerem.
- **Animações em quadros-chave**, no formato do Blockbench, no arquivo `animations/entity/necron.animation.json`: parado (a foice como bengala), andar, voar, golpe 1, golpe 2, conjurar, surgir, alimentar, ajoelhar e cair.
  - Elas são geradas por `ferramentas/anim_necron.py`, e o mod as mistura com suavidade conforme o que ele está fazendo.
  - **Para ajustar no Blockbench:** abra `geo/entity/necron.geo.json` e o arquivo de animação. Se você editar no Blockbench, não rode mais o `anim_necron.py`, porque ele reescreve o arquivo.

## 0.60.0 — As entidades emocionais nas Baterias Centrais

Cada emoção tem a sua entidade, um animal feito de energia, como nos quadrinhos. Elas estão **presas dentro das Baterias Centrais**: nadam em volta do núcleo e são vistas brilhando através do vidro.

| Tropa | Entidade | Forma |
|---|---|---|
| Verde | Íon (a Vontade) | uma baleia do espaço pálida, com nadadeiras e cauda em fitas |
| Amarelo | Parallax (o Medo) | um inseto enorme, com asas, presas, antenas e 6 patas |
| Vermelho | o Açougueiro (a Raiva) | um touro-demônio com chifres e crina de espinhos |
| Laranja | Ofidiano (a Avareza) | uma serpente coroada, com capuz de espinhos |
| Azul | Adara (a Esperança) | uma ave de asas largas e cauda em leque |
| Índigo | o Prosélito (a Compaixão) | uma lula com oito tentáculos e dois longos de caça |
| Violeta | o Predador (o Amor) | uma fera reptiliana de cabeça grande, com chifres e franja de espinhos |

É delas a luz que banha quem fica perto da Bateria (a imersão), e é daqui que um dia o Parallax vai escapar.


## 0.60.2 — Correções dos beta testers

- **Lanternas Negros do Necron:** os servos que são Lanternas Negros não atacavam o jogador (no resgate dos moradores cercados de Aurora e no resto da saga). Eles só atacavam quem usasse o anel de uma Tropa inimiga da Negra. Agora todo servo do Necron ataca o jogador e os Lanternas das Tropas (quem aceitou a Morte continua em paz com eles).
- **Ves'Kai de Nok:** os saudáveis às vezes apareciam ajoelhados como os feridos, ou ficavam trocando de pose. Agora só o ferido fica ajoelhado.
- **Prova da Emoção do Índigo (nível 50):** curar Ves'Kai feridos, Lanternas aliados e bichos domados agora conta (antes só animais, aldeões e jogadores, e quem jogava sozinho ficava travado).
- **Provas da Fonte do Amor e da Esperança:** o par perdido e os Aelínos nasciam dentro das paredes e morriam sufocados; agora nascem de pé. A prova do Amor também falhava na hora porque o par, longe da praça, era guardado pelo jogo assim que nascia; agora só falha se um deles morrer de verdade.
- **Piloto automático:** em alta velocidade, um ponto de desvio ou o destino de lado e perto fazia o piloto andar em círculos; agora ele solta a hiperpropulsão para virar e pula o ponto se não chegar mais perto em 10 s. Saindo de perto de um planeta com o destino do outro lado, a rota agora contorna o planeta.

## 0.60.3 — Os Desafios das Memórias e as entidades dentro da Fonte

**O Salão das Memórias** (dentro da Fonte de cada Tropa, a oeste da plataforma de chegada)
- O Arquivo virou um salão flutuante:
  - piso com anéis de luz, 12 colunas de vidro com arcos;
  - as estátuas de quatro Lanternas lendários da Tropa (o do livro, numa base mais alta e com auréola);
  - o **Altar dos Desafios** ao lado do livro.
- Em volta da Fonte flutuam cristais da cor da Tropa.

**Os Desafios**
- Clique no altar: aparecem os quatro lendários das histórias, do mais fraco ao do livro, com a história de cada um.
- **Desafiar** chama o Eco dele no meio do salão. O Eco é um Lanterna daquela Tropa, mais forte a cada nível, com barra de vida.
- **Vencer** dá **Essência da Fonte**, os pontos da Árvore da Luz (tecla P):

| Lendário | 1º | 2º | 3º | 4º (o do livro) |
|---|---|---|---|---|
| 1ª vitória | 8 | 12 | 18 | 25 |

  Depois da primeira vitória, cada uma dá 3, e o Eco leva 10 minutos para voltar.
- Com os nós da árvore abertos (8), o Coração da Emoção (o chefe da Ilha) pode despertar.
- Morrer, sair da Fonte ou se afastar do salão encerra o desafio. Só o anel da própria Tropa pode desafiar.

| Tropa | Os lendários (do 1º ao do livro) |
|---|---|
| Verde | Taro Venn · Ilka Dorran · Mestre Oruvai · Kheru, a Primeira Sentinela |
| Amarelo | Sekk, o Rastejante · Vharra Dusk · Imperatriz Nhol · Vigia Orrun |
| Vermelho | Brask · Ruuna Cinzaferro · Khaldor Sangue-Velho · Varek, o Juramentado |
| Laranja | Pib Moedaboa · Zarkas · Rainha Ovir · Thal-Morro, o Último Mercador |
| Azul | Neme · Capitão Arlo Brisa · Sora Vel · Lio, que acendeu a primeira estrela azul |
| Índigo | Tuun · Mãe Silen · o Irmão Calado · Anûr, a Peregrina Sem Palavras |
| Violeta | Lissa · Corin, o Fiel · Rainha Ameth · Ysel |

**As entidades dentro da Fonte**
- As entidades emocionais agora vivem **dentro da Fonte**, em tamanho real (dezenas de blocos), nadando devagar no céu dela. Não aparecem mais em volta da Bateria.
- Foram refeitas pelas referências dos quadrinhos:
  - Íon: um peixe de nadadeiras longas e bigodes;
  - Parallax: um demônio-inseto de pé, com cauda de serpente, braços com garras e asas;
  - o Açougueiro: um touro corcunda, de chifres longos e presas;
  - o Predador: uma fera esquelética de cabeça alongada.
- É de uma delas que, na próxima saga, o Parallax vai escapar.

## 0.60.4 — As entidades presas

- Dentro de cada Fonte, depois do Salão do Conselho (ao norte), fica a **prisão da entidade**, como a cela da Kurama:
  - uma sala escura com o chão de água;
  - grades gigantes, de 42 blocos, na cor da Tropa;
  - um selo de papel no portão do meio.
- A entidade fica no fundo da cela. Quando alguém se aproxima, ela vem até as grades:
  - as compridas (Íon, Ofidiano, Açougueiro e Predador) andam de perfil de um lado para o outro, como uma fera enjaulada;
  - as outras (Parallax, Adara e Prosélito) encaram quem chega.
- **Clique direito nas grades:** a entidade fala, em 5 falas que aparecem letra por letra. Ela conta quem é, quem a prendeu e o que sofre ali, e **ameaça a Tropa do anel** de quem a ouve.
- Elas não nadam mais no céu da Fonte: estão presas.

## 0.60.5 — /lantern rebuild em qualquer lugar

`/lantern rebuild` (operador) refaz as estruturas do mod na dimensão onde você está:

| Onde | O que refaz |
|---|---|
| Numa Fonte | as salas, o Salão das Memórias (com o Altar dos Desafios) e a prisão da entidade |
| Num planeta das Tropas | a cidade inteira, pedaço por pedaço: cidade do povo, quartel com a Bateria Central, palácio de Oa e arena (leva uns 30 s) |
| Na Terra | a Cidade Aurora; a cratera do Necron, cavada de novo no mesmo lugar; e o Santuário |

Só os blocos voltam: moradores, naves e alvos de treino que já existem não são duplicados (os que faltarem voltam sozinhos).

## 0.60.6 — O caixão e as correntes

- A prisão de cada entidade agora é como no epílogo da Noite Mais Densa:
  - um **caixão de pedra gigante**, entalhado e rachado, com as rachaduras brilhando na cor da Tropa;
  - ele fica numa ilha de rocha escura, amarrado por **correntes de energia**, elo por elo, que cruzam em X por cima e se prendem em argolas no chão e em quatro pilares.
- **Na frente, o emblema** com o símbolo da entidade:

| Entidade | Símbolo |
|---|---|
| Íon | um peixe |
| Parallax | um besouro de garras |
| Açougueiro | uma cabeça de touro |
| Ofidiano | uma espiral de serpente |
| Adara | uma ave |
| Prosélito | um olho de tentáculos |
| Predador | um coração com presas |

- **Clique direito numa corrente** (ou no caixão): a tampa treme, as correntes se esticam e a entidade aparece como **projeção de luz** acima do caixão, para falar.
- **As entidades em luz:** foram refeitas em formas lisas, como massinha de energia (esferas, tubos que afinam e membranas), com o esqueleto contínuo. As pernas e os braços ficam ligados nas juntas.


## 0.60.5 — "Duas Luzes" destravada

- O slot do segundo anel (no punho) só abria com o botão "Preparar Dois Anéis" da Árvore das Emoções, que só funciona com o Anel da Vida no dedo. Quem dominou a Vida sem apertar o botão entrava na saga, o Anel da Vida se partia e o slot nunca mais abria: a missão "Duas Luzes" travava. Agora, quem dominou a Vida ganha o corpo preparado para Dois Anéis sozinho (aparece uma mensagem).
- Durante a "Duas Luzes", a cada 10 segundos o anel diz por que o segundo anel ainda não vale: falta o anel no punho, ele é da mesma Tropa do anel do dedo, está corrompido, é de outro dono, ou é o Preto/Branco.
- O texto da missão dizia "um segundo anel de qualquer Tropa"; o certo é de outra Tropa (diferente da do anel do dedo).

## 0.60.8 — O selo, a calma e ajustes

- **O selo da prisão:**
  - As correntes de cada Fonte enfraquecem com o tempo (1% a cada 2 minutos).
  - O portador reforça mirando o **laser do anel daquela Tropa** nas correntes: +1% a cada meio segundo e **1 de Essência a cada 2%**, enquanto o selo não estiver cheio. Abaixo de 60%, as correntes piscam e perdem o brilho.
  - **Com dois anéis equipados, o laser enfraquece as correntes.** O anel avisa 3 vezes; na quarta, a Bateria Central expulsa o portador, que fica **10 minutos** sem poder entrar na Fonte.
- **Instabilidade emocional:**
  - A prova do juramento nunca vem no meio de uma luta: com a emoção no limite, ela espera **10 minutos sem você ser atacado**.
  - Entre uma vez e outra: 20 minutos se você resistiu, 30 se entrou em frenesi.
- **Escudo do botão direito:** só sobe com a mira no vazio. Mirando um bloco ou as correntes da prisão, o clique é deles.
- **As rachaduras do caixão** brilham como lava, como energia correndo, na cor da própria Tropa.
- **Constructos e o laser** não somem mais na frente da prisão.
- **Essência por ficar parado na Fonte:** 1 por minuto (era 2). Vale mais a pena jogar.

## 0.61.0 — As Fontes refeitas e as primeiras atividades

**Só o essencial, no estilo de cada emoção**
- Dentro de cada Fonte ficaram só:
  - a **arena**, com o Altar dos Desafios, onde acontecem os desafios e as atividades;
  - a **ilha do chefe**;
  - a **prisão com o caixão**;
  - as pontes entre eles.
- Saíram a Forja, o Salão do Conselho e os cristais soltos.
- Cada Fonte tem a sua paleta e a sua marca em volta desses lugares:

| Fonte | Estilo |
|---|---|
| Verde | quartzo e obeliscos de vidro verde (a geometria de Oa) |
| Amarela | espinhos góticos escuros com luzes amarelas (Korugar) |
| Vermelha | tijolos vermelhos, magma e rochas de basalto (o vulcão da Raiva) |
| Laranja | terracota e montes de ouro (o tesouro) |
| Azul | quartzo, flores e colunas de luz (o jardim) |
| Índigo | areia, totens e fogueiras (a tribo) |
| Violeta | ametista e cristais (o palácio de cristal) |

**Atividades (no altar da arena)**
- **Corrida de voo:**
  - 13 anéis de luz pelo céu da Fonte, passando pela prisão, pela arena e pela ilha do chefe. O próximo anel é o mais claro.
  - Ouro até 55 s (12 de Essência), prata até 75 s (7) e bronze (4).
  - Ficam guardados o seu melhor tempo e o recorde da Fonte (com o nome de quem fez).
- **Fragmentos de emoção:** enquanto há alguém na Fonte, aparece um cristal de luz por minuto pelas ilhas (às vezes bem no alto), até 4 de uma vez. Cada um dá +2 de Essência.
- **Tarefas do dia:** 3 por dia (pegar fragmentos, terminar corridas, vencer Ecos, reforçar o selo...). Cada uma dá 6 de Essência, e as três juntas dão mais 10.


## 0.61.1 — A atividade de cada Tropa

No Altar dos Desafios há um botão com o nome da atividade da Fonte. Ao começar, um palco de luz aparece flutuando acima da arena (as estátuas e a arena ficam intactas) e some quando termina. Dura até 2 minutos; sair do palco encerra. Só uma pessoa por vez.

- **Verde — A Ponte de Kheru:** refugiados atravessam uma ponte de vidro. Pedaços racham (ficam laranja) e caem em 3 s; o laser segura o pedaço. Cada refugiado salvo = 1 ponto (bronze 3, prata 6, ouro 9).
- **Amarelo — O Labirinto do Medo:** labirinto coberto, no escuro (Escuridão). 10 cristais do medo; pesadelos atravessam as paredes. 1 ponto por cristal (3/5/8).
- **Vermelho — A Arena de Sangue:** ondas que pioram (zumbis, esqueletos, husks, esqueletos wither). Cada abate soma raiva (Força maior); 6 s sem matar, a raiva esfria. 1 ponto por abate (10/20/30).
- **Laranja — O Cofre:** blocos de ouro aparecem no palco. Cada um pego deixa você mais lento; deposite no centro dourado. Guardas de armadura de ouro tomam metade do que você carrega. 1 ponto por ouro depositado (10/20/35).
- **Azul — O Jardim da Esperança:** 12 orbes em círculo; a escuridão apaga um de cada vez, cada vez mais rápido. Reacenda com clique direito ou laser. Cada orbe reacendido vale 1 ponto (20/40/60); se todos se apagarem, acaba.
- **Índigo — A Peregrinação:** peregrinos atravessam o palco; zumbis vão atrás deles. Proteja-os e cure-os com clique direito. 1 ponto por peregrino que chega (3/6/9).
- **Violeta — Os Cristais do Amor:** quatro cristais brilham numa ordem; repita clicando neles para libertar o casal preso. Cada acerto aumenta a sequência; errar chama um inimigo e recomeça. 1 ponto por casal (2/4/6).

Recompensa: bronze 5, prata 9, ouro 14 de Essência (1 sem medalha). Uma medalha conta como a tarefa do dia "atividade".

## 0.61.2 — A aura de chama e o banho na Bateria

Banhado pela luz (sobrecarga, dentro da Fonte ou perto da Bateria Central da sua Tropa), o portador ganha a mesma aura do anel, mas no formato de uma chama grande que sobe acima da cabeça em línguas. Perto da Bateria Central da própria Tropa, o corpo inteiro fica da cor da Tropa, como se fosse feito da própria luz; quem usa dois anéis fica só levemente tingido.

## Plano — as entidades libertadas (próxima saga)

O que aparece hoje (a prisão, o `/lantern entity`) é só a forma de energia delas, pequena. Quando forem libertadas das Baterias Centrais, cada entidade aparece de verdade:

- **Mesmo desenho:** o mesmo esqueleto e as mesmas formas de hoje (Íon tubarão, Parallax demônio-inseto, Açougueiro touro, Ofidiano serpente coroada, Adara ave, Prosélito lula, Predador fera reptiliana), as mesmas animações.
- **Sólidas, com textura:** pele de verdade em vez de luz transparente: couro de tubarão (Íon), carapaça quitinosa (Parallax), couro e chifre (Açougueiro), escamas (Ofidiano), penas (Adara), pele lisa de lula com cromatóforos (Prosélito), escamas grossas e osso (Predador). Olhos, veios e marcas brilhando na cor da Tropa.
- **Energia em volta:** a mesma aura do portador (o halo da cor da Tropa contornando o corpo inteiro), em escala gigante.
- **Tamanho:** maiores que os planetas (o Íon com uns 600 a 1.000 blocos de comprimento), vagando pelo espaço de tempos em tempos, como o Mogo.

## 1.0.3 — Saga do Necron compartilhada (multiplayer)
Quando o primeiro jogador divide o Anel da Vida, todos assistem à cena. Quem ainda está com o Anel da Vida, ao dominá-lo, divide sem cena e ganha o segundo anel. As missões da saga e o progresso do mundo são os mesmos para todos do mesmo lado (heróis com heróis, corrompidos com corrompidos); ir até um lugar, os dois anéis, a cratera e a sombra continuam de cada um.

## 1.7.0 — Saga do Parallax, linha do herói: Capítulos 5 a 9 (fim da linha)

- **Capítulo 5, A Tropa Sem Luz.** Com a Bateria Central drenada, todo anel verde só carrega até 20%. Primeiro ache outra luz (entre numa Fonte ou use o segundo anel). Depois faça alianças: vá à base de **Odym** (Sábio Aurenn), **Nok** (Irmã Velyn) e **Korugar** (Comandante Skarr) e defenda cada uma de duas ondas do medo. Cada aliança deixa o anel verde carregar mais 15%.
- **Capítulo 6, O Último Anel.** Em Oa, a **Guardiã Orvela**, a última que restou, forja o último anel verde das cinzas da Bateria: o anel volta a carregar inteiro. Depois, o treino: derrote 12 Ilusões do Medo.
- **Capítulo 7, Hora Zero.** O Dario tenta refazer o tempo para trazer Porto Celeste de volta. Três **fendas do tempo** abrem em volta da Vila Aurora: vença os Ecos do Tempo e fique 5 segundos dentro de cada fenda para selá-la. Depois Aurora começa a sumir: defenda o centro da vila de três ondas.
- **Capítulo 8, O Confronto.** Sobre Porto Celeste, a luta contra **Dario Vale, o Arauto do Parallax**, em três fases: construtos verdes, o medo e, por fim, o **Parallax** aparecendo gigante para fora do corpo dele, com ondas de choque. O Dario não morre: cai de joelhos.
- **Capítulo 9, Renascimento.** Fique perto do Dario e **agache** para arrancar o Parallax com a força de vontade (levantar perde força aos poucos). O Parallax foge para Oa e é preso na Bateria Central, que se reacende. O Dario se redime e volta para a Tropa. Prêmio: 30 níveis de experiência.

## 1.8.0 — O Setor Proibido e a Dimensão das Entidades
- O Setor Proibido (o centro do universo) fica depois de todos os planetas da saga: pega o quadrado que cobre Terra, Tropas e lendários, a ponta mais longe da Terra, e a poeira começa 200 blocos depois (portão a ~602 mil blocos da Terra).
- Só Arautos veem o setor no mapa e passam pelo portão; quem não é Arauto é empurrado para longe.
- Piloto automático de um Arauto indo para lá: o salto no hiperespaço chega em ~35 s (testado: 36,2 s, ~20 mil blocos/s).
- Galáxia de poeira cósmica redonda (~20 mil blocos) com estrelas, 14 mini sóis e o Portão das Entidades modelado em blocos no meio.
- Dimensão `lanterna:entidades`: morros e vales, céu estrelado e sete biomas (um por entidade): Campos da Fúria, Desfiladeiro da Cobiça, Ermo do Medo, Selva da Vontade, Bosque da Esperança, Vale da Compaixão, Jardim do Amor. Voando bem alto volta para o espaço, ao lado do portão.

## 1.8.1 — Várias entidades, barra das entidades e tamanho da forma
- Comando (operador): `/lantern arauto definir <jogador> <entidade> [confianca|forca]` e `/lantern arauto remover <jogador> <entidade>`.
- Barra das entidades à direita da barra de itens (a do anel continua à esquerda): [Alt+B entidade] [Alt+X poder 1] [Alt+C poder 2] [Alt+V transformação], com a espera enchendo e cadeado no que a entidade não dá.
- Alt+B abre "Suas Entidades": clicar escolhe a entidade dos poderes e da transformação; o controle deslizante muda o tamanho da forma (0,25x a 8x), que todos veem igual. Também: `/lantern arauto tamanho <vezes>`.
- A câmera do F5 gira em volta do meio da forma e se afasta conforme o tamanho.

## 1.8.2 — Sentir (Alt+F)
- Só Arautos: por 1 minuto, o mapa estelar (J) mostra as sete entidades (presa na Fonte, com o Arauto dela, ou vagando pelo espaço) e os outros Arautos, andando ao vivo. Espera de 3 minutos depois.
- Novo slot na barra das entidades (olho do Ender), com o tempo que falta. A barra encolhe para caber em telas com a interface grande.

## 1.8.3 — As entidades na Dimensão e o guia
- As sete entidades, com pele, passeiam gigantes pela Dimensão das Entidades, cada uma no seu bioma (o ponto do bioma mais perto do portão). Andam devagar em volta (uns 3 minutos por volta), rente ao chão; Íon, Adara e o Prosélito flutuam um pouco acima. Chegando perto, elas olham, rugem e dão o bote (só o susto).
- Guia do Portador (F9): capítulo novo **Entidades e Arautos** (as sete entidades e os caminhos, o que o Arauto ganha, a barra das entidades e o tamanho da forma, o Sentir, o Setor Proibido e a Dimensão, os comandos). Gerado por `ferramentas/guia_arautos.py`.

## 1.8.4 — Juntos no hiperespaço
- Quem entra no hiperespaço de outro jogador (seguindo pelo mapa ou encostando no rastro) agora vê os companheiros ao lado, dentro do mesmo túnel, com a pele de cada um, deitados como quem voa: o líder no meio, os outros alternando à esquerda e à direita. O servidor manda a lista do grupo a cada segundo.

## 1.9.0: As Provas e a Forma Verdadeira (Parallax)
- Teto do poder: 75% pela confiança, 45% à força. 100% só pelas Provas na Dimensão das Entidades.
- Parallax (Ermo do Medo): chegar perto dele abre a missão "As Provas de Parallax": subir ao Altar do Pavor, descer ao fundo do Poço dos Pesadelos e, de volta junto dele, vencer a Sombra do Parallax (chefe de 600 de vida, com o corpo da entidade e os poderes dela).
- Com 100%: Forma Verdadeira (Alt+T): 60 s, espera de 120 s; +40 de vida, +14 de dano, +14 de armadura; golpes com impacto; poderes Grito do Pavor (Alt+X), Garras do Medo (Alt+C) e Possessão (Alt+V). A forma de energia passa a ter espera de 15 s.
- As outras 6 entidades ainda não têm provas (dizem que ainda não é a hora).

## 1.9.1: A Possessão de verdade (Parallax, Forma Verdadeira, Alt+V)
- Os tentáculos agarram o alvo (jogador ou mob, até 24 blocos); o corpo de quem possui some e ele vê pelos olhos do alvo e controla o corpo dele (andar, pular, olhar, bater, trocar o item da mão) por 60 s. Espera de 3 min, contada depois que acaba.
- A vítima não abre inventário, não joga itens, não bate nem usa itens; aperta ESPAÇO para resistir (cada aperto tira meio segundo).
- Quem foi possuído fica imune a possessões por 30 min. Acaba se um dos dois morrer, sair ou mudar de mundo.

## 1.9.2: O Açougueiro, o laser transformado e o desempenho da Dimensão
- Provas do Açougueiro (Campos da Fúria): pisar no centro da Arena do Sangue, subir ao topo da Fonte da Vingança e vencer a Fúria do Açougueiro.
- Forma Verdadeira do Açougueiro, com poderes tirados dos quadrinhos (os Lanternas Vermelhos vomitam sangue fervendo; o Açougueiro é a fúria, um touro de chifres que vive da raiva dos outros): Vômito de Sangue (Alt+X, 8 s), Investida do Açougueiro (Alt+C, 12 s), Contágio da Fúria (Alt+V, 35 s: os mobs em volta se atacam entre si; jogadores ficam com o sangue fervendo).
- Transformado, o laser do punho sai da boca da criatura, grosso conforme o tamanho dela, e ela ruge ao disparar.
- Desempenho: as entidades com pele eram desenhadas em milhares de envios pequenos à placa de vídeo por quadro (5 FPS na Dimensão). Agora vão de uma vez, e as distantes ou fora da tela usam menos detalhe ou nem são desenhadas.

## 1.9.3: As entidades espalhadas pela Dimensão
- Cada Tropa continua com a entidade principal (a do bioma mais perto do portão, onde ficam as provas).
- Além dela, cada pedaço da Dimensão (célula de 320 blocos) cujo meio cai num bioma de entidade tem 50% de chance de ter a entidade daquele bioma passeando ali. A sorte é fixa pela semente do mundo (todos veem as mesmas). Num raio de 2000 blocos do portão aparecem umas 60.
- Qualquer uma delas serve para começar as provas (chegar perto da sua entidade).

## 1.9.4: Sentir na Dimensão
- Dentro da Dimensão das Entidades, o Sentir (Alt+F) mostra só a(s) entidade(s) de que você é Arauto: a mais perto de você (a principal ou uma das que passeiam pelos biomas). Um feixe de luz na cor dela sobe de onde ela está e uma seta no alto da tela aponta para ela com a distância. Dura 1 minuto, como o Sentir normal.

## 1.9.5: O Ofidiano (Laranja, a Cobiça)
- Provas no Desfiladeiro da Cobiça: entrar até o tesouro do Cofre da Cobiça, subir pela serpente até o Ninho da Serpente e vencer a Fome do Ofidiano.
- Forma Verdadeira (poderes da lore: a avareza que quer tudo para si e transforma quem devora em soldados de luz laranja): Roubo da Cobiça (Alt+X, 10 s: fios laranja roubam vida, absorção e os efeitos bons de quem está na frente), Constrição (Alt+C, 16 s: anéis de serpente se fecham, puxam todos para o meio e apertam por 5 s), Exército da Avareza (Alt+V, 60 s: quatro serpentes laranja caçam os inimigos por 20 s).

## 1.9.6: Uma entidade de cada na Dimensão
- Volta a existir só UMA entidade de cada Tropa na Dimensão inteira (a 1.9.3 tinha espalhado várias).
- O lugar dela é sorteado pela semente do mundo entre os pedaços do bioma dela, de 300 a 1500 blocos do portão (não é mais sempre o bioma mais perto). Fica salvo no mundo. Mundos onde as provas daquela entidade já foram construídas mantêm o lugar antigo.

## 1.9.7: Adara (Azul, a Esperança) e a mente protegida
- Possessão do Parallax: quem é Arauto de alguma entidade **pela confiança** fica imune, porque a própria entidade defende a mente dele. Arauto **à força** não tem essa proteção (a entidade não quer defendê-lo).
- Provas no Bosque da Esperança: pisar no farol do Santuário da Esperança, subir a escada da árvore de luz até o Ninho de Adara e vencer o Eco de Adara.
- Forma Verdadeira (poderes da lore: os Lanternas Azuis curam, sobrecarregam os anéis verdes e apagam a fúria vermelha): Luz da Esperança (Alt+X, 10 s: coluna de luz que cura e limpa os aliados e queima os inimigos), Escudo da Esperança (Alt+C, 25 s: cúpula de 10 s que empurra inimigos e desfaz projéteis), Tudo Ficará Bem (Alt+V, 60 s: aliados ganham força, velocidade e resistência por 20 s e os anéis voltam cheios; os inimigos perdem a vontade de lutar).

## 1.9.8: O corpo da forma (vale para toda transformação em criatura)
- Transformado (forma de energia ou Forma Verdadeira), o corpo do jogador passa a ser o corpo da criatura: a hitbox tem o tamanho do modelo e fica centrada nele (o peito no meio), com colisão de verdade nas paredes e no chão. Quem atira mira na criatura, não num ponto embaixo dela.
- Os olhos ficam na cabeça da criatura e o alcance dos golpes cresce com o tamanho dela.
- O corpo continua o da criatura ao trocar de mundo (planeta, espaço, dimensões). Quem está possuindo alguém volta ao tamanho normal enquanto o corpo está escondido.
- Os efeitos de voo saem do corpo da criatura, do tamanho e na cor dela: a cúpula do piloto automático, o cone e os riscos da hiperpropulsão, o rastro, o rastro do salto visto de fora e o túnel do hiperespaço (que abre largo o bastante para ela caber).
- Regra para as próximas formas: qualquer nova criatura em que o jogador se transforme usa o mesmo corpo (CorpoDaForma) e os mesmos efeitos escalados.

## 1.9.9: A Forma Cósmica
- Nova opção no Alt+B (botão abaixo do tamanho): Forma Cósmica. Ligada, quem está transformado (forma de energia ou Forma Verdadeira) no espaço fica do tamanho de planetas: 4 planetas de altura para Íon, Parallax e o Ofidiano, 3 para as outras. Fora do espaço volta sozinho ao tamanho da barra (e cresce de novo ao voltar ao espaço).
- A criatura cósmica é desenhada como os planetas do céu (sem o corte de distância), e a câmera de terceira pessoa se afasta para caber o corpo inteiro.
- O corpo físico (hitbox e colisão) para de crescer em 48 × 64 blocos, com o peito da criatura no meio: uma caixa do tamanho de planetas travaria o servidor.

## 2.0.0: O Prosélito (Anil), o Predador (Violeta) e Íon (Verde): as sete entidades completas
- Prosélito, provas no Vale da Compaixão: pisar no altar do Templo Índigo (zigurate de três degraus), subir ao alto da Torre do Cajado (com a ponta curva de cristal) e vencer o Lamento do Prosélito.
- Forma Verdadeira do Prosélito (lore: a Tribo Índigo se teletransporta com os cajados, obriga os outros a sentir compaixão e usa a luz das outras Tropas): Salto Índigo (Alt+X, 6 s: portal aqui e outro até 32 blocos à frente), Compaixão Forçada (Alt+C, 18 s: os inimigos na frente ficam paralisados de remorso por 5 s, esquecem o alvo e levam de volta o dano que causam), Luz Emprestada (Alt+V, 40 s: um poder de outra entidade ao acaso, na cor dela).
- Predador, provas no Jardim do Amor: entrar até o cristal do Coração de Cristal (câmara em forma de coração), subir ao Trono de Zamaron e vencer o Desejo do Predador.
- Forma Verdadeira do Predador (lore: as Safiras Estelares prendem em cristal e convertem quem tocam; o amor que devora): Prisão de Cristal (Alt+X, 12 s: até 3 inimigos presos em cristal por 4 s, que se parte com dano), Abraço do Predador (Alt+C, 16 s: laços puxam os inimigos para perto por 4 s, e bater neles cura), Conversão (Alt+V, 60 s: os monstros em volta lutam contra os outros monstros por 15 s; aliados ganham absorção).
- Íon (Verde), provas na Selva da Vontade: pisar no núcleo da Forja da Vontade (círculo com bigornas e pilares de esmeralda), subir ao mirante do Pico de Íon (agulha de 22 blocos) e vencer o Eco de Íon. Com ele, as sete entidades têm provas e Forma Verdadeira.
- Forma Verdadeira de Íon (lore: a luz verde vira o que a vontade imagina; Íon é a vontade que nada para): Martelo da Vontade (Alt+X, 8 s: um martelo gigante de energia desce 10 blocos à frente), Muralha da Vontade (Alt+C, 20 s: parede de energia de 10 s que desfaz projéteis e empurra inimigos), Vontade Inquebrável (Alt+V, 50 s: 15 s de resistência alta, força e velocidade; aliados ganham força).

## 2.1.0 — Poderes ligados (Alt+G), a Fusão secreta e o bebê

- **Alt+G** liga/desliga os poderes do Arauto. Ligados: contorno na cor da entidade, olhos acesos e energia vazando
  (riscos de luz que sobem ondulando). Desligados, X/C/V/T não funcionam. Todos os jogadores veem.
- **A Fusão (secreta):** a 100%, depois de 7 vezes na Forma Verdadeira, algo "quebra" e a entidade chama o Arauto.
  1. Encontrá-la na Dimensão das Entidades. 2. Ficar 45 s na Forma Verdadeira perto dela. 3. Derrotar 15 criaturas
  hostis na Forma Verdadeira. Fundido: a Forma Verdadeira não acaba sozinha (desfazer: Alt+T; espera de 10 s).
- **O bebê:** o fundido morto por outro jogador solta a entidade, pequena, vagando no espaço (8x mais devagar).
  Quem ficar perto dela uns segundos vira o Arauto (confiança), com ela a 5%; recarrega +1 a cada 20 s com Alt+G ligado, até 75%.
- **Guia (F9):** páginas Poderes ligados, As provas e os 100%, A Forma Verdadeira, A Forma Cósmica e Um sussurro.
- **Correções:** o Prosélito dava "dano passivo" (o efeito Vida Extra renovado tirava os corações extras); agora é
  vida máxima fixa. A criatura transformada não sufoca em paredes. "Arauto de O Prosélito" → "de Prosélito".

## 2.1.1 — Câmera e rastros da forma

- F5 transformado (forma de energia, Verdadeira e Cósmica): a câmera fica na linha da cabeça da criatura (antes, na cintura).
- Transformado, a criatura não deixa rastro: sem tubo/linhas de vento no super voo, sem partículas de voo e sem rastro no hiperespaço.

## 2.1.2 — Otimização das formas com pele

- Medido no teste: uma Forma Verdadeira desenhava ~209 mil vértices por quadro (pele 124 mil + luz 85 mil) e levava ~42 ms.
  Agora ~46 mil vértices e ~8 ms (cerca de 5x mais leve), sem mudar o visual de perto.
- Senos/cossenos em tabela; cada ponto da esfera calculado uma vez; tubos sem criar objetos por vértice.
- Esferas e tubos pequenos (garras, dentes, juntas) com menos faixas.
- A luz por cima da pele vira só o brilho de fora (o miolo ficava escondido dentro da pele) e com menos faixas.
- Detalhe pelo tamanho na tela: criaturas longe/pequenas na tela usam menos faixas; de perto, detalhe total.
- As texturas (512x512) não eram o problema.

## 2.1.3 — Poderes normais do Arauto com energia sólida

- Os poderes de fora da Forma Verdadeira (Alt+X e Alt+C das 7 entidades), a entrada/saída da forma de energia e o
  renascer da Adara deixaram as partículas do Minecraft e usam os efeitos de energia com textura (onda, cúpula,
  espinhos, correntes, fúria, chamas, espiral, coluna de luz, portal).

## 2.2.0: a saga do servidor e a chegada de quem entra depois

A história é do servidor. Quem entra depois recebe as missões do ponto em que o mundo está.

**Os pontos (`saga/SagaServidor`)**, com o nível mínimo de cada um:

| Ponto | Quando | Nível mínimo |
|---|---|---|
| Começo da saga inicial | mundo novo | 20 |
| Fim da saga inicial | alguém (que não está só alcançando) chegou ao nível 70 | 70 |
| Saga do Necron | o Anel da Vida foi dividido no mundo | 150 |
| Saga do Parallax | o Parallax despertou | 180 |

O servidor também guarda até que capítulo do Parallax já chegou (`saga:parallax_capN`).

**A chegada (`saga/Chegada`)**, para um jogador novo num servidor que já passou do começo:
1. **Um anel em Aurora** (`chegada_1`): chegar perto da Vila Aurora. O anel caído escolhe o jogador ali mesmo, sem a doutora, sem os fragmentos e sem o ritual. Num mundo sem a Vila, o anel chega onde ele estiver.
2. A linha curta da Tropa: o juramento na Bateria e os construtos.
3. **Treino** (`chegada_nivel_N`): chegar ao nível N, de 10 em 10, até o mínimo do servidor. Cada missão traz um tutorial de como ganhar XP naquela faixa. Acima do 150, também vencer 30 criaturas hostis. Enquanto estiver abaixo do mínimo, **toda XP vale o triplo**.
4. **Entrada na saga**: no fim da saga inicial, segue a linha principal; na saga do Necron, entra com o anel já dividido (sem perder nível) e a saga compartilhada entrega as missões dos heróis; na saga do Parallax, tudo o que vem antes conta como feito (sem os itens) e ele começa no capítulo em que o servidor está.

## 2.3.0: linha 2 (Eu Sou o Medo), a abertura

Para quem terminou a saga do Necron como Arauto da Morte, quando o Parallax desperta (`parallax/LinhaMedo`):

1. **A Partida do Necron** (`medo_1`, cena): a Terra morta; o Necron sobe e parte para longe.
2. **A Purificação** (`medo_2`, cena): os sete Lanternas da Resistência descem em volta do Arauto e o purificam à força. O anel negro se parte e volta o anel da Tropa de origem; a Morte deixa o jogador (e o Anel Negro fica livre no mundo).
3. **A Volta a Aurora** (`medo_3`): chegando perto, a onda escura derruba a Vila Aurora (uma vez por mundo); na chegada, a cena das ruínas.
4. **A Cidade de Luz** (`medo_4`): no meio de Aurora, usar um construto uma vez. A cidade inteira se ergue em construtos na cor da Tropa do jogador; a carga cai para 10% em 15 s e, nesta parte da história, não desce disso.
5. **O Guardião** (`medo_5`, cena): o Guardião Orem vem recolher o anel; o jogador não deixa, e o Guardião cai.

Os próximos capítulos (O Vazio, A Libertação, Crepúsculo...) continuam a partir daqui.

## 2.4.0: linha 2, O Vazio, A Libertação e Crepúsculo (`parallax/Crepusculo`)

- **O Vazio** (`medo_6`): Oa cortou a luz do anel (fica em 10%); a voz amarela fala no fundo dele. Juntar medo: vencer 25 criaturas hostis.
- **O Caminho até Korugar** (`medo_7`): chegar à Bateria Central de Korugar.
- **A Libertação** (`medo_8`): 40 s junto à Bateria quebrando a prisão, com a Tropa Amarela defendendo. Cena da fusão (o olho do Parallax): o jogador vira o **Arauto do Parallax a 100%** (Forma Verdadeira no Alt+T) e o anel fica amarelo. O servidor todo é avisado.
- **Crepúsculo** (`medo_9`..`medo_14`): drenar a Bateria Central de cada Tropa (Vermelha, Laranja, Verde, Azul, Índigo, Violeta): 45 s junto a ela, como Parallax, com os Lanternas da Tropa defendendo. Cada bateria drenada fica marcada no mundo (`medo:bateria_drenada:<tropa>`); as consequências (bateria quebrada, sem Lanternas nascendo) vêm no "Dominar Tudo".

## 2.5.0: linha 2, A Queda de Oa (`parallax/QuedaMedo`)

- **A Queda de Oa** (`medo_15`): como Parallax, chegar à Bateria Central de Oa. Primeiro oito Lanternas Verdes (dois oficiais); depois os três Guardiões (Ilen, Saya, Oruk), um de cada vez, com barra de chefe (260 de vida): flutuam, disparam a luz verde (6 de dano e lentidão a cada 2 s) e, feridos, chamam dois Lanternas. Quem morre ou se afasta mais de 140 blocos recomeça a etapa.
- **A Última Luz de Oa** (`medo_16`): 60 s junto à Bateria Central, com Lanternas chegando. Oa cai para o mundo todo (`medo:oa_caiu`; a Tropa Verde conta como drenada).
- Os Guardiões desta batalha usam a marca `lanterna_guardiao_chefe` (levam dano e morrem; os outros Guardiões continuam invulneráveis).

## 2.6.0 — Linha 2: Hora Zero e A Noite Final

- **medo_17 Hora Zero** (Aurora): três ondas da Resistência (8 Lanternas de todas as cores; 10 com 2 oficiais; os 7 líderes — Atros, Vosk, Kael, Sallek, Irmão Lumo, Munk, Seren — com 90 de vida). Barra "A Resistência · onda N de 3". Recomeça se o jogador morrer ou se afastar mais de 160 blocos. Precisa ser Arauto do Parallax.
- **medo_18 A Noite Final**: o Sol se apaga (marca de mundo `medo:noite_final`; ciclo do dia parado às 18000, chuva) para todo o servidor. O Parallax acende o Sol subindo acima de y=300 na Terra (volta o ciclo, dia 1000). Depois, a escolha clicável no chat (`/lantern parallax escolher redencao|dominar`, só vale com a tag `medo_escolha`):
  - **Redenção**: perde o vínculo com o Parallax, recebe o anel limpo da Tropa de origem, cena `medo_redencao`, marca `medo:redimiu`, tag `medo_final=redencao`.
  - **Dominar Tudo**: fica com o Parallax, cena `parallax_dominio`, marca `medo:dominou`, tag `medo_final=dominar`. As consequências no mundo (Baterias quebradas etc.) entram na próxima etapa.
- Classe `parallax/NoiteFinal.java`; teste `-Pscene=medo4`.

## 2.7.0 — O mundo do Dominar Tudo

- **Baterias quebradas** (`parallax/Dominio`): ao escolher Dominar Tudo, as seis Baterias Centrais (Vermelha, Laranja, Verde, Azul, Índigo, Violeta) ficam quebradas (marca `bateria:quebrada:<tropa>`). Modelo 3D próprio (`bateria_central_<t>_quebrada.geo.json`: sem o bojo de cima, vidro partido, apagada). O portal da Bateria não deixa entrar. Os Lanternas comuns dessas Tropas param de nascer (os de missão, guilda e lendários continuam).
- **Remanescentes** (`guilda/TropasNpc.remanescenteDe`): cerca de 2 em cada 10 planetas gerados viram refúgio de uma Tropa caída: guilda "Remanescentes · Tropa X", símbolo aleatório, 10 a 20 de defesa.
- **Invasão solo**: o Parallax dominante pode invadir planetas sem ter guilda (cria a guilda "Domínio de <nome>" na hora).
- **Essências e reconstrução** (`essencia/`): Essência de cada emoção em 6 níveis (Essência, Condensada, Cristal, Núcleo, Coração e o bloco maciço com o nome da emoção: "Medo", "Vontade"...). O **Compactador Emocional** junta 9 → 1 sozinho, nível por nível (Shift + mão vazia troca a emoção; Essência de Poder entra como a emoção escolhida; aceita funil). Com o bloco maciço na mão, clique direito perto da Bateria quebrada da Tropa daquela emoção: o bloco se encaixa no vidro partido e a cena `bateria_reconstrucao` (10 s) refaz a Bateria. A Tropa volta.
- **O eco do Parallax** (`parallax/EcoParallax`): no confronto final dos heróis (`parallax_21`), se o jogador Parallax estiver online os heróis caçam ele de verdade (a morte dele em PvP conta); se estiver offline, aparece o eco, com a pele dele, e a vitória conta como real (Baterias consertadas). Quando ele volta, fica sabendo que perdeu; pode quebrar Baterias de novo (45 s agachado junto a uma Bateria inteira, num planeta de Tropa), mas a história não recomeça.
- **Devorar planetas** (`parallax/Devorar`, Alt+Z): o Parallax na Forma Verdadeira, fundido ou dominante, perto de um planeta gerado. Do Parallax fica só a cabeça; a fumaça negra (com faíscas âmbar) vai até o planeta, envolve e aperta até ele sumir do servidor (lista salva em `lanterna_planetas_devorados`). 5 s; 10 s em planeta de guilda ou de Tropa (os Lanternas de lá atiram raios pequeninos, sem efeito). Espera de 5 min. Não podem ser devorados: a Terra, os planetas das Tropas e os dos lendários. Quem estiver no planeta é jogado para o espaço; a guilda perde o planeta.
- **Altura dos olhos da aura do Arauto**: botões ▲ ▼ no menu Alt+B.
- **O Parallax da linha do herói voando** (`TerranoRenderer`): no ar ele voa de verdade (deitado na direção do voo, braço para a frente; parado no ar, flutuando com os braços abertos), em vez de andar.
- Testes: `-Pscene=dominio`, `essencias`, `eco`, `devorar`, `voo`.

## 2.7.1 — Correção: quem subia ao espaço caía de volta na Terra

- Quem chegava ao espaço sem o voo ligado era puxado pela gravidade leve do espaço, caía em cima da Terra e, ~20 s depois, "pousava" de novo nela (`space/SpaceTravel`). Agora quem tem anel com energia chega já voando; quem não tem fica flutuando parado por 30 s para poder ligar o voo. Teste: `-Pscene=subida`.

## 2.7.2 — Arauto voa e respira no espaço; formas e entidades vistas de longe

- **Alt+G ligado = voo e oxigênio** (`RingPowers.vooArauto`): o Arauto com os poderes ligados liga o voo no V e respira no espaço, mesmo sem anel e sem gastar carga (hiperpropulsão incluída). Ao desligar o Alt+G, quem voava só pelo Arauto para de voar.
- **De longe no espaço** (`client/entidades/Longe`): as formas dos Arautos (energia ou Verdadeira, qualquer tamanho) e as entidades vagando aparecem de qualquer distância: o servidor manda a posição dos transformados a cada meio segundo para todos no espaço (`PoderesArauto.Longe`); de longe elas são puxadas para perto da câmera e encolhidas na mesma proporção, sem a névoa, com um brilho na cor delas. Teste: `-Pscene=longe`.

## 2.7.3 — Servidor: posição velha da rede mandando o jogador de volta à Terra

- No servidor dedicado, às vezes o jogo manda uma posição velha (a do mundo normal, x/z perto de 0), que no espaço fica dentro da Terra, e o jogador "pousava" na Terra logo depois de sair. Agora só pousa num planeta quem atravessou a superfície voando; um pulo de mais de 250 blocos para dentro de um planeta (fora do piloto automático, da hiperpropulsão e do hiperespaço) é tratado como erro de rede: o jogador volta para onde estava e o servidor escreve no log `Lanterna: <nome> apareceu dentro de <planeta> ... posição velha da rede, voltando`. Teste: `-Pscene=rede`.

## 2.7.4 — A proteção da 2.7.3 de verdade + log de pouso

- A 2.7.3 saiu sem a mudança no SpaceTravel (só o teste foi junto). Agora está no código: o servidor guarda o último ponto bom de cada jogador no espaço; se ele aparece dentro de um planeta vindo de mais de 150 blocos da superfície (sem piloto automático, hiperpropulsão ou hiperespaço), volta para esse ponto e o log mostra `posição velha da rede, voltando`.
- Todo pouso agora fica no log: `Lanterna: <nome> pousou em <planeta> (de <posição> | N s no espaço | voo/piloto/hiper | jogadores online)`, para achar a causa no servidor dedicado.

## 2.7.5 — Sem travar no espaço + teste com dois jogadores de verdade

- A proteção da 2.7.4 podia travar o jogador: se o jogo dele continuava dizendo que ele estava dentro da Terra, o servidor puxava de volta sem parar (o log enchia de avisos). Agora ela recusa no máximo 3 vezes seguidas; depois deixa o pouso normal acontecer.
- Teste novo com dois jogos de verdade conectados (LAN): `-Pscene=mph` num jogo e `-Pscene=mpj -Pmp=1 -Pnome=Amigo -Pdir=run2` no outro. Os dois subiram da Terra e de Odym e ficaram no espaço (o bug não apareceu sem latência).

## 2.7.6 — Juntos no hiperespaço: sem bolha, com o traje, e saída fora do tubo

- Dentro do túnel do hiperespaço não aparece mais a cúpula do piloto automático: quem voa junto fica lado a lado no buraco de minhoca.
- Os companheiros no túnel aparecem com o traje, o anel e a aura da Tropa (o servidor manda o id do corpo de verdade de cada um no pacote `Juntos`).
- Quem sai enquanto outro do grupo continua sai 16 blocos para o lado, fora do tubo de energia, e por 10 s não entra de novo só por encostar num rastro. Teste: `-Pscene=hiperjuntos`.

## 2.7.7 — Gênese revelado para quem já está na etapa dele

- Gênese só aparecia (no mapa, no céu, no piloto automático e no pouso) quando a missão da fusão contava os 14 anéis. Quem chegou a "Ir para Gênese" sem essa contagem ficava sem conseguir entrar. Agora, quem concluiu `main_genese_1` ou está em `main_genese_2/3/4` tem o planeta revelado automaticamente (o servidor confere a cada segundo).

## 2.7.8 — Voltar a entrar na Terra voando

- A proteção da 2.7.4 recusava qualquer entrada num planeta com um pulo de mais de 150 blocos num tick, e quem chegava voando rápido (o embalo da hiperpropulsão, ou dois pacotes de movimento juntos no servidor) não conseguia mais entrar na Terra, só pela Porta. Agora ela só recusa quando o ponto novo é o mesmo x/z de onde o jogador estava no mundo anterior (a posição velha de verdade). Teste `-Pscene=rapido`: o pulo grande para dentro da Terra pousa.

## 2.7.9 — Proteção de pouso retirada (a pedido do dono)

- Saiu a proteção das 2.7.4–2.7.8 (último ponto bom / posição velha). O pouso voltou a ser como na 2.7.3. Ficou só o registro de cada pouso no log (`Lanterna: <nome> pousou em ...`), para entender o bug de voltar para a Terra no servidor.

## 2.8.0 — Comandos de espera dos Arautos (operador)
- `/lantern arauto resetar [jogador]`: zera na hora todas as esperas do Arauto (Alt+X, Alt+C, forma de energia, Forma Verdadeira e os poderes dela, Sentir, Possessão, Devorar planetas).
- `/lantern arauto semespera [jogador]`: liga/desliga o modo sem espera. Ligado, as esperas ficam sempre zeradas (a duração das formas não muda). Fica salvo no jogador até desligar.

## 2.8.1 — Liberar o Devorar planetas por comando (operador)
- `/lantern arauto devorar [jogador]`: liga/desliga. Liberado, qualquer Arauto do Parallax na Forma Verdadeira (Alt+T) devora planetas com Alt+Z, sem precisar da fusão nem do domínio. Fica salvo no jogador até desligar.

## 2.9.0 — 27 trajes novos no estilo dos quadrinhos
- Três trajes novos por Tropa (as 9 cores), na Personalização do anel (aba Visual), gerados por `tools/gerar_trajes_quadrinhos.py`:
  - **c, clássico**: peito e ombros na cor, laterais pretas, luvas e botas na cor, emblema num círculo claro, máscara dominó;
  - **d, couraça**: armadura escura em placas, linhas de energia acesas, emblema aceso, visor;
  - **e, de campo**: túnica com faixas cruzadas, cinto largo, braçadeiras, botas altas, máscara com pontas e um detalhe de cada Tropa (ombros da Guarda de Honra, costelas do Medo, veias da Fúria, aros dourados da Avareza, asas da Esperança, marcas tribais, cristal do Amor, costelas de osso, raios da Vida).
- Detalhes: luz de cima, volume do peito, abdômen, escápulas, ombros, cotovelos e joelhos, trama de tecido, costuras e frisos nas emendas, dedos da luva, solado e dobras da bota.
- São pintados na skin (sem peças 3D) e não viram itens de armadura.

## 2.9.1 — Sem itens de armadura de uniforme
- As peças de uniforme e traje saíram do menu criativo e da troca com os Veltari. Quem tiver alguma (inventário, armadura, segunda mão, baú do Ender) perde a peça; o uniforme agora é só o do anel.
- Os itens continuam registrados por dentro: o anel usa para desenhar o uniforme e o Dario veste o traje dele (sem deixar cair).

## 2.9.2 — Tradutor na ligação do comunicador (F4); trajes da 2.9.0 removidos
- Os 27 trajes "estilo dos quadrinhos" da 2.9.0 saíram (o dono não gostou). Quem estava com um volta ao uniforme padrão.
- Com o Tradutor 1.4.0: o que cada um fala numa ligação do F4 aparece em cima do holograma dele, já traduzido, de qualquer distância (até 3 falas, somem em 7 s). O holograma ficou um pouco menor (primeira pessoa 0,24; terceira 0,55).
- Servidor: `Ligacoes.parceiros(UUID)`; jogo: `Holograma.legenda(UUID, texto, cor)` (o Tradutor chama por reflexão).

## 2.9.3 — Entidades só a partir da saga do Parallax
- Só quem terminou a saga do Necron (herói ou corrompido) consegue tomar uma entidade. Antes disso, na prisão da Fonte a entidade responde que ainda não é a hora: sem confiança, força, libertar ou romper, e as missões que já estavam em andamento não terminam na libertação. O bebê errante também não pode ser pego.
- Vale no mundo sozinho e no servidor. Quem já era Arauto continua. O comando de operador `/lantern arauto definir` continua funcionando.

## 2.9.4 — Baú do Anel
- Alt+E abre o Baú do Anel (precisa estar com um anel). É pessoal: fica no jogador, não some ao morrer nem ao trocar de anel.
- 5 páginas de 54 espaços (5 baús duplos, 270 no total). Começa com 1 fileira; ganha 1 fileira a cada 12,5 níveis (até o 250, 20 fileiras) e até 9 fileiras pela afinidade do anel (0 a 5). Espaços trancados ficam escuros e não aceitam itens.

## 2.9.5 — Porta para o grupo, formas de longe
- Porta Estelar: setas ▲▼ escolhem quantos jogadores passam junto (0 a 10, sem contar quem abre). A porta fica aberta até esse número passar ou 30 segundos; quem entra nela chega ao lado de quem abriu.
- Transformado no espaço, o jogador não aparece mais de longe como a luz de jogador comum com rastro (só a criatura e o brilho na cor dela).
- Forma Cósmica: aparece inteira mesmo de quem está longe demais para o jogo carregar; quem chega perto não fica mais dentro dela (ela é empurrada para trás, inteira na frente da câmera).

## 2.9.6 — A Árvore das Emoções, o nome do Parallax, a Tropa da Morte
- Missão "A Árvore das Emoções" depois do Nulo: explica despertar os aspectos com as insígnias dos lendários e subir até o nível 6 com Fragmentos Lendários (lendários: 3 ao vencer, 1 por duelo; chefes dos mundos das Tropas: 2). Conta quantos aspectos já estão no 6. Quem já tinha vencido o Nulo recebe a missão.
- Insígnia de Malachar Dusk: só troféu. As outras insígnias dizem que servem para a Árvore.
- Quando um jogador vira o Parallax (Libertação, ou quem escolheu Dominar Tudo), a linha do herói chama o Arauto do Parallax pelo nome dele em vez de Dario (Porto Celeste antes da queda continua com o Dario). Volta ao Dario se ele escolher a Redenção.
- Corrompidos (Tropa da Morte e quem terminou a saga do Necron corrompido) não recebem "O Chamado de Oa".
- Tropa da Morte: a Porta Estelar já vem liberada; as técnicas dos Capitães de Oa ficam bloqueadas.

## 2.10.0 — Menu da guilda, ranking, baú compartilhado
- Alt+U (ou /guild menu) abre o menu da guilda. Membros: online há quanto tempo e o planeta atual (no hiperespaço: "indefinido"; no espaço: "espaço"), ou visto há quanto tempo. Baú da guilda: 54 espaços compartilhados por todos os membros.
- Ranking (aba ou /guild ranking, para todos): pontos de poder de cada guilda e quantos membros estão online. Pontos: planeta conquistado 50 mil; Conversor de Luz 15 mil, Gerador Emocional 40 mil e Mineradora 30 mil nos planetas da guilda; cada tropa de defesa ou de ataque 2 mil. As máquinas ficam registradas no mundo (contam mesmo longe de todos).
- Tropas de ataque: 15 por planeta conquistado (configuração max_ataque_planeta). Na invasão vão todas as guardadas.
- Mapa estelar: os planetas da sua guilda aparecem sempre.

## 2.10.1: Localizador de Bandeira e Rede de Luz

- **Localizador de Bandeira** (receita: redstone em cima; ferro, bússola, ferro; ferro, painel de vidro, ferro). Clique direito num planeta conquistado (por guilda ou Tropa): por 60 s aparece um feixe na cor do dono no lugar da bandeira e uma seta no alto da tela com a distância. Espera de 5 s.
- **Roteador de Luz**: encoste nas baterias ou geradores. Guarda até 4M FE (entra até 1M FE/t) e deixa a energia para os Receptores da mesma rede, em qualquer dimensão.
- **Receptor de Luz**: puxa dos Roteadores da rede e solta até 1M FE/t nas máquinas encostadas nele.
- **Baú Interligado**: clique abre os 27 espaços; agachado + clique abre a configuração. Papel Central (recebe) ou Ponto (manda tudo para o Central). Uma rede tem um só Central; os Pontos não conversam entre si. Aceita cabos (Mekanism etc.).
- As redes têm nome e são da guilda do dono (ou do jogador sem guilda). Só a guilda mexe nos blocos.
- Os três têm a opção "Manter chunk carregado": o chunk fica ativo sem ninguém por perto.

## 2.11.0: menus no estilo Cidadela de Oa

- Todas as telas do mod ganham o fundo animado: nebulosa na cor da Tropa do jogador se movendo, o símbolo da Tropa girando devagar e estrelas piscando.
- Os painéis viram vidro escuro com borda clara fina; os botões comuns das telas do mod viram botões de vidro que acendem na cor da Tropa.
- Mapa estelar (J) limpo: ocupa a tela toda, planetas em 3D girando com brilho de atmosfera, nomes só nos planetas grandes, das Tropas, no escolhido ou sob o mouse. A lista saiu: a busca mostra os resultados embaixo da caixa, os filtros ficam no botão "Filtros" e o planeta escolhido abre um painel com nome, tipo, distância, viagem e o botão de voar.

## 2.11.1: variações do estilo Cidadela de Oa

- Cada grupo de telas tem um elemento próprio atrás do vidro: anel (aba do anel, perfil, Baú do Anel: símbolo grande respirando), planeta (guilda, Porta Estelar, quadro, comunicador: um planeta enorme nascendo no canto), órbitas (Entidades, Emoções, Árvore, Desafios), aurora (Guia, Diário), forja (Oficina, símbolo da guilda, técnicas, Rede de Luz: grade de construto e faíscas) e Bateria (Juramento: a luz pulsando embaixo).
- O Baú do Anel trocou a textura de baú pelo painel de vidro.

## 2.12.0 — A bolha de construto ao morrer
- Ao morrer (sem keepInventory), todos os itens que cairiam ficam numa bolha de construto na cor da Tropa, com os itens girando dentro.
- A bolha não some nem desaparece com o tempo, não leva dano e não cai no vazio.
- Só o dono abre (encostando ou clicando), ou quem estiver carregando o anel dele.
- Se o anel estava fraco demais para voltar (menos de 50%), ele fica girando do lado de fora da bolha: qualquer um pode pegá-lo e, com ele, abrir a bolha.

## 2.12.1 — Guia atualizado e JEI limpo
- Guia (F9): no capítulo "O Anel e a Bateria", páginas novas do Baú do Anel (Alt+E) e da bolha ao morrer.
- Guia (F9): capítulo novo "Guildas e Logística": menu da guilda (Alt+U), pontos de poder e ranking, baú da guilda e tropas de ataque, Localizador de Bandeira, Rede de Luz (Roteador e Receptor) e Baú Interligado, com receitas.
- JEI: as peças de uniforme e traje (que só existem por dentro, para o anel desenhar o uniforme) não aparecem mais na lista.

## 2.13.0 — Níveis da base, redes com senha, antenas em cabo

- **Níveis da base da guilda (1 a 5):** clique direito na bandeira mostra os requisitos (tropas de defesa e ataque no máximo + essência da Tropa do líder: 2 Núcleos, 2 Corações, 1 maciço, 3 maciços) e o contorno da área nova. Segundo clique em até 10 s melhora.
  - Tamanhos 41/49/57/65/73; guardas 0/2/4/6/8 (matam monstros, no máximo 20 blocos além da muralha); torres a partir do nível 3, muralha alta a partir do 4.
  - Minerador mais rápido e com mais anéis por ciclo; General treina mais rápido; mais vagas de defesa (+5) e ataque (+3) por nível.
  - Proteção (modelo A): qualquer bloco do jogador (com conteúdo ou não natural) na área nova bloqueia a melhoria e fica marcado em vermelho. Baús dentro das cabanas nunca são tocados.
  - Os NPCs da base ficam presos a ela.
  - Correção: os NPCs da base não nasciam em mundos com a Bateria da Tropa quebrada (Dominar Tudo); agora recebem a marca de guilda antes de nascer.
- **Roteador e Receptor de Luz** em forma de cabo (Roteador maior), com braço até cada bloco de energia ou antena encostado.
- **Redes do servidor com senha** para Roteador, Receptor e Baú Interligado: criar, conectar, desligar, apagar (só o dono). Rede sem senha é aberta.
- **Baú Interligado** com modelo e textura novos (metal escuro, energia violeta, runa no tampo).

## 2.13.1 — Comando de nível

- `/lantern nivel definir <jogador> <nível>` põe o jogador exatamente naquele nível (sobe ou desce).
- `/lantern nivel remover <jogador> <quantos>` tira níveis (mínimo 1). Só operador. Vida e defesa extras são recalculadas.

## 2.13.2 — Comandos em inglês

- `/lantern arauto ...` → `/lantern herald ...` (`reset`, `nocooldown`, `devour`, `path`, `imprison`, `set`, `remove`, `size`). Entidades e modos em inglês (green…violet; trust, force, full); os nomes antigos em português ainda são aceitos como valor.
- `/lantern nivel definir|remover` → `/lantern level set|remove`.
- `/lantern hiper sair` → `/lantern hyper exit`; `/lantern seguir` → `/lantern follow`; `/lantern saga pular` → `/lantern saga skip`; `/lantern parallax escolher redencao|dominar` → `/lantern parallax choose redemption|dominate`.
- `/lantern entity <name> <size> skin|energy`. Nomes dos argumentos em inglês. Textos clicáveis e guia atualizados.

## 2.13.3 — Bônus da guilda

- Pelos pontos de poder da guilda: fração = raiz(pontos / 10 milhões), no máximo 1.
- Líder: até +50 corações, +20% de dano causado, +20% de defesa (redução do dano recebido). Membros: 60% disso.
- Revisto a cada 2 s (sair da guilda tira o bônus); o poder de cada guilda é recalculado a cada 30 s. Aviso no chat quando muda; linha "Bônus" na aba Membros do menu; página nova no guia.

## 2.13.4 — Compactação de 4 em 4

- O Compactador Emocional junta de 4 em 4 (era 9): Condensada 4, Cristal 16, Núcleo 64, Coração 256, bloco maciço 1.024 essências (era 59.049).
- Melhoria da base passa a custar: nível 2 = 128, nível 3 = 512, nível 4 = 1.024, nível 5 = 3.072 essências (mesmos itens de antes).

## 2.13.5 — Compactador: escolher onde a prensa para

- Agachado + clique no topo do Compactador troca o ponto de parada: Núcleo, Coração ou bloco maciço (padrão). Clique de mão vazia (e funis por baixo) tiram o que está pronto nesse nível, até 64 por vez.
- Antes só saía o bloco maciço, e não havia como pegar Núcleos e Corações para melhorar a base.
- Página nova no guia: "Essências e o Compactador".

## 2.13.6 — Receptor liga nos cabos de outros mods

- O Receptor de Luz agora expõe energia (só saída, puxada dos Roteadores da rede), então cabos como o Universal Cable do Mekanism se conectam nele. Ele continua empurrando energia para os blocos encostados.

## 2.13.7 — Guildas sem limite de planetas

- A configuração `max_planetas` (padrão 3) virou `limite_planetas` (padrão 0 = sem limite). Como a chave mudou de nome, servidores que já tinham o arquivo passam a usar o novo padrão sozinhos.

## 2.13.8 — Itens proibidos no servidor

- Configuração nova `[servidor] itens_proibidos` (lista, vazia por padrão): ids de item (`mekanism:mekasuit_helmet`) ou mods inteiros (`mekanism:*`). Os itens somem do inventário, da armadura, da segunda mão, do baú do Ender e do cursor de qualquer jogador em até 2 segundos, com aviso no chat.

## 2.13.9 — Correção: o jogo caía ao matar o Carcereiro das ruínas

- O Carcereiro das ruínas (saga do Necron) e o Carcereiro dos Arautos usam a mesma marca, `lanterna_carcereiro`.
  Quando o das ruínas morria, o código dos Arautos tentava ler o nome do planeta ("odym", "zamaron") como código de
  jogador, e o jogo caía (`IllegalArgumentException: Invalid UUID string`).
- Agora o código dos Arautos ignora a marca que não é de um jogador. Os carcereiros que já existem nos mundos
  continuam funcionando, e a missão das ruínas conclui e solta o núcleo normalmente.
- Achado por outro desenvolvedor do servidor, pelos logs de queda.

## 2.13.10 — Versões diferentes agora são avisadas na entrada

- A versão da conexão do mod estava parada em "31" desde a 1.0.3. Um jogo e um servidor com versões diferentes do
  New Lanterns se conectavam, mas não entendiam as mensagens um do outro: o jogador ficava carregando e caía
  ("Disconnected" ou "Timed out" no servidor).
- Agora a versão da conexão é a própria versão do mod. Com versões diferentes, a entrada é recusada na hora, com a
  mensagem de canal incompatível mostrando a versão do jogo e a do servidor.

## 2.14.0: o menu da Mineradora

- Clique de mão vazia na Mineradora Planetária abre um menu no estilo Cidadela de Oa: energia, próxima leva, integridade, os 9 espaços do que ela juntou e o botão **Coletar tudo**.
- À direita, uma grade com busca escolhe **o que farmar**: Essência de Poder (padrão), minérios e materiais do Minecraft (carvão, ferro, cobre, ouro, redstone, lápis, quartzo, ametista, esmeralda, diamante, detrito ancestral...), os coletáveis do mod (Fúria Bruta, Âmbar da Posse, Fragmento de Pavor, Jade Estelar, Pérola do Amanhã, Lágrima Índigo, Cristal Devoto, Obsidiana do Fim, Fragmento Estelar, Liga Alienígena, Cristal Bruto, Erva Taleun, Jade Viva) e minérios e gemas de outros mods (tags `forge:raw_materials` e `forge:gems`). Não depende do planeta.
- Itens raros rendem menos por leva (diamante 1/3, detrito ancestral 1/5, coletáveis épicos 15%). Drops de chefe não entram na lista.
- Só a guilda dona do planeta (ou um operador) muda a escolha. O subproduto aleatório de minérios continua só no modo Essência.

## 2.14.1: falas da saga sem texto

- Ganharam fala: Dario como Arauto do Parallax, o eco do Parallax, a memória do Dario, Toran e os Guardiões na batalha de Oa, a Guardiã Orvela, os Guardiões e os atores da Queda do Medo, a bênção do Chamado da Fonte (7 Tropas) e a volta da Prova final (8 Tropas).
- A tela de conversa nunca mais mostra o código da fala: sem texto, ela usa a fala comum da raça (e anota no log "Fala sem texto").
