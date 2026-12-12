package com.lanterna.tradutor.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/** Ponte com o comunicador (F4) do New Lanterns, que é opcional: só por reflexão. */
final class Ligacao {
    private static Method parceiros;
    private static boolean tentou;

    @SuppressWarnings("unchecked")
    static List<UUID> parceiros(ServerPlayer p) {
        if (!tentou) {
            tentou = true;
            if (ModList.get().isLoaded("lanterna")) try {
                parceiros = Class.forName("com.lanterna.voz.Ligacoes").getMethod("parceiros", UUID.class);
            } catch (Throwable ignored) {}
        }
        if (parceiros == null) return List.of();
        try { return (List<UUID>) parceiros.invoke(null, p.getUUID()); } catch (Throwable e) { return List.of(); }
    }

    private Ligacao() {}
}
