package com.lanterna.tradutor.server;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;

/**
 * A cor do balão: a cor do anel que o jogador está usando (pelo New Lanterns). Sem anel (ou sem o New
 * Lanterns), o balão é branco. Lido "de longe" (por reflexão) para o complemento não quebrar se o mod principal
 * mudar de versão.
 */
public final class CorDaTropa {
    public static final int SEM_ANEL = 0xF2F2F2;
    private static Method anel, cor;
    private static boolean tentou;

    public static int de(Player p) {
        try {
            if (!tentou) {
                tentou = true;
                anel = Class.forName("com.lanterna.power.EquipmentHelper").getMethod("ring", Player.class);
                cor = Class.forName("com.lanterna.item.PowerRingItem").getMethod("getColor", ItemStack.class);
            }
            if (anel == null) return SEM_ANEL;
            ItemStack s = (ItemStack) anel.invoke(null, p);
            if (s == null || s.isEmpty()) return SEM_ANEL;
            return (Integer) cor.invoke(null, s) & 0xFFFFFF;
        } catch (Throwable t) {
            anel = null;
            return SEM_ANEL;
        }
    }

    private CorDaTropa() {}
}
