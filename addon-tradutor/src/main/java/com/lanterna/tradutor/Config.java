package com.lanterna.tradutor;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Configurações.
 *  - lanterna_tradutor-common.toml (na pasta config do SERVIDOR): a chave do DeepL e o alcance do balão;
 *  - lanterna_tradutor-client.toml (na pasta config de cada jogador): o idioma da fala.
 */
public final class Config {
    public static final ForgeConfigSpec COMMON_SPEC, CLIENT_SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> CHAVE_DEEPL;
    public static final ForgeConfigSpec.IntValue ALCANCE;
    public static final ForgeConfigSpec.ConfigValue<String> IDIOMA_FALA, IDIOMA_FALA_ANTERIOR, IDIOMA_LEITURA;
    public static final ForgeConfigSpec.BooleanValue ATIVO, MOSTRAR_RETORNO;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CHAVE_DEEPL = b.comment(
                "Chave da API do DeepL (DeepL API Free ou Pro). Só precisa no SERVIDOR. Vazio = sem tradução (o balão mostra o texto original).",
                "DeepL API key (Free or Pro). Only needed on the SERVER. Empty = no translation (the bubble shows the original text).")
                .define("chaveDeepL", "");
        ALCANCE = b.comment("Até quantos blocos de distância os jogadores veem o balão. / How far (blocks) players see the bubble.")
                .defineInRange("alcance", 32, 4, 256);
        COMMON_SPEC = b.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        IDIOMA_FALA = c.comment("Idioma em que você fala: auto (o idioma do jogo) ou um código (pt, en, es, fr, de...); troque na tela do tradutor (tecla ~). / Language you speak: auto or a code; change it on the translator screen.")
                .define("idiomaFala", "auto");
        IDIOMA_FALA_ANTERIOR = c.comment("O idioma de fala anterior (a tecla Ç alterna entre ele e o atual). / Previous speech language (the ; key switches back to it).")
                .define("idiomaFalaAnterior", "en");
        IDIOMA_LEITURA = c.comment("Idioma em que você lê os balões: auto (o idioma do jogo) ou um código (pt, en, es, fr, de...). / Language you read bubbles in: auto (game language) or a code.")
                .define("idiomaLeitura", "auto");
        ATIVO = c.comment("Tradutor ligado (ouve a sua voz e mostra os balões). Liga/desliga no jogo com a tecla ~ (ao lado do Ç). / Translator on (listens to your voice and shows bubbles). Toggle in game with the ' key.").define("ativo", true);
        MOSTRAR_RETORNO = c.comment("Mostra no chat (só para você) o que o anel entendeu da sua fala e a tradução. / Shows in chat (only to you) what the ring understood and the translation.")
                .define("mostrarRetorno", true);
        CLIENT_SPEC = c.build();
    }

    private Config() {}
}
