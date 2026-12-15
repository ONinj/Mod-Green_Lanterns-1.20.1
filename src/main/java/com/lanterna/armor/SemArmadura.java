package com.lanterna.armor;

import com.lanterna.LanternaMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 2.9.1: as peças de uniforme/traje não são mais itens de armadura dos jogadores (o anel veste o uniforme).
 * Continuam registradas só para o anel desenhar o uniforme e para o Dario. As que estiverem com algum jogador
 * (inventário, armadura, segunda mão ou baú do Ender) somem.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID)
public final class SemArmadura {
    private SemArmadura() {}

    public static boolean peca(ItemStack s) { return !s.isEmpty() && s.getItem() instanceof UniformeTropaItem; }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
        limpar(p.getInventory(), p);
        limpar(p.getEnderChestInventory(), p);
        // o que está preso no cursor (tirado de uma bancada ou baú)
        if (!p.containerMenu.getCarried().isEmpty() && proibido(p.containerMenu.getCarried(), com.lanterna.LanternaConfig.ITENS_PROIBIDOS.get()))
            p.containerMenu.setCarried(ItemStack.EMPTY);
    }

    private static void limpar(Container c) {
        limpar(c, null);
    }

    /** 2.13.8: tira as peças antigas e os itens proibidos pela configuração do servidor. */
    private static void limpar(Container c, @org.jetbrains.annotations.Nullable ServerPlayer avisar) {
        java.util.List<? extends String> lista = com.lanterna.LanternaConfig.ITENS_PROIBIDOS.get();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            if (peca(s)) { c.setItem(i, ItemStack.EMPTY); continue; }
            if (!lista.isEmpty() && proibido(s, lista)) {
                if (avisar != null) avisar.sendSystemMessage(net.minecraft.network.chat.Component.translatable("servidor.lanterna.item_proibido", s.getHoverName())
                        .withStyle(net.minecraft.ChatFormatting.RED));
                c.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    public static boolean proibido(ItemStack s, java.util.List<? extends String> lista) {
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id == null) return false;
        String cheio = id.toString(), mod = id.getNamespace() + ":*";
        for (String x : lista) {
            String t = x.trim().toLowerCase(java.util.Locale.ROOT);
            if (t.equals(cheio) || t.equals(mod)) return true;
        }
        return false;
    }
}
