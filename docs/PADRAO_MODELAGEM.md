# Padrão de modelagem do New Lanterns (Blockbench + GeckoLib)

> **Rascunho**: ainda em aprovação. O verificador `tools/checar_modelos.py` e os moldes em `blockbench_templates/padrao/` ainda não existem.

Este é o padrão para todo modelo 3D novo do mod: criaturas, chefes, Formas Verdadeiras, naves, blocos e trajes.
Ele foi tirado dos 135 modelos que já existem e funcionam, para que tudo pareça do mesmo jogo.

Para conferir um modelo contra o padrão:

```bash
python3 tools/checar_modelos.py            # todos os modelos
python3 tools/checar_modelos.py vorgath    # só os que têm "vorgath" no nome
```

---

## 1. Ferramentas

| O quê | Versão |
|---|---|
| Blockbench | 4.10 ou mais nova |
| Plugin do Blockbench | **GeckoLib Animation Utils** (em File → Plugins) |
| GeckoLib no mod | 4.8.4 (já está no `build.gradle`) |
| Formato do projeto | **GeckoLib Animated Model** → tipo **Entity**, **Block**, **Item** ou **Armor** |

- Salve sempre o `.bbmodel` junto, para poder editar depois. O jogo usa só o que é exportado.
- **Exportar:** File → Export → **Export GeckoLib Model** (gera o `.geo.json`) e, na aba Animate, **Export Animations** (gera o `.animation.json`).

## 2. Onde cada arquivo fica

Tudo com o **mesmo nome**, em letras minúsculas, sem acento e com `_` no lugar de espaço:

| Arquivo | Pasta (dentro de `src/main/resources/assets/lanterna/`) |
|---|---|
| Modelo | `geo/<tipo>/<nome>.geo.json` |
| Animações | `animations/<tipo>/<nome>.animation.json` |
| Textura | `textures/<tipo>/<nome>.png` |
| Brilho | `textures/<tipo>/<nome>_glowmask.png` |

`<tipo>` é `entity`, `block` ou `item` (trajes ficam em `item/armor`).

## 3. Escala e tamanho

- **1 unidade do Blockbench = 1 pixel = 1/16 de bloco.** Um humano tem **32 de altura** (2 blocos).
- O personagem olha para o **norte** (o lado com Z menor), com os pés em **Y = 0** e o centro em **X = 0, Z = 0**.

| Classe | Altura | Exemplos | Textura | Cubos (máximo) |
|---|---|---|---|---|
| Pequeno | até 24 | broto, Ghallos | 128 ou 256 | 100 |
| Humanoide | 24 a 48 | espécies, Lanternas, Guardiões | 256 | 150 |
| Grande | 48 a 96 | chefes, Vorgath, Serpente Escarlate | 512 | 300 |
| Colossal | acima de 96 | Arcanjo, naves, Formas Verdadeiras | 512 ou 1024 | 400 |

- Acima de **800 cubos** o modelo é recusado: pesa no FPS (foi o que travou a Dimensão das Entidades).
- **1024 de textura** só para chefe principal, nave grande, Bateria Central e Forma Verdadeira.
- **Hitbox:** a caixa de colisão no código tem que cobrir o corpo do modelo, com o meio no peito. Anote no `.bbmodel` (num cubo `ref_hitbox`, apagado antes de exportar) a largura e a altura que a criatura deve ter.

## 4. Textura

- **Densidade padrão: 2 pixels de textura para cada pixel do modelo** (é a que 66 dos 82 modelos de criatura já usam).
  No Blockbench: ao criar a textura, use "Pixel density" = 2 e UV **por face** (não "Box UV").
