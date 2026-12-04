package com.lanterna.mixin;

import com.lanterna.client.flight.Autopilot;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Com o piloto automático ligado, o anel é quem aponta a direção (o mouse não vira o jogador). */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void lanterna$autopilotSteers(LocalPlayer player, double yaw, double pitch) {
        // 1.0.3: no túnel do hiperespaço o mouse vira só a câmera (o rumo do salto não muda)
        if (com.lanterna.client.flight.HiperespacoCliente.ativo) { player.turn(yaw, pitch); return; }
        if (!Autopilot.active() && !com.lanterna.client.morte.ClienteFrenesi.ativo()) player.turn(yaw, pitch);
    }
}
