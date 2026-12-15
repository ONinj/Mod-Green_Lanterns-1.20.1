package com.lanterna;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Configurações ajustáveis (arquivo config/lanterna-common.toml).
 */
public final class LanternaConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ATIVIDADES_TROPA;

    public static final ForgeConfigSpec.DoubleValue GREEN_SLEEP_CHANCE;
    public static final ForgeConfigSpec.IntValue GREEN_SLEEP_MIN_NIGHTS;
    public static final ForgeConfigSpec.IntValue RED_KILLS_REQUIRED;
    public static final ForgeConfigSpec.IntValue RED_WINDOW_SECONDS;
    public static final ForgeConfigSpec.IntValue SELECTION_ANIMATION_TICKS;
    public static final ForgeConfigSpec.IntValue POCKET_RECHARGE_COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue YELLOW_FEAR_SECONDS;
    public static final ForgeConfigSpec.IntValue VIOLET_BREEDS;
    public static final ForgeConfigSpec.IntValue ORANGE_TREASURE_VALUE;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> CALL_ADVANCEMENTS;
    public static final ForgeConfigSpec.IntValue CALL_REQUIRED;

    public static final ForgeConfigSpec.DoubleValue VIDA_POR_NIVEL;
    public static final ForgeConfigSpec.DoubleValue ARMADURA_POR_NIVEL;
    public static final ForgeConfigSpec.DoubleValue DUREZA_POR_NIVEL;
    public static final ForgeConfigSpec.DoubleValue PVP_DANO;
    public static final ForgeConfigSpec.DoubleValue PVP_RESISTENCIA_POR_NIVEL;
    public static final ForgeConfigSpec.DoubleValue PVP_DIFERENCA_NIVEL;
    public static final ForgeConfigSpec.DoubleValue PVP_TETO_GOLPE;
    public static final ForgeConfigSpec.DoubleValue PVP_DEFESA_ANEL;
    public static final ForgeConfigSpec.DoubleValue PVP_RESIST_CONSTRUTOS;
    public static final ForgeConfigSpec.BooleanValue PVP_IGUALAR;
    public static final ForgeConfigSpec.BooleanValue PVP_MESMA_TROPA;
    public static final ForgeConfigSpec.BooleanValue PVP_MESMA_GUILDA;

    public static final ForgeConfigSpec.BooleanValue INSTABILIDADE;
    public static final ForgeConfigSpec.BooleanValue IMERSAO;

    public static final ForgeConfigSpec.IntValue GUILDA_MAX_PLANETAS;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> ITENS_PROIBIDOS;
    public static final ForgeConfigSpec.IntValue GUILDA_MAX_MEMBROS;
    public static final ForgeConfigSpec.IntValue GUILDA_MAX_DEFESA;
    public static final ForgeConfigSpec.IntValue GUILDA_MAX_ATAQUE;
    public static final ForgeConfigSpec.IntValue GUILDA_MIN_ESSENCIA;
    public static final ForgeConfigSpec.DoubleValue ENERGIA_GERADOR_MULT;
    public static final ForgeConfigSpec.IntValue ENERGIA_MINERADORA_FE;
    public static final ForgeConfigSpec.IntValue ENERGIA_OFFLINE_HORAS;
    public static final ForgeConfigSpec.BooleanValue ENERGIA_ATAQUES;
    public static final ForgeConfigSpec.IntValue ENERGIA_ATAQUE_MINUTOS;
    public static final ForgeConfigSpec.IntValue GUILDA_ESSENCIA_ANEL;
    public static final ForgeConfigSpec.IntValue GUILDA_SEG_TREINO;
    public static final ForgeConfigSpec.DoubleValue GUILDA_ESCUDO_CONQUISTA;
    public static final ForgeConfigSpec.DoubleValue GUILDA_ESCUDO_INVASAO;
    public static final ForgeConfigSpec.IntValue GUILDA_MIN_INVASAO;
    public static final ForgeConfigSpec.IntValue GUILDA_RAIO;
    public static final ForgeConfigSpec.DoubleValue TROPAS_CHANCE_PLANETA;

    public static final ForgeConfigSpec.DoubleValue MORTE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue MORTE_CHANCE_CEIFADOR;
    public static final ForgeConfigSpec.IntValue MORTE_NIVEL_MIN;
    public static final ForgeConfigSpec.IntValue MORTE_DIAS_FOME;
    public static final ForgeConfigSpec.DoubleValue PURIFICACAO_MINUTOS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("How each Corps chooses its bearer", "Como cada Tropa escolhe o seu portador").push("selecao");

        GREEN_SLEEP_CHANCE = b
                .comment("Green: chance (0 to 1) of being chosen when waking up after sleeping through the night (only after the minimum nights below)",
                        "Verde: chance (0 a 1) de ser escolhido ao acordar depois de dormir a noite inteira (só depois das noites mínimas abaixo)")
                .defineInRange("chance_verde_por_noite", 0.06, 0.0, 1.0);

        GREEN_SLEEP_MIN_NIGHTS = b
                .comment("Green: full nights a player must sleep before the Green ring can choose them", "Verde: noites inteiras dormidas antes de o anel Verde poder escolher o jogador")
                .defineInRange("noites_minimas_verde", 4, 0, 100);

        RED_KILLS_REQUIRED = b
                .comment("Red: how many hostile mobs to kill within the time window to awaken rage", "Vermelho: quantos mobs hostis matar dentro da janela de tempo para despertar a fúria")
                .defineInRange("abates_vermelho", 30, 1, 10000);

        RED_WINDOW_SECONDS = b
                .comment("Red: time window in seconds to count the kills", "Vermelho: janela de tempo em segundos para contar os abates")
                .defineInRange("janela_vermelho_segundos", 300, 10, 36000);

        YELLOW_FEAR_SECONDS = b
                .comment("Yellow: seconds under the Warden's Darkness, with it nearby, to be chosen", "Amarelo: segundos na Escuridão do Warden, com ele por perto, para ser escolhido")
                .defineInRange("segundos_medo_amarelo", 30, 5, 3600);

        VIOLET_BREEDS = b
                .comment("Violet: babies you must breed with your tamed pet nearby", "Violeta: filhotes que é preciso criar com seu bicho domado por perto")
                .defineInRange("filhotes_violeta", 5, 1, 1000);

        ORANGE_TREASURE_VALUE = b
                .comment("Orange: treasure value in the inventory (gold=1, emerald=3, diamond=5, netherite=40; blocks x9)", "Laranja: valor do tesouro no inventário (ouro=1, esmeralda=3, diamante=5, netherite=40; blocos x9)")
                .defineInRange("tesouro_laranja", 1000, 10, 100000);

        CALL_ADVANCEMENTS = b
                .comment("The Call: advancements that draw the rings' attention. Each counts as 1 sign.", "O Chamado: conquistas que chamam a atenção dos anéis. Cada uma conta 1 sinal.")
                .defineListAllowEmpty(java.util.List.of("conquistas_chamado"), () -> java.util.List.of(
                        "minecraft:story/mine_diamond",
                        "minecraft:story/enter_the_nether",
                        "minecraft:story/enchant_item",
                        "minecraft:story/cure_zombie_villager",
                        "minecraft:nether/find_fortress",
                        "minecraft:nether/obtain_blaze_rod",
                        "minecraft:story/follow_ender_eye",
                        "minecraft:adventure/hero_of_the_village",
                        "minecraft:adventure/kill_all_mobs",
                        "minecraft:nether/summon_wither",
                        "minecraft:end/kill_dragon"), o -> o instanceof String);

        CALL_REQUIRED = b
                .comment("The Call: how many signs (advancements from the list) until a random ring chooses you. 0 turns it off.", "O Chamado: quantos sinais (conquistas da lista) até um anel aleatório escolher você. 0 desliga.")
                .defineInRange("sinais_chamado", 3, 0, 50);

        SELECTION_ANIMATION_TICKS = b
                .comment("Length of the ring delivery animation, in ticks (20 ticks = 1 second)", "Duração da animação de entrega do anel, em ticks (20 ticks = 1 segundo)")
                .defineInRange("duracao_animacao_ticks", 120, 20, 600);

        b.pop();

        b.comment("Ring and battery", "Anel e bateria").push("anel");
        POCKET_RECHARGE_COOLDOWN_SECONDS = b
                .comment("Wait time in seconds between recharges using the slot battery (R key)", "Tempo de espera em segundos entre recargas usando a bateria do slot (tecla R)")
                .defineInRange("espera_recarga_bolso_segundos", 60, 0, 3600);
        b.pop();

        b.comment("Combat and balance (made for multiplayer)", "Combate e equilíbrio (pensado para multiplayer)").push("combate");
        VIDA_POR_NIVEL = b
                .comment("Extra max health per Corps level (2 = one heart). At level 50 with 0.8: +40 health (20 extra hearts)", "Vida máxima a mais por nível da Tropa (2 = um coração). No nível 50 com 0.8: +40 de vida (20 corações a mais)")
                .defineInRange("vida_por_nivel", 0.8, 0.0, 10.0);
        ARMADURA_POR_NIVEL = b
                .comment("Extra armor per level (works against everything). At level 50 with 0.16: +8 armor", "Armadura a mais por nível (vale contra tudo). No nível 50 com 0.16: +8 de armadura")
                .defineInRange("armadura_por_nivel", 0.16, 0.0, 2.0);
        DUREZA_POR_NIVEL = b
                .comment("Extra armor toughness per level (reduces heavy hits). At level 50 with 0.1: +5", "Dureza de armadura a mais por nível (reduz golpes fortes). No nível 50 com 0.1: +5")
                .defineInRange("dureza_por_nivel", 0.1, 0.0, 2.0);
        PVP_DANO = b
                .comment("Player vs player: fraction of damage that goes through (ring powers are made to take down big monsters)", "Jogador contra jogador: fração do dano que passa (os poderes do anel são feitos para derrubar monstros grandes)")
                .defineInRange("pvp_dano", 0.4, 0.0, 1.0);
        PVP_RESISTENCIA_POR_NIVEL = b
                .comment("(No longer used since 0.49.2: see pvp_defesa_anel)", "(Não é mais usado desde a 0.49.2: veja pvp_defesa_anel)")
                .defineInRange("pvp_resistencia_por_nivel", 0.005, 0.0, 0.02);
        PVP_DIFERENCA_NIVEL = b
                .comment("Player vs player: how much each level of difference changes damage (0.015 = 1.5% per level; capped between -40% and +25%)", "Jogador contra jogador: quanto cada nível de diferença muda o dano (0.015 = 1,5% por nível; limitado entre -40% e +25%)")
                .defineInRange("pvp_diferenca_nivel", 0.015, 0.0, 0.1);
        PVP_TETO_GOLPE = b
                .comment("Player vs player: one hit takes at most this fraction of max health (0.3 = 30%; prevents one-hit kills)", "Jogador contra jogador: um golpe tira no máximo esta fração da vida máxima (0.3 = 30%; acaba com o hit kill)")
                .defineInRange("pvp_teto_golpe", 0.3, 0.05, 1.0);
        PVP_DEFESA_ANEL = b
                .comment("Player vs player: how much of a hit the ring blocks (replaces the ring's armor and the level defense, which together blocked over 98% at level 150)",
                        "Jogador contra jogador: quanto do golpe o anel segura (no lugar da armadura do anel e da defesa do nível, que juntas seguravam mais de 98% no nível 150)")
                .defineInRange("pvp_defesa_anel", 0.4, 0.0, 0.9);
        PVP_RESIST_CONSTRUTOS = b
                .comment("Player vs player: extra resistance against other players' ring powers (constructs, techniques, shots); 0.4 = 40% less damage. Weapons are not affected",
                        "Jogador contra jogador: resistência a mais contra os poderes do anel de outros jogadores (construtos, técnicas, tiros); 0.4 = 40% menos dano. Armas comuns não mudam")
                .defineInRange("pvp_resistencia_construtos", 0.4, 0.0, 0.9);
        PVP_IGUALAR = b
                .comment("Player vs player: scale damage with the target's level so high-level fights last about as long as level-30 fights",
                        "Jogador contra jogador: o dano acompanha o nível de quem apanha, para a luta no nível alto durar parecido com a do nível 30")
                .define("pvp_igualar_nivel", true);
        PVP_MESMA_TROPA = b
                .comment("Can players of the same Corps hurt each other? (server pvp must also be on)", "Jogadores da mesma Tropa podem se ferir? (o pvp do servidor também precisa estar ligado)")
                .define("pvp_mesma_tropa", true);
        PVP_MESMA_GUILDA = b
                .comment("Can players of the same guild hurt each other?", "Jogadores da mesma guilda podem se ferir?")
                .define("pvp_mesma_guilda", false);
        b.pop();

        b.comment("Emotion Energy and Planetary Miner", "Energia da Emoção e Mineradora Planetária").push("energia");
        ENERGIA_GERADOR_MULT = b.comment("Multiplies the Raw Emotion that Emotional Generators produce", "Multiplica a Emoção Bruta que os Geradores Emocionais produzem").defineInRange("gerador_multiplicador", 1.0, 0.05, 100.0);
        ENERGIA_MINERADORA_FE = b.comment("FE per tick the Planetary Miner uses while working", "FE por tick que a Mineradora Planetária gasta enquanto trabalha").defineInRange("mineradora_fe_por_tick", 100, 0, 1_000_000);
        ENERGIA_OFFLINE_HORAS = b.comment("Max hours the miner 'catches up' when the planet loads again (work while the chunk was unloaded, limited by stored energy)", "Máximo de horas que a mineradora 'recupera' quando o planeta volta a carregar (trabalho com o chunk descarregado, limitado pela energia guardada)").defineInRange("mineradora_horas_offline", 24, 0, 720);
        ENERGIA_ATAQUES = b.comment("Working miners attract attacks from the planet's creatures", "Mineradoras trabalhando atraem ataques de criaturas do planeta").define("mineradora_ataques", true);
        ENERGIA_ATAQUE_MINUTOS = b.comment("Minutes (average) between attacks on a working miner with a player nearby", "Minutos (em média) entre ataques a uma mineradora trabalhando com um jogador por perto").defineInRange("mineradora_minutos_ataque", 25, 2, 1440);
        b.pop();

        b.comment("Guilds and planet conquest", "Guildas e conquista de planetas").push("guildas");
        GUILDA_MAX_PLANETAS = b.comment("How many planets a guild can own at the same time (0 = no limit)", "Quantos planetas uma guilda pode ter ao mesmo tempo (0 = sem limite)").defineInRange("limite_planetas", 0, 0, 1000);
        GUILDA_MAX_MEMBROS = b.comment("Max players in a guild", "Máximo de jogadores numa guilda").defineInRange("max_membros", 20, 1, 500);
        GUILDA_MAX_DEFESA = b.comment("Max defense troops on each planet", "Máximo de tropas de defesa em cada planeta").defineInRange("max_defesa", 20, 1, 200);
        GUILDA_MAX_ATAQUE = b.comment("Max attack troops per conquered planet (the guild stores this times its planets)", "Máximo de tropas de ataque por planeta conquistado (a guilda guarda isso vezes os planetas dela)").defineInRange("max_ataque_planeta", 15, 1, 300);
        GUILDA_MIN_ESSENCIA = b.comment("Minutes of work (with energy) for the Planetary Miner to extract a batch of Power Essence", "Minutos de trabalho (com energia) para a Mineradora Planetária extrair uma leva de Essência de Poder").defineInRange("minutos_por_essencia", 3, 1, 1440);
        GUILDA_ESSENCIA_ANEL = b.comment("Essences to forge 1 Recruit Ring", "Essências para forjar 1 Anel de Recruta").defineInRange("essencias_por_anel", 8, 1, 640);
        GUILDA_SEG_TREINO = b.comment("Seconds (real time) for the general to train 1 troop", "Segundos (tempo real) para o general treinar 1 tropa").defineInRange("segundos_treino", 60, 1, 86400);
        GUILDA_ESCUDO_CONQUISTA = b.comment("Hours of shield (no invasions) after planting the flag", "Horas de escudo (sem invasões) depois de fincar a bandeira").defineInRange("escudo_horas_conquista", 2.0, 0.0, 720.0);
        GUILDA_ESCUDO_INVASAO = b.comment("Hours of shield after each invasion (win or lose)", "Horas de escudo depois de cada invasão (ganhando ou perdendo)").defineInRange("escudo_horas_invasao", 4.0, 0.0, 720.0);
        GUILDA_MIN_INVASAO = b.comment("Max length of an invasion, in minutes", "Duração máxima de uma invasão, em minutos").defineInRange("minutos_invasao", 10, 1, 120);
        GUILDA_RAIO = b.comment("Territory radius around the flag (only the guild builds/breaks; invasions start here)", "Raio do território em volta da bandeira (só a guilda constrói/quebra; a invasão começa aqui)").defineInRange("raio_territorio", 64, 24, 512);
        b.pop();

        b.comment("Corps planets (NPC)", "Planetas das Tropas (NPC)").push("tropas");
        TROPAS_CHANCE_PLANETA = b.comment("Chance that a generated planet already belongs to a Corps (with a base and defenders). Invading makes that Corps hostile to you.", "Chance de um planeta gerado já ser de uma Tropa (com base e defensores). Invadir deixa a Tropa hostil a você.")
                .defineInRange("chance_planeta_tropa", 0.07, 0.0, 1.0);
        b.pop();

        b.comment("The Black Ring (Death)", "O Anel Preto (Morte)").push("morte");
        MORTE_CHANCE = b.comment("Chance the ring gets corrupted when its bearer dies (0.004 = 0.4%)", "Chance de o anel se corromper quando o portador morre (0.004 = 0,4%)").defineInRange("chance_corrupcao", 0.004, 0.0, 1.0);
        MORTE_CHANCE_CEIFADOR = b.comment("Chance when the killer was a Black Lantern (player)", "Chance quando quem matou foi um Lanterna Negro (jogador)").defineInRange("chance_corrupcao_ceifador", 0.08, 0.0, 1.0);
        MORTE_NIVEL_MIN = b.comment("Minimum level for the ring to be able to get corrupted", "Nível mínimo para o anel poder se corromper").defineInRange("nivel_minimo", 15, 1, 50);
        PURIFICACAO_MINUTOS = b.comment("Minutes of play a corrupted bearer has to finish the Purification line. Halfway through, the corruption reaches stage 2; at the end, Death takes them (stage 3, Black Bearer). 0 turns it off",
                        "Minutos de jogo que o portador corrompido tem para terminar a linha da Purificação. Na metade, a corrupção chega ao estágio 2; no fim, a Morte o toma (estágio 3, Portador Negro). 0 desliga")
                .defineInRange("minutos_purificacao", 30.0, 0.0, 12000.0);
        MORTE_DIAS_FOME = b.comment("Days (real time) the Black Lantern lasts without reaping a ring bearer before going into a frenzy (0 turns it off)", "Dias (tempo real) que o Lanterna Negro aguenta sem ceifar um portador de anel antes de entrar em frenesi (0 desliga)")
                .defineInRange("dias_fome", 3, 0, 365);
        b.pop();

        b.comment("Unstable emotions (after the Life Ring splits) and the Central Battery immersion", "Emoções instáveis (depois que o Anel da Vida se parte) e a imersão na Bateria Central").push("emocoes");
        INSTABILIDADE = b.comment("Strong emotions build up in the ring; at the limit the bearer must recite the oath in 10 s or go into a frenzy",
                "As emoções fortes se acumulam no anel; no limite o portador precisa recitar o juramento em 10 s ou entra em frenesi").define("instabilidade_emocional", true);
        IMERSAO = b.comment("Staying near your Corps' Central Battery slowly makes you stronger (like Larfleeze, bathed by the emotion's entity)",
                "Ficar perto da Bateria Central da sua Tropa deixa você mais forte aos poucos (como o Larfleeze, banhado pela entidade da emoção)").define("imersao_bateria", true);
        b.pop();

        b.comment("Corps activities in the Source (experimental)", "Atividades das Tropas na Fonte (experimental)").push("fonte");
        ATIVIDADES_TROPA = b.comment("Show each Corps' own activity (the stage above the arena) at the Challenge Altar. Experimental: still being tuned",
                "Mostra a atividade própria de cada Tropa (o palco acima da arena) no Altar dos Desafios. Experimental: ainda em ajuste").define("atividades_tropa", false);
        b.pop();

        b.comment("Server rules", "Regras do servidor").push("servidor");
        ITENS_PROIBIDOS = b.comment("Banned items: removed from every player's inventory, armour slots and ender chest within 2 seconds.",
                        "Use the item id (mekanism:mekasuit_helmet) or a whole mod (mekanism:*).",
                        "Itens proibidos: somem do inventário, da armadura e do baú do Ender de qualquer jogador em até 2 segundos.",
                        "Use o id do item (mekanism:mekasuit_helmet) ou um mod inteiro (mekanism:*).")
                .defineListAllowEmpty(java.util.List.of("itens_proibidos"), java.util.List::of, o -> o instanceof String);
        b.pop();

        SPEC = b.build();
    }

    private LanternaConfig() {}
}
