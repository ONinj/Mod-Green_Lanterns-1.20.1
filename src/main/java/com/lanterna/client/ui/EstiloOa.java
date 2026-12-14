package com.lanterna.client.ui;

import com.lanterna.LanternaMod;
import com.lanterna.client.ClientRingData;
import com.lanterna.client.hud.Hud;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 2.11.0 estilo "Cidadela de Oa" dos menus: vidro escuro sobre uma nebulosa que se move, com o símbolo da Tropa
 * girando devagar atrás e estrelas piscando. A cor segue a Tropa do jogador.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EstiloOa {
    private EstiloOa() {}

    public static final ResourceLocation NEVOA = LanternaMod.id("textures/gui/oa/nevoa.png");
    public static final ResourceLocation HALO = LanternaMod.id("textures/gui/oa/halo.png");
    public static final ResourceLocation SIMBOLO = LanternaMod.id("textures/gui/oa/simbolo.png");
    public static final ResourceLocation[] ESFERAS = {LanternaMod.id("textures/gui/oa/esfera_0.png"),
            LanternaMod.id("textures/gui/oa/esfera_1.png"), LanternaMod.id("textures/gui/oa/esfera_2.png")};

    /** A cor da Tropa do jogador (verde se ainda não tiver anel). */
    public static int cor() {
        int c = ClientRingData.color & 0xFFFFFF;
        return c == 0 ? 0x2BFF88 : c;
    }

    /** Se a tela aberta é do mod (os painéis viram vidro). */
    public static boolean ativo() {
        Screen s = Minecraft.getInstance().screen;
        return s != null && s.getClass().getName().startsWith("com.lanterna.");
    }

    @SubscribeEvent
    public static void aoFundo(ScreenEvent.BackgroundRendered e) {
        if (!e.getScreen().getClass().getName().startsWith("com.lanterna.")) return;
        fundo(e.getGuiGraphics(), e.getScreen().width, e.getScreen().height);
    }

    public static float tempo() {
        return (Util.getMillis() % 3_600_000L) / 1000f;
    }

    /** O fundo animado inteiro da tela. */
    public static void fundo(GuiGraphics g, int w, int h) {
        float t = tempo();
        int c = cor();
        g.fill(0, 0, w, h, 0xF204060B);
        RenderSystem.enableBlend();
        int[] cores = {c, Hud.mix(c, 0x000000, 0.45f), 0x3C78FF};
        float[] forca = {0.30f, 0.34f, 0.16f};
        for (int i = 0; i < 3; i++) {
            float gx = w * (0.3f + 0.25f * (float) Math.sin(t * 0.2f + i * 2));
            float gy = h * (0.5f + 0.3f * (float) Math.cos(t * 0.17f + i));
            int s = (int) (Math.max(w, h) * 1.05f);
            tingir(cores[i], forca[i]);
            g.blit(NEVOA, (int) gx - s / 2, (int) gy - s / 2, s, s, 0, 0, 128, 128, 128, 128);
        }
        // o símbolo da Tropa girando devagar
        int sz = (int) (Math.min(w, h) * 0.55f);
        g.pose().pushPose();
        g.pose().translate(w * 0.8f, h * 0.64f, 0);
        g.pose().mulPose(Axis.ZP.rotation(t * 0.15f));
        tingir(Hud.mix(c, 0xFFFFFF, 0.55f), 0.10f);
        g.blit(SIMBOLO, -sz / 2, -sz / 2, sz, sz, 0, 0, 128, 128, 128, 128);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        // estrelas
        for (int i = 0; i < 110; i++) {
            int x = (int) (hash(i * 3 + 1) * w), y = (int) (hash(i * 7 + 2) * h);
            float a = 0.2f + 0.45f * Math.abs((float) Math.sin(t * (0.6 + hash(i) * 0.8) + i));
            g.fill(x, y, x + 1, y + 1, Hud.argb(0xFFFFFF, (int) (a * 255)));
        }
    }

    public static void tingir(int rgb, float a) {
        RenderSystem.setShaderColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, a);
    }

    /** Painel de vidro escuro com borda clara fina e cantos arredondados. */
    public static void painel(GuiGraphics g, int x, int y, int w, int h, int cor, float alpha) {
        int a = (int) (alpha * 210);
        int topo = Hud.argb(Hud.mix(0x14281F, cor, 0.16f), a), base = Hud.argb(0x040A08, a);
        g.fillGradient(x + 1, y, x + w - 1, y + h, topo, base);
        g.fillGradient(x, y + 1, x + 1, y + h - 1, topo, base);
        g.fillGradient(x + w - 1, y + 1, x + w, y + h - 1, topo, base);
        int borda = Hud.argb(0xFFFFFF, (int) (alpha * 30));
        g.fill(x + 2, y, x + w - 2, y + 1, Hud.argb(Hud.mix(0xFFFFFF, cor, 0.4f), (int) (alpha * 70)));
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, borda);
        g.fill(x, y + 2, x + 1, y + h - 2, borda);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, borda);
    }

    /** Esfera 3D girando (para o mapa estelar e ícones de planeta). */
    public static void esfera(GuiGraphics g, int cx, int cy, int r, int cor, int variante, float giro, boolean halo) {
        RenderSystem.enableBlend();
        if (halo) {
            int hr = (int) (r * 1.7f) + 2;
            tingir(cor, 0.35f);
            g.blit(HALO, cx - hr, cy - hr, hr * 2, hr * 2, 0, 0, 128, 128, 128, 128);
        }
        int frame = Math.floorMod((int) (giro * 16), 16);
        tingir(Hud.mix(cor, 0xFFFFFF, 0.08f), 1f);
        g.blit(ESFERAS[Math.floorMod(variante, 3)], cx - r, cy - r, r * 2, r * 2, frame * 64, 0, 64, 64, 1024, 64);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    public static double hash(int n) {
        long x = n * 0x9E3779B97F4A7C15L;
        x ^= x >>> 31;
        x *= 0xBF58476D1CE4E5B9L;
        x ^= x >>> 29;
        return (x & 0xFFFFFF) / (double) 0x1000000;
    }
}
