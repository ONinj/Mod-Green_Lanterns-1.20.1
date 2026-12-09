package com.lanterna.saga;

import com.lanterna.lore.LoreWorldData;
import com.lanterna.necron.ProximaSaga;
import com.lanterna.necron.SagaGrupo;
import net.minecraft.server.MinecraftServer;

/**
 * 2.2.0: em que ponto da história o servidor está. A saga é do servidor: quem entra depois recebe as missões do ponto
 * em que o mundo está (e precisa de um nível mínimo para acompanhar os outros).
 */
public final class SagaServidor {
    public static final int INICIAL = 0, FIM_INICIAL = 1, NECRON = 2, PARALLAX = 3;
    /** Nível mínimo de cada ponto (o dono aprovou: 20, 70, 150, 180). */
    public static final int[] MINIMO = {20, 70, 150, 180};
    /** Nível em que o servidor passa a contar como "fim da saga inicial". */
    public static final int NIVEL_FIM_INICIAL = 70;
    static final String MARCA_FIM = "saga:inicial_fim";
    /** O último id de cada capítulo do Parallax (o mesmo de PularSaga). */
    static final String[] FIM_CAPITULO = {"parallax_3", "parallax_7", "parallax_10", "parallax_12"};

    public static int ponto(MinecraftServer s) {
        if (ProximaSaga.parallaxDesperto(s)) return PARALLAX;
        if (SagaGrupo.comecou(s)) return NECRON;
        if (LoreWorldData.get(s).siteBuilt(MARCA_FIM)) return FIM_INICIAL;
        return INICIAL;
    }

    public static int minimo(MinecraftServer s) { return MINIMO[ponto(s)]; }

    /** Até que capítulo do Parallax o servidor já chegou (0 = nenhum concluído). */
    public static int capitulo(MinecraftServer s) {
        LoreWorldData d = LoreWorldData.get(s);
        int c = 0;
        for (int i = 0; i < FIM_CAPITULO.length; i++) if (d.siteBuilt("saga:parallax_cap" + (i + 1))) c = i + 1;
        return c;
    }

    /** Alguém (que não está só alcançando os outros) chegou ao nível do fim da saga inicial. */
    public static void subiuNivel(net.minecraft.server.level.ServerPlayer p, int nivel) {
        if (nivel < NIVEL_FIM_INICIAL || Chegada.ativo(p)) return;
        LoreWorldData d = LoreWorldData.get(p.server);
        if (!d.siteBuilt(MARCA_FIM)) d.markSite(MARCA_FIM);
    }

    /** Uma missão foi concluída: guarda no mundo os capítulos do Parallax que já terminaram. */
    public static void aoConcluir(net.minecraft.server.level.ServerPlayer p, String id) {
        for (int i = 0; i < FIM_CAPITULO.length; i++) {
            if (!FIM_CAPITULO[i].equals(id)) continue;
            LoreWorldData d = LoreWorldData.get(p.server);
            if (!d.siteBuilt("saga:parallax_cap" + (i + 1))) d.markSite("saga:parallax_cap" + (i + 1));
        }
    }

    private SagaServidor() {}
}