- **Rosto, mãos, emblema e peças de destaque** podem usar **4** de densidade. Nunca abaixo de 2 nem misturado dentro da mesma face.
- **Luz pintada de cima:** topo um pouco mais claro, base um pouco mais escura, contorno escuro de 1 pixel onde as peças se encontram.
- **Paleta:** base escura e fosca + uma cor forte de destaque. Para a **cor da Tropa**, pinte a peça em **branco ou cinza**: o jogo tinge na cor certa.
- **Nada de partícula do Minecraft no lugar de detalhe:** energia, olhos, runas e núcleos são cubos com brilho (item 5).

## 5. Brilho (energia, olhos, construtos)

- Faça um segundo PNG, `<nome>_glowmask.png`, **do mesmo tamanho** da textura.
- Tudo que for transparente nele fica normal; o que tiver cor **brilha no escuro** com essa cor.
- Use para: olhos, anel, emblema, linhas de energia, cristais, chamas e motores de nave.
- Peças de energia pura (construto, aura) usam a cor da Tropa a **70 a 85 % de opacidade**, com a borda mais clara que o miolo.

## 6. Esqueleto (ossos)

Nomes **em inglês, minúsculos, com `_r` e `_l`** para direita e esquerda (direita do personagem). Os modelos atuais e as animações usam estes nomes:

```
root                    (no chão, em 0,0,0: move o modelo inteiro)
└─ body                 (quadril/tronco; pivô na cintura, Y ≈ 12 no humano)
   ├─ head              (pivô no pescoço; o jogo vira para onde a criatura olha)
   ├─ arm_r → forearm_r → hand_r → anel, emissor
   ├─ arm_l → forearm_l → hand_l
   ├─ leg_r → shin_r
   ├─ leg_l → shin_l
   └─ capa              (se tiver)
```

- **`emissor`** fica no punho/anel e marca o ponto de onde devem sair o **laser do punho** e os construtos. Todo personagem que usa anel deve ter esse osso.
- Criaturas que não são humanas mantêm `root`, `body` e `head` e nomeiam o resto do mesmo jeito: `wing_r`, `tail_1`…`tail_6`, `leg_fr` (frente direita), `jaw`, `halo`.
- **Peças animadas sozinhas** (cristal girando, capa, tentáculo) são **ossos filhos** com o pivô no ponto de giro.
- Prefixos reservados: `col_` (caixas de colisão de nave, ficam invisíveis), `ref_` (só referência, apagar antes de exportar).
- Os modelos antigos com nomes em português (`cabeca`, `corpo`) continuam funcionando, mas modelos novos seguem esta lista.

## 7. Animações

Nomes no formato `grupo.ação`, iguais aos que o mod já usa:

| Nome | Quando toca | Obrigatória? |
|---|---|---|
| `misc.idle` | parado (loop) | **sim** |
| `move.walk` | andando (loop) | sim, se anda |
| `move.fly` / `move.hover` | voando / parado no ar | sim, se voa |
| `attack.strike` | golpe corpo a corpo | sim, se ataca |
| `attack.beam`, `attack.special` | poderes | se tiver |
| `cast.construct`, `cast.shield` | criar construto / escudo | se tiver |
| `misc.hurt`, `misc.death` | levou dano / morreu | recomendada |
| `misc.phase2` | chefe mudando de fase | chefes |

- Loops em **24 ou 48 ticks** (1,2 ou 2,4 s); golpes entre **8 e 16 ticks**.
- **Voar é deitado, não andar no ar:** em `move.fly` o corpo inclina de 60 a 80° para a frente, braço do anel esticado e pernas juntas.
- Use as curvas **"Ease in-out"** nas transições; nada de movimento linear em membros.
- Toda animação deve mexer **só ossos que existem** no modelo.

## 8. Antes de mandar

1. Apague os cubos `ref_…`.
2. Exporte o `.geo.json`, o `.animation.json`, o `.png` e o `_glowmask.png`.
3. Rode `python3 tools/checar_modelos.py <nome>` e corrija o que aparecer como **ERRO**.
4. Mande os arquivos (e o `.bbmodel`), ou coloque nas pastas do item 2.

Os moldes prontos para começar ficam em `blockbench_templates/padrao/`.
