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
        limpar(p.getInventory());
        limpar(p.getEnderChestInventory());
    }

    private static void limpar(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) if (peca(c.getItem(i))) c.setItem(i, ItemStack.EMPTY);
    }
}
