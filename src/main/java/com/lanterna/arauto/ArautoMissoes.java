package com.lanterna.arauto;

import com.lanterna.fonte.FonteDados;
import com.lanterna.fonte.Selo;
import com.lanterna.lore.LoreItems;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Objective;
import com.lanterna.mission.Objective.Type;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 1.6.0: o caminho à força para virar Arauto de uma entidade (uma linha de 4 missões para cada Tropa):
 * <pre>
 *  arauto_&lt;tropa&gt;_1  O Selo Cede          enfraquecer o selo até 25% (laser de qualquer anel nas correntes, sem castigo)
 *  arauto_&lt;tropa&gt;_2  As Chaves da Prisão  1 estrela do Nether, 8 fragmentos de eco, 16 obsidianas choronas → Lâmina Quebra-Selo
 *  arauto_&lt;tropa&gt;_3  O Carcereiro         vencer o Carcereiro do Selo, que surge em frente à prisão
 *  arauto_&lt;tropa&gt;_4  Romper o Selo        com a lâmina na mão, clique direito na prisão
 * </pre>
 */
public final class ArautoMissoes {
    public static final String LINHA = "arauto";
    public static final int COR = 0xC9A3FF;

    public static boolean eDoArauto(String id) { return id.startsWith("arauto_") && id.split("_").length == 3; }

    static String tropaDe(String id) { return id.split("_")[1]; }

    static int etapa(String id) { return Integer.parseInt(id.split("_")[2]); }

    @Nullable
    public static Mission mission(String id) {
        if (!eDoArauto(id) || Arautos.tropa(tropaDe(id)) == null) return null;
        String t = tropaDe(id);
        String base = "arauto_" + t + "_";
        int n;
        try { n = etapa(id); } catch (NumberFormatException e) { return null; }
        return switch (n) {
            case 1 -> m(id, List.of(Objective.of(Type.FONTE, "arauto_selo:" + t, 1, null, null)), base + 2, List::of);
            case 2 -> m(id, List.of(Objective.of(Type.COLLECT, "minecraft:nether_star", 1, null, null),
                    Objective.of(Type.COLLECT, "minecraft:echo_shard", 8, null, null),
                    Objective.of(Type.COLLECT, "minecraft:crying_obsidian", 16, null, null)), base + 3,
                    () -> List.of(new ItemStack(LoreItems.QUEBRA_SELO.get())));
            case 3 -> m(id, List.of(Objective.of(Type.FONTE, "arauto_carcereiro:" + t, 1, null, null)), base + 4, List::of);
            case 4 -> m(id, List.of(Objective.of(Type.FONTE, "arauto_rompido:" + t, 1, null, null)), null, List::of);
            default -> null;
        };
    }

    private static Mission m(String id, List<Objective> o, @Nullable String next, java.util.function.Supplier<List<ItemStack>> premio) {
        return new Mission(id, LINHA, COR, o, premio, 0, next, null);
    }

    public static Component titulo(String id) {
        return Component.translatable("mission.lanterna.arauto_" + etapa(id) + ".title", Arautos.entidade(tropaDe(id)));
    }

    public static Component descricao(String id) {
        return Component.translatable("mission.lanterna.arauto_" + etapa(id) + ".desc", Arautos.entidade(tropaDe(id)));
    }

    @Nullable
    static String ativa(ServerPlayer p) {
        LoreData d = MissionManager.data(p);
        if (d == null) return null;
        for (String k : d.active().keySet()) if (eDoArauto(k)) return k;
        return null;
    }

    /** Enquanto a missão 1 da entidade desta Fonte durar, o laser nas correntes enfraquece o selo. */
    public static boolean forcando(ServerPlayer p, String tropa) {
        String a = ativa(p);
        return a != null && a.equals("arauto_" + tropa + "_1");
    }

    /** A cada segundo dentro da Fonte. */
    static void tick(ServerPlayer p, String tropa) {
        String a = ativa(p);
        if (a == null || !tropaDe(a).equals(tropa)) return;
        int n = etapa(a);
        if (n == 1 && Selo.forca(p.server, tropa) <= Arautos.SELO_FORCA && FonteDados.chamado(p, "arauto_selo:" + tropa) < 1) {
            FonteDados.chamado(p, "arauto_selo:" + tropa, 1);
            Arautos.fala(p, tropa, "arauto.lanterna.forca_selo_cedeu");
            MissionManager.evaluate(p, MissionManager.data(p));
        }
        if (n == 3) Arautos.carcereiro(p, tropa);
    }

    /**
     * Clique direito na prisão (Prisao.falar). Devolve true se o clique foi do caminho à força (começar as missões
     * agachado, ou romper o selo com a lâmina) e o diálogo da entidade não deve abrir.
     */
    public static boolean clique(ServerPlayer p, String tropa) {
        String a = ativa(p);
        ItemStack mao = p.getItemInHand(InteractionHand.MAIN_HAND);
        if (a != null && a.equals("arauto_" + tropa + "_4") && mao.is(LoreItems.QUEBRA_SELO.get())) {
            mao.shrink(1);
            romper(p, tropa);
            return true;
        }
        if (!p.isShiftKeyDown()) return false;
        if (a != null) {
            p.sendSystemMessage(Component.translatable(tropaDe(a).equals(tropa) ? "arauto.lanterna.forca_ja" : "arauto.lanterna.forca_outra",
                    Arautos.entidade(tropaDe(a))).withStyle(ChatFormatting.GRAY));
            return true;
        }
        LoreData d = MissionManager.data(p);
        if (d == null) return true;
        for (int i = 1; i <= 4; i++) d.completed().remove("arauto_" + tropa + "_" + i);
        for (String k : new String[]{"arauto_selo:", "arauto_carcereiro:", "arauto_rompido:"}) FonteDados.chamado(p, k + tropa, 0);
        MissionManager.start(p, "arauto_" + tropa + "_1");
        p.sendSystemMessage(Component.translatable("arauto.lanterna.forca_inicio", Arautos.entidade(tropa)).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        Arautos.fala(p, tropa, "arauto.lanterna.forca_reacao");
        return true;
    }

    private static void romper(ServerPlayer p, String tropa) {
        ServerLevel l = p.serverLevel();
        var c = com.lanterna.fonte.Prisao.CELA;
        l.playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2f, 0.4f);
        l.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2f, 0.5f);
        l.sendParticles(ParticleTypes.CRIT, c.getX() + 0.5, c.getY() + 14, c.getZ() + 28, 120, 6, 6, 1, 0.4);
        FonteDados.chamado(p, "arauto_rompido:" + tropa, 1);
        MissionManager.evaluate(p, MissionManager.data(p));
        Arautos.libertar(p, tropa, com.lanterna.arauto.ArautoDados.FORCA, 50, 50);
    }

    private ArautoMissoes() {}
}
