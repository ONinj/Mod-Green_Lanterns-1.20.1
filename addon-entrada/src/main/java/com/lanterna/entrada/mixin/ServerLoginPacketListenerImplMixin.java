package com.lanterna.entrada.mixin;

import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * O servidor espera até 1 minuto (1200 ticks) para o jogador terminar de entrar, em vez de 30 segundos (600 ticks).
 * Com muitos mods, a troca de informações da entrada passava dos 30 segundos e o jogador era expulso com
 * "Took too long to log in".
 */
@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 600))
    private int lanterna$tempoDeEntrada(int original) {
        return 1200;
    }
}
