package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 2.8.0: comandos de operador para as esperas (cooldowns) dos Arautos. */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SemEspera {
    private SemEspera() {}

    private static final String FLAG = "lanterna_sem_espera";

    /** zera todas as esperas: poderes, forma de energia, Forma Verdadeira, Sentir, Possessão e Devorar */
    public static void zerar(ServerPlayer p) {
        CompoundTag t = Arautos.tag(p);
        for (String k : t.getAllKeys().toArray(new String[0]))
            if (k.startsWith("espera") || k.startsWith("v_espera")) t.putLong(k, 0);
        p.getPersistentData().putLong("lanterna_devorou", 0);
    }

    public static boolean ativo(ServerPlayer p) { return p.getPersistentData().getBoolean(FLAG); }

    public static int resetar(ServerPlayer p) {
        zerar(p);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.cmd_resetar").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    public static int alternar(ServerPlayer p) {
        boolean novo = !ativo(p);
        p.getPersistentData().putBoolean(FLAG, novo);
        if (novo) zerar(p);
        p.sendSystemMessage(Component.translatable(novo ? "arauto.lanterna.cmd_sem_espera_on" : "arauto.lanterna.cmd_sem_espera_off")
                .withStyle(novo ? ChatFormatting.GREEN : ChatFormatting.RED));
        return 1;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && ativo(p)) zerar(p);
    }
}
