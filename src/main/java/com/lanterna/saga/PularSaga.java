package com.lanterna.saga;

import com.lanterna.construct.Affinity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Missions;
import com.lanterna.necron.ProximaSaga;
import com.lanterna.necron.SagaNecron;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 1.4.2: o comando /lantern saga pular: pula para o começo de uma saga (ou capítulo) contando tudo o que vem antes como
 * concluído (com a XP e a afinidade das missões, sem dar de novo os itens de recompensa).
 *
 *  necron          a saga do Necron inteira, pela linha do herói (o Parallax acorda e o Capítulo 1 começa sozinho)
 *  parallax_cap1   + o Capítulo 1 da saga do Parallax (começa o 2)
 *  parallax_cap2   + o Capítulo 2 (começa o 3)
 *  parallax_cap3   + o Capítulo 3
 */
public final class PularSaga {
    public static final List<String> DESTINOS = List.of("necron", "parallax_cap1", "parallax_cap2", "parallax_cap3", "parallax_cap4");

    private static final String[] NECRON_HEROI = {"necron_a1", "necron_a2", "necron_a3", "necron_a4", "necron_1", "necron_2", "necron_3", "necron_3d",
            "necron_5", "necron_5b", "necron_5c", "necron_5d", "necron_5e", "necron_5f", "necron_6a", "necron_6", "necron_7", "necron_8", "necron_9", "necron_10"};

    /** O progresso de cada capítulo do Parallax (1, 2, 3). */
    private static final String[][] FONTES = {
            {"parallax:korugar", "parallax:rastro_1", "parallax:rastro_2", "parallax:rastro_3", "parallax:ninho", "parallax:onda"},
            {"parallax:porto", "parallax:ataque", "parallax:busca_1", "parallax:busca_2", "parallax:busca_3", "parallax:busca_4", "parallax:luz"},
            {"parallax:ferido_1", "parallax:ferido_2", "parallax:ferido_3", "parallax:sentinela", "parallax:memoria", "parallax:oa"},
            {"parallax:oa_onda", "parallax:oa_solta", "parallax:defesa", "parallax:queda"}};

    /** Último id de cada capítulo do Parallax e o primeiro do capítulo seguinte (null = ainda não existe). */
    private static final String[][] CAPITULOS = {{"parallax_3", "parallax_4"}, {"parallax_7", "parallax_8"}, {"parallax_10", "parallax_11"}, {"parallax_12", null}};

    public static Component pular(ServerPlayer p, String destino) {
        LoreData d = MissionManager.data(p);
        if (d == null || !DESTINOS.contains(destino)) return Component.translatable("saga.lanterna.pular.invalido", String.join(", ", DESTINOS));
        int xp = 0, n = 0;
        // 1) a saga do Necron (linha do herói)
        Set<String> ids = new LinkedHashSet<>();
        // a linha do herói inteira (a cadeia "próxima" se divide no meio, então a lista é explícita)
        for (String id : NECRON_HEROI) ids.add(id);
        // o treino e o duelo no planeta da Tropa do jogador
        String t = com.lanterna.necron.Treino.tropa(p);
        ids.add("necron_3b_" + t);
        ids.add("necron_3c_" + t);
        int cap = destino.startsWith("parallax_cap") ? destino.charAt(destino.length() - 1) - '0' : 0;
        if (cap > 0) cadeia("parallax_1", CAPITULOS[cap - 1][0], ids);
        for (String k : new ArrayList<>(d.active().keySet()))
            if (k.startsWith("necron_") || k.startsWith("parallax_")) MissionManager.abandon(p, k);
        for (String id : ids) {
            if (d.completed().contains(id)) continue;
            Mission m = Missions.get(id);
            if (m == null) continue;
            d.finish(id);
            if (m.affinity() > 0) { Affinity.add(p, m.affinity()); xp += m.affinity(); }
            n++;
        }
        if (xp > 0) com.lanterna.tropa.Nivel.addXp(p, xp, Component.translatable("saga.lanterna.pular.motivo"));
        // o progresso dos capítulos depois do destino começa do zero (senão eles se completariam sozinhos)
        for (int c = cap; c < FONTES.length; c++) for (String k : FONTES[c]) com.lanterna.fonte.FonteDados.chamado(p, k, 0);
        ProximaSaga.heroi(p);
        if (cap > 0) SagaNecron.tag(p).putBoolean("parallax_cap1", true);
        String proxima = cap > 0 ? CAPITULOS[cap - 1][1] : null;
        if (proxima != null) MissionManager.start(p, proxima);
        MissionManager.sync(p, d);
        return Component.translatable("saga.lanterna.pular.ok", destino, n, xp);
    }

    /** Segue a linha de missões a partir de {@code de} (pela próxima de cada uma) até {@code ate} (incluída) ou o fim. */
    private static void cadeia(String de, String ate, Set<String> ids) {
        String id = de;
        for (int i = 0; i < 200 && id != null; i++) {
            Mission m = Missions.get(id);
            if (m == null || !ids.add(id)) return;
            if (id.equals(ate)) return;
            id = m.next();
        }
    }

    private PularSaga() {}
}
