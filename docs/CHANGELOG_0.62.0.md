# Lanterna 0.62.0

## 🇧🇷 Português

### A saga do Necron completa
- A saga inteira está liberada. Quem testou as versões de teste continua de onde parou.
- O Necron ganhou esqueleto e animações novas: anda dando passos, golpeia com o corpo, a foice vira bengala e, parado, ele se alimenta de uma caveira.

### Emoções instáveis (dá para desligar na config: `instabilidade_emocional`)
- Depois que o Anel da Vida se parte, a emoção do anel se acumula em combate. No limite, você tem 10 s para recitar o juramento da Tropa:
  - conseguiu: +1 de maestria;
  - falhou: frenesi (mais força e velocidade, constructos mais fortes, mas fome) e depois cansaço.
- Só acontece depois de 10 minutos sem ser atacado (nunca no meio da luta), com 20 a 30 minutos entre os episódios.
- Com maestria 10, o frenesi sai quando você quiser (Alt+G).
- Banho na Bateria Central (dá para desligar na config: `imersao_bateria`): perto da Bateria da sua Tropa, os constructos ficam mais fortes para sempre, em 4 níveis (5, 15, 40 e 80 min). O corpo fica todo da cor da Tropa, com uma aura em chama em volta.

### As Fontes (a dimensão dentro de cada Bateria)
- Refeitas no estilo de cada emoção, só com o essencial: a arena com o Altar dos Desafios, a ilha do chefe e a prisão.
- **Mundos antigos:** a Fonte é refeita sozinha ao entrar; a Forja e o Salão do Conselho deixam de existir.
- **A prisão:** a entidade da Tropa (Íon, Parallax, Açougueiro, Ofidiano, Adara, Prosélito, Predador) está presa num caixão gigante amarrado por correntes de energia. Clique direito nas correntes: ela aparece em luz e fala com você.
- **O selo:** as correntes enfraquecem com o tempo. O laser do anel daquela Tropa reforça e dá Essência. Com dois anéis, o laser enfraquece o selo; depois de 3 avisos, a Bateria te expulsa por 10 minutos.
- **Desafios das Memórias:** enfrente o Eco de 4 Lanternas lendários de cada Tropa.
- **Corrida de voo:** 13 anéis de luz, com medalhas e recorde da Fonte.
- **Fragmentos de emoção** e **3 tarefas do dia**.

### Voo e espaço
- Voo no espaço direto: vai para onde você olha, sem deslizar.
- Hiperpropulsão: **dois toques no Ctrl** (o segundo segurando). Um Ctrl só é o impulso normal.
- **Piloto automático com hiperespaço:** ele salta pelo túnel de estrelas direto até perto do destino, atravessando o que estiver no caminho (S cancela). Quem está de fora vê um rastro de luz gigante.

### Oficina de Construtos mais fácil
- Ferramentas Bloco, Forma, Pintar e Apagar.
- Formas prontas (cubo, bola, cilindro, cone) com prévia antes de colocar.
- Esquerdo coloca e direito apaga. Arrastar com o direito (ou no vazio) gira a vista.
- Visual em blocos por padrão; "Arredondar" liga o liso. Os construtos já salvos não mudam.

### Correções
- O escudo do botão direito só sai mirando o vazio.
- Missão "Duas Luzes" destravada; cena do segundo anel refeita.
- Os Lanternas Negros do Necron atacam o jogador.
- A própria aura não tapa mais a câmera em primeira pessoa.
- Constructos e laser não somem mais na frente da prisão.
- Tela do Altar dos Desafios cabe com a interface grande.
- Skrell'Vath: encarar conta olhando para o rosto (antes, às vezes só contava mirando a barriga).

### Comandos (operador)
- `/lantern entity <nome|all|clear> [tamanho]`: mostra as entidades em luz. Nomes: ion, parallax, butcher, ophidian, adara, proselyte, predator.
- `/lantern rebuild`: refaz as construções de onde você estiver.

### Experimental
- As atividades próprias de cada Tropa na Fonte estão desligadas. Para testar, ligue `atividades_tropa` na config.

## 🇺🇸 English

### The full Necron saga
- The whole saga is unlocked. If you played the test builds, you continue where you stopped.
- The Necron has a new skeleton and new animations: real steps, full-body strikes, the scythe held like a cane, and he feeds on a skull while standing still.

### Unstable emotions (can be turned off in the config: `instabilidade_emocional`)
- After the Ring of Life breaks, the ring's emotion builds up in combat. At the limit, you have 10 s to recite your Corps' oath:
  - success: +1 mastery;
  - failure: a frenzy (more strength and speed, stronger constructs, but hunger), then exhaustion.
- It only happens after 10 minutes without being attacked (never mid-fight), with 20 to 30 minutes between episodes.
- At mastery 10, you can trigger the frenzy whenever you want (Alt+G).
- Central Battery bath (can be turned off in the config: `imersao_bateria`): near your Corps' Battery, your constructs grow permanently stronger in 4 tiers (5, 15, 40 and 80 min). Your body turns fully into your Corps' color, with a flame-shaped aura around it.

### The Sources (the dimension inside each Battery)
- Rebuilt in the style of each emotion, with only the essentials: the arena with the Challenge Altar, the boss island and the prison.
- **Existing worlds:** the Source is rebuilt automatically when you enter; the Forge and the Council Hall are gone.
- **The prison:** the Corps' entity (Ion, Parallax, the Butcher, Ophidian, Adara, the Proselyte, the Predator) is locked in a giant coffin bound by energy chains. Right-click the chains: it appears as light and talks to you.
- **The seal:** the chains weaken over time. That Corps' ring laser reinforces them and gives Essence. With two rings, the laser weakens the seal; after 3 warnings, the Battery throws you out for 10 minutes.
- **Memory Challenges:** fight the Echo of 4 legendary Lanterns of each Corps.
- **Flight race:** 13 rings of light, with medals and a Source record.
- **Emotion fragments** and **3 daily tasks**.

### Flight and space
- Direct space flight: you go where you look, without sliding.
- Hyperdrive: **double-tap Ctrl** (hold on the second tap). A single Ctrl is the normal boost.
- **Autopilot with hyperspace:** it jumps through the star tunnel straight to near the destination, passing through anything in the way (S cancels). Other players see a giant light trail.

### Easier Construct Workshop
- Tools: Block, Shape, Paint and Erase.
- Ready-made shapes (cube, ball, cylinder, cone) with a preview before placing.
- Left click places, right click erases. Drag with the right button (or on empty space) to rotate the view.
- Block look by default; "Round off" turns on the smooth look. Constructs you already saved stay the same.

### Fixes
- The right-click shield only comes up when aiming at empty air.
- The "Two Lights" quest is unblocked; the second-ring scene was redone.
- The Necron's Black Lanterns now attack the player.
- Your own aura no longer covers the first-person camera.
- Constructs and the laser no longer disappear in front of the prison.
- The Challenge Altar screen fits with a large GUI scale.
- Skrell'Vath: staring now counts when looking at the face (before, it sometimes only counted when aiming at the belly).

### Commands (operator)
- `/lantern entity <name|all|clear> [size]`: shows the entities as light. Names: ion, parallax, butcher, ophidian, adara, proselyte, predator.
- `/lantern rebuild`: rebuilds the structures wherever you are.

### Experimental
- Each Corps' own activity in the Source is turned off. To try it, turn on `atividades_tropa` in the config.
