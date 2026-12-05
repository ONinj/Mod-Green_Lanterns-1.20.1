# New Lanterns 1.0.3

A Saga do Necron agora anda junta no multiplayer. Abre os mundos da 1.0, 1.0.1 e 1.0.2 sem perder progresso.

## 👥 Saga do Necron compartilhada

### 🎬 A cena começa para todos
- Quando o primeiro jogador do mundo domina o Anel da Vida e ele se parte, **todos os jogadores online assistem à cena juntos** (só assistindo: o anel de quem ainda não dominou a Vida não muda).
- Quem entrar no mundo depois vê a cena uma vez, ao entrar.

### 💍 Quem ainda está com o Anel da Vida
- Quem ainda não tinha dominado o Anel da Vida continua com ele e precisa terminar.
- Quando terminar, **não aparece cena nem aviso para ninguém**: o anel se divide em silêncio e a pessoa ganha o **segundo anel**, como os outros.

### 📜 Missões globais
- Todas as missões da saga são as mesmas para todos: a missão que um recebe, todos recebem.
- O que se faz no mundo conta para todos: conversas, inimigos derrotados, fendas, âncoras, cercos, resgates e batalhas. Se um conclui, a parte contada fica feita para os outros.
- Continua sendo de cada um: **ir até um lugar** (se a missão manda ir a um planeta, cada um tem que ir até lá), usar os dois anéis, a cratera e o encontro com o Necron, e a sombra.
- Quem estava fora do jogo alcança o grupo quando entrar.
- **Só participa quem já chegou na saga do Necron** (dividiu o Anel da Vida). Quem está começando ou ainda está na primeira saga não recebe missões nem recompensas do Necron: segue a saga dele normalmente. Quando dividir o Anel da Vida, entra no grupo na missão em que os outros estão.

### ⚖️ Final corrompido em paralelo
- A saga tem dois lados: **heróis** compartilham a saga entre os heróis, e quem aceitou a Morte (**corrompidos**) compartilha a saga entre os corrompidos.
- As missões de um lado não passam para o outro.

## ✨ Banho de luz na Bateria Central
- O banho (e a sobrecarga) não pinta mais o corpo com uma cor chapada: agora o jogador fica **envolto na energia da sua Tropa**, com a skin e o uniforme aparecendo por baixo e a energia correndo pelo corpo. Vale para todas as Tropas.
- Com dois anéis, o efeito é mais fraco.
- **A aura de chama agora anda com o corpo:** voando deitado, ela deita junto.
- **Física de vento:** voando, a chama estica para trás e tremula na ponta; quando você para de repente, ela passa do ponto, balança e volta a subir. Parado, ela balança de leve.

## 🌀 Hiperespaço: túnel de verdade
- O salto do piloto automático no espaço agora abre um **buraco de minhoca de verdade, em volta de você, no mundo** (antes era só uma animação na tela).
- Por dentro é tudo **preto, fechado, com estrelas passando** em riscos e pontinhos de luz (estilo Star Wars), junto com os riscos em espiral e os anéis da cor da sua Tropa, e a luz no fim do túnel. Não dá mais para ver os planetas congelados lá fora.
- Aperte **F5**: você vê o seu personagem voando, deitado, dentro do túnel.
- Os outros jogadores continuam vendo só o **rastro gigante** de luz, como antes.
- No túnel, o corpo fica **apontado para o fim do túnel**: a câmera fica livre para olhar em volta (em primeira pessoa e no F5), sem mudar o rumo.
- A câmera em primeira pessoa não fica mais torta dentro do túnel.

## 🚀 Hiperespaço da nave
- Pilotando a sua nave no espaço, abra o **mapa** (o mesmo botão do anel), escolha o destino e clique em **Saltar para o hiperespaço**.
- O salto é **da nave**, não do jogador: todo mundo que está nela vai junto e sai perto do destino.
- O piloto aperta **S** para sair do hiperespaço antes da hora.
- Na chegada não tem mais aquela "piscada" de voltar para o ponto de partida.
- Dentro da nave, o **J** abre o mapa da nave. Fora da nave e sem anel, o J não abre nada.
- Dentro da nave você vê o túnel (até pelo vidro da cabine); quem está de fora vê só o rastro de luz.
- Durante o salto a nave não leva dano e fica apontada para o fim do túnel.
- Perto demais do destino (menos de uns 2 mil blocos) não dá para saltar: voe até lá.

## 🏆 Hall dos Heróis (prêmio da Corrida da Última Luz)
- Na entrada sul da praça da **Bateria Central** de cada Tropa, um arco com a placa **Hall dos Heróis** e duas estátuas, uma de cada lado da avenida.
- **Oeste: a Sombra.** Uma estátua toda preta, sem rosto, de cabeça baixa, soltando fumaça escura. A placa diz só "???". A lenda conta de alguém sem nome que selou a Morte em Ryut, antes de existirem as Tropas.
- **Leste: PizzaMan, The Newest Light.** A lenda conta como o entregador mais rápido da Vila Aurora ganhou o anel na noite em que a Terra escureceu.
- **Clique numa estátua** para ler a lenda em forma de livro.
- **A revelação:** quando o Primeiro Lanterna for revelado na história, a estátua do Shadow mostra quem ele é: placa "Shadow / The Strongest Light", pose com o punho do anel à frente e a lenda completa. Por enquanto isso é ativado com o comando `/lantern hall reveal` (e `/lantern hall hide` desfaz).

## 🐞 Correção
- Corrigido o crash ao abrir o jogo ("MixinTransformerError ... DevAutoTest") da primeira versão de teste da 1.0.3.

## 🧪 Testado
- Teste automático com 3 jogadores (um que começa, um amigo, um atrasado com o Anel da Vida e um novato na primeira saga): cena para todos, missões e progresso compartilhados, chaves pessoais separadas, divisão silenciosa com segundo anel e separação dos lados herói/corrompido, e o novato não recebeu nada do Necron.
- Teste no jogo do Hall dos Heróis em Oa: arco, pedestais e as duas estátuas montados, clique abrindo o livro da lenda e a revelação trocando a estátua e a placa do Shadow.
