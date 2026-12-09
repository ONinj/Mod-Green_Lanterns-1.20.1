package com.lanterna.client.flight;

import com.lanterna.client.ClientRingData;
import com.lanterna.client.ClientVisibleRings;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Contorno fino na cor da Tropa em volta de quem está com o anel ligado
 * (o mesmo traço do efeito "Brilho" do Minecraft, mas na cor do anel).
 *
 * Diferente do efeito Brilho, aqui o contorno de outros jogadores só aparece
 * quando você consegue vê-los de verdade (não atravessa paredes).
 */
public final class AuraOutline {

    /** Esse jogador deve aparecer com contorno agora? */
    public static boolean shouldOutline(Entity entity) {
        // 1.4.2: o Dario Vale brilha como um Lanterna de anel ligado
        if (entity instanceof com.lanterna.lore.entity.RaceEntity r && com.lanterna.client.lore.TerranoRenderer.brilho(r) >= 0)
            return !r.isInvisible() && Minecraft.getInstance().player != null && Minecraft.getInstance().player.hasLineOfSight(r);
        if (!(entity instanceof Player player) || player.isInvisible()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (!isActive(player) && !com.lanterna.client.fonte.ClientFonte.temAura(player.getId())
                && com.lanterna.client.aura.AuraArautoLayer.cor(player.getId()) < 0) return false;
        if (player == mc.player) return true;
        return mc.player != null && mc.player.hasLineOfSight(player);
    }

    /** Cor do contorno (cor da Tropa), ou -1 se não for o caso. */
    public static int color(Entity entity) {
        if (entity instanceof com.lanterna.lore.entity.RaceEntity r) return com.lanterna.client.lore.TerranoRenderer.brilho(r);
        if (!(entity instanceof Player player)) return -1;
        int arauto = com.lanterna.client.aura.AuraArautoLayer.cor(player.getId());   // 2.1.0: a aura do Arauto vence a do anel
        if (arauto >= 0) return arauto;
        if (!isActive(player)) return com.lanterna.client.fonte.ClientFonte.corAura(player.getId());
        Minecraft mc = Minecraft.getInstance();
        return player == mc.player ? ClientRingData.color : ClientVisibleRings.of(player.getId()).color();
    }

    private static boolean isActive(Player player) {
        Minecraft mc = Minecraft.getInstance();
        // o jogador pode desligar a aura na Personalização
        if (!com.lanterna.client.visual.ClientVisual.of(player.getId()).aura()) return false;
        // sem energia no anel a aura se apaga
        if (com.lanterna.client.ClientVisibleRings.semEnergia(player)) return false;
        if (player == mc.player) return ClientRingData.hasRing && ClientRingData.active;
        return ClientVisibleRings.of(player.getId()).active();
    }

    private AuraOutline() {}
}
