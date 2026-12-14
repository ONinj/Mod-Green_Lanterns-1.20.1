package com.lanterna.mixin;

import com.lanterna.client.hud.Hud;
import com.lanterna.client.ui.EstiloOa;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 2.11.0: nas telas do mod, os botões comuns viram botões de vidro no estilo da Cidadela de Oa. */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void lanterna$vidro(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (!EstiloOa.ativo()) return;
        AbstractButton b = (AbstractButton) (Object) this;
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
        int c = EstiloOa.cor();
        boolean on = b.active, hov = on && b.isHoveredOrFocused();
        int topo = Hud.argb(Hud.mix(0x12241C, c, hov ? 0.38f : 0.14f), on ? 215 : 120);
        int base = Hud.argb(Hud.mix(0x050C09, c, hov ? 0.18f : 0.04f), on ? 215 : 120);
        g.fillGradient(x + 1, y, x + w - 1, y + h, topo, base);
        g.fillGradient(x, y + 1, x + 1, y + h - 1, topo, base);
        g.fillGradient(x + w - 1, y + 1, x + w, y + h - 1, topo, base);
        g.fill(x + 2, y, x + w - 2, y + 1, Hud.argb(Hud.mix(0xFFFFFF, c, 0.4f), on ? (hov ? 150 : 60) : 25));
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, Hud.argb(hov ? c : 0xFFFFFF, hov ? 230 : 28));
        b.renderString(g, Minecraft.getInstance().font, on ? (hov ? 0xFFFFFFFF : 0xFFDDEEE6) : 0xFF707A76);
        ci.cancel();
    }
}
