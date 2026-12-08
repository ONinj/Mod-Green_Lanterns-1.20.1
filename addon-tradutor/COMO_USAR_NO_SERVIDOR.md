# Tradutor do Anel: como colocar no seu servidor

O Tradutor do Anel é um complemento separado do New Lanterns. Você fala no Simple Voice Chat e os outros ouvem a sua voz
normalmente. Ao mesmo tempo aparece um balão em cima da sua cabeça, na cor da sua Tropa, com o que você disse
traduzido para o idioma do jogo de cada um.

## 1. O que instalar

| Onde | Mods |
|---|---|
| **Servidor** | Forge 1.20.1 (47.x), New Lanterns, Simple Voice Chat, **Lanterna - Tradutor do Anel** |
| **Cada jogador** | os mesmos quatro |

- Quem entrar sem o Tradutor consegue jogar normalmente, mas não vê os balões e a fala dele não é traduzida.
- O Simple Voice Chat usa a porta **UDP 24454**. Se o servidor roda no seu PC ou numa máquina sua, libere essa porta
  no roteador (redirecionamento de porta), além da porta normal do Minecraft (TCP 25565).

## 2. Criar a conta do DeepL (grátis)

1. Entre em **https://www.deepl.com/pro-api** e escolha **"DeepL API Free"**.
   - Cuidado: tem que ser o plano **API**. O "DeepL Pro" comum é para usar no site e não serve.
2. Faça o cadastro. O DeepL pede um cartão de crédito só para confirmar que você é uma pessoa de verdade. O plano
   Free **não cobra nada**.
3. Com a conta criada, vá em **Conta → Chaves de API (API Keys)** e copie a chave.
   - Ela parece com `1a2b3c4d-....-....:fx`. O `:fx` no final quer dizer "plano grátis", e o mod percebe isso
     sozinho.

**Quanto dá o plano grátis:** 500 mil letras por mês. Uma frase falada tem umas 40 letras, então dá umas 12 mil
frases por mês traduzidas para um idioma. Frases repetidas ("oi", "vem cá", "cuidado") não gastam de novo,
porque o servidor guarda as últimas 500 traduções.

## 3. Colocar a chave no servidor

1. Ligue o servidor uma vez com o Tradutor instalado e depois desligue.
2. Abra o arquivo **`config/lanterna_tradutor-common.toml`** na pasta do servidor.
3. Cole a chave entre as aspas:
   ```
   chaveDeepL = "1a2b3c4d-....-....:fx"
   ```
4. Ligue o servidor de novo. Pronto.

Outra opção no mesmo arquivo: `alcance = 32` é até quantos blocos de distância os outros veem o seu balão.

**A chave fica SÓ no servidor.** Os jogadores não precisam dela e não conseguem vê-la. Não mande a chave para
ninguém. Se ela vazar, apague no site do DeepL e crie outra.

Sem chave o mod continua funcionando, mas o balão mostra a frase original com a sigla do idioma, por exemplo
`[PT] vem cá`.

## 4. Como os jogadores usam

- **Idioma em que você fala:** aperte **Ç** (no teclado americano é **;**). Aparece "O anel agora entende você em
  português" ou "em inglês". Na primeira vez, o mod usa o idioma do seu jogo.
- **Ligar/desligar o tradutor:** aperte **~** (a tecla ao lado do Ç; no teclado americano é **'**). Desligado, ele
  não ouve a sua voz e esconde os balões e a linha do chat. A voz no Voice Chat continua normal.
- **Idioma em que você lê os balões:** é o idioma do seu Minecraft (Opções → Idioma).
- Fale normalmente no Voice Chat. Quando você para de falar (quase 1 segundo), a frase vai para o servidor e o
  balão aparece.
- **Para conferir a tradução mesmo jogando sozinho:** no chat aparece uma linha que só você vê, com o que o anel
  entendeu e a tradução. Por exemplo: `[PT] vem cá  →  [EN] come here`. Se a tradução falhar, aparece em amarelo o
  motivo, por exemplo "o servidor não tem a chave do DeepL". Dá para desligar essa linha em
  `config/lanterna_tradutor-client.toml` (`mostrarRetorno = false`).
- O balão em cima da cabeça aparece no idioma do jogo de **quem olha**. Então, com o seu jogo em português, você vê
  o seu próprio balão em português. Quem está com o jogo em inglês vê em inglês.

### Para o anel entender melhor
- Use **apertar para falar** no Voice Chat (tecla V → configurações). Na ativação por voz, o começo da frase às vezes
  é cortado.
- Fale frases curtas, com uma pausa no fim.
- Um microfone de headset entende bem melhor que o microfone do notebook ou da webcam.
- Nomes inventados ("Sinestro", "Oa", "Korugar") às vezes saem escritos de outro jeito.
- Quem usou a versão 1.0.0 ou 1.0.1 pode apagar, dentro de `.minecraft/lanterna_tradutor/`, as pastas `natives`, `modelos/pt` e `modelos/en`. Eram do Vosk e não são mais usadas (uns 300 MB).
- A tecla pode ser trocada em Opções → Controles → "Lanterna - Tradutor do Anel".

## 5. Privacidade

- A sua **voz não sai do seu PC** para ser reconhecida. O reconhecimento é feito pelo Whisper, dentro do
  próprio jogo.
- Só o **texto** da frase vai para o servidor, e de lá para o DeepL, que traduz.
- Na primeira vez, o mod copia o arquivo de reconhecimento de voz (190 MB) para a pasta
  `.minecraft/lanterna_tradutor/`. Nada é baixado da internet.
- O Whisper usa o processador do seu PC por um ou dois segundos depois de cada frase. Em PC fraco, o balão pode
  demorar um pouco mais para aparecer.

## 6. Se algo der errado

| O que aparece no log do servidor (`logs/latest.log`) | O que fazer |
|---|---|
| `DeepL respondeu 403 (chave errada ou do plano errado)` | Copie a chave de novo, inteira, com o `:fx` |
| `DeepL respondeu 456 (a cota do mês acabou)` | Espere o mês virar ou passe para o plano pago |
| `não consegui falar com o DeepL` | O servidor está sem internet, ou um firewall bloqueia `api-free.deepl.com` |

Se no jogo aparecer em vermelho **"o reconhecimento de voz não funcionou neste PC"**, mande o `logs/latest.log`
desse jogador.

**Erros de tradução são normais.** O reconhecimento de voz às vezes entende uma palavra errada, principalmente
com barulho ou microfone ruim.

## Se o balão não aparecer

Uns 5 segundos depois de entrar no servidor aparece no chat uma linha assim:

`Tradutor do Anel: ligado · servidor com tradutor · voice chat ok · você fala: PT`

- **DESLIGADO**: aperte ~ (ao lado do Ç).
- **servidor SEM o tradutor**: coloque o mesmo .jar do tradutor na pasta `mods` do servidor.
- **voice chat NÃO achado**: instale o Simple Voice Chat no seu jogo.
- Na primeira vez que você fala, aparece "reconhecimento de voz pronto". Se nunca aparecer, o Voice Chat não está
  mandando a sua voz (confira o microfone nas opções do Voice Chat, tecla V).
