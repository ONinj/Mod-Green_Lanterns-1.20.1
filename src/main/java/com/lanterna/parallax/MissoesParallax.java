package com.lanterna.parallax;

import com.lanterna.mission.Mission;
import com.lanterna.mission.Objective;
import com.lanterna.mission.Objective.Type;
import com.lanterna.lore.PlanetLore;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 1.1: as missões da saga do Parallax (a linha "parallax", no diário).
 *
 * Linha do herói, Capítulo 1: O Despertar
 *  parallax_1  O Chamado de Korugar   ir até a Bateria Central de Korugar (lá, a cena da prisão vazia)
 *  parallax_2  Rastros de Medo        ler as três marcas de medo amarelo que o Parallax deixou pelo planeta
 *  parallax_3  As Crias do Medo       limpar o ninho onde o rastro termina (duas ondas de criaturas do medo)
 *
 * Capítulo 2: A Cidade Perdida ({@link CidadePerdida})
 *  parallax_4..7  Porto Celeste, a tempestade, a busca e a cidade de luz
 *
 * Capítulo 3: O Rastro de Anéis ({@link RastroAneis})
 *  parallax_8..10  os Lanternas feridos no espaço, as sentinelas do medo e a chegada a Oa
 */
public final class MissoesParallax {
    public static final String LINHA = "parallax";
    public static final int COR = 0xF2C230;

    public static boolean eDoParallax(String id) { return id.startsWith("parallax_"); }

    @Nullable
    public static Mission mission(String id) {
        String k = PlanetLore.KORUGAR.planet;
        return switch (id) {
            case "parallax_1" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:korugar", 1, k, PlanetLore.HUB)), "parallax_2");
            case "parallax_2" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:rastro_1", 1, k, Despertar.marca(1)),
                    Objective.of(Type.FONTE, "parallax:rastro_2", 1, k, Despertar.marca(2)),
                    Objective.of(Type.FONTE, "parallax:rastro_3", 1, k, Despertar.marca(3))), "parallax_3");
            case "parallax_3" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:ninho", 1, k, Despertar.ninho())), "parallax_4");
            // Capítulo 2: A Cidade Perdida
            case "parallax_4" -> m(id, List.of(terra("parallax:porto", CidadePerdida.praca())), "parallax_5");
            case "parallax_5" -> m(id, List.of(terra("parallax:ataque", CidadePerdida.praca())), "parallax_6");
            case "parallax_6" -> m(id, List.of(terra("parallax:busca_1", CidadePerdida.busca(1)), terra("parallax:busca_2", CidadePerdida.busca(2)),
                    terra("parallax:busca_3", CidadePerdida.busca(3)), terra("parallax:busca_4", CidadePerdida.busca(4))), "parallax_7");
            case "parallax_7" -> m(id, List.of(terra("parallax:luz", CidadePerdida.praca())), "parallax_8");
            // Capítulo 3: O Rastro de Anéis
            case "parallax_8" -> m(id, List.of(espaco("parallax:ferido_1", RastroAneis.ferido(1)), espaco("parallax:ferido_2", RastroAneis.ferido(2))), "parallax_9");
            case "parallax_9" -> m(id, List.of(espaco("parallax:memoria", RastroAneis.ferido(3))), "parallax_10");
            case "parallax_10" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:oa", 1, "oa", PlanetLore.HUB)), "parallax_11");
            // Capítulo 4: A Queda de Oa
            case "parallax_11" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:defesa", 1, "oa", PlanetLore.HUB)), "parallax_12");
            case "parallax_12" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:queda", 1, "oa", PlanetLore.HUB)), null);
            default -> null;
        };
    }

    private static Objective terra(String alvo, @Nullable net.minecraft.core.BlockPos pos) {
        return Objective.of(Type.FONTE, alvo, 1, "earth", pos);
    }

    private static Objective espaco(String alvo, net.minecraft.core.BlockPos pos) {
        return Objective.of(Type.FONTE, alvo, 1, "space", pos);
    }

    private static Mission m(String id, List<Objective> o, @Nullable String next) {
        return new Mission(id, LINHA, COR, o, List::of, 150, next, null);
    }

    private MissoesParallax() {}
}
