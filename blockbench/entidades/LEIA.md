# Modelos das sete entidades (GeckoLib / Blockbench)

Rascunho em aprovação: ainda não são usados pelo mod.

Cada entidade tem quatro arquivos:

- `entidade_X.geo.json`: o modelo, feito de milhares de cubos de 1,25 pixel, com os ossos.
- `entidade_X.animation.json`: `misc.idle`, `move.fly` e `attack.strike`.
- `entidade_X.png`: a paleta de cores (cada cubo pinta um ponto dela).
- `entidade_X_glowmask.png`: só os pontos que brilham (olhos, boca, núcleo, pontas), para o `AutoGlowingGeoLayer`.

## Abrir no Blockbench

1. Instale o plugin **GeckoLib Models & Animations** (File → Plugins).
2. File → Open Model e escolha o `.geo.json`.
3. Na aba de texturas, arraste o `entidade_X.png`.
4. Na aba Animate, importe o `.animation.json`.

## Gerar de novo

Os arquivos saem de `tools/entidades_voxel/`: `formas.js` tem o corpo de cada entidade e
`gerar.js` transforma em cubos. Para gerar com cubos de outro tamanho (em pixels):

```bash
node tools/entidades_voxel/gerar.js blockbench/entidades 1.25
```

Gerar de novo apaga os retoques feitos à mão no Blockbench.
