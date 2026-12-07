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
            case "parallax_3" -> m(id, List.of(Objective.of(Type.FONTE, "parallax:ninho", 1, k, Despertar.ninho())), null);
            default -> null;
        };
    }

    private static Mission m(String id, List<Objective> o, @Nullable String next) {
        return new Mission(id, LINHA, COR, o, List::of, 150, next, null);
    }

    private MissoesParallax() {}
}
