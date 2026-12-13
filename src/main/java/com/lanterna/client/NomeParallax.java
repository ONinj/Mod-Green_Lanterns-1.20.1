package com.lanterna.client;

import com.lanterna.LanternaMod;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Set;

/**
 * 2.9.6: quando um jogador do servidor virou o Parallax (linha 2), as falas da linha do herói passam a chamar o
 * Arauto do Parallax pelo nome dele, e não mais de Dario. A parte de Porto Celeste antes da queda (a cidade, a família
 * do Dario) continua com o Dario: é a história de onde o medo nasceu.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class NomeParallax {
    private static String nome = "";

    /** As falas de Porto Celeste antes da queda: continuam com o Dario. */
    private static final List<String> FICA = List.of("parallax.lanterna.dario_oi_", "parallax.lanterna.ataque_", "parallax.lanterna.busca_",
            "parallax.lanterna.dario_ninguem", "parallax.lanterna.luz_", "parallax.lanterna.cap2_fim", "objective.lanterna.fonte.parallax.porto",
            "objective.lanterna.fonte.parallax.luz", "item.lanterna.traje_dario", "npc.lanterna.", "entity.lanterna.");
    private static final Set<String> MISSOES_ANTES = Set.of("mission.lanterna.parallax_4.desc", "mission.lanterna.parallax_5.desc",
            "mission.lanterna.parallax_6.desc", "mission.lanterna.parallax_7.desc");

    public static void definir(String n) {
        nome = n == null ? "" : n;
        envolver();
    }

    public static String nome() { return nome; }

    static boolean troca(String chave) {
        if (MISSOES_ANTES.contains(chave)) return false;
        for (String f : FICA) if (chave.startsWith(f)) return false;
        return true;
    }

    static String trocar(String chave, String texto) {
        if (nome.isEmpty() || texto == null || !texto.contains("Dario") || !troca(chave)) return texto;
        return texto.replace("Dario Vale", nome).replace("Dario", nome);
    }

    /** Põe o tradutor por cima da língua atual (de novo a cada recarga de recursos). */
    static void envolver() {
        Language atual = Language.getInstance();
        if (atual instanceof Troca) return;
        Language.inject(new Troca(atual));
    }

    @SubscribeEvent
    public static void recarga(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> envolver());
    }

    static final class Troca extends Language {
        private final Language base;

        Troca(Language base) { this.base = base; }

        @Override public String getOrDefault(String chave, String padrao) { return trocar(chave, base.getOrDefault(chave, padrao)); }
        @Override public boolean has(String chave) { return base.has(chave); }
        @Override public boolean isDefaultRightToLeft() { return base.isDefaultRightToLeft(); }
        @Override public FormattedCharSequence getVisualOrder(FormattedText t) { return base.getVisualOrder(t); }
    }

    /** Se a língua foi recarregada por cima do tradutor, põe de novo. */
    @Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Vigia {
        @SubscribeEvent
        public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END && !nome.isEmpty() && !(Language.getInstance() instanceof Troca)) envolver();
        }
    }

    private NomeParallax() {}
}
