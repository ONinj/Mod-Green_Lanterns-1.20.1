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
    public static final ResourceLocation PLANETA_GRANDE = LanternaMod.id("textures/gui/oa/planeta_grande.png");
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

    /** Variações do mesmo estilo: cada grupo de telas ganha um elemento próprio atrás do vidro. */
    public enum Variante { NEBULOSA, ANEL, PLANETA, ORBITAS, AURORA, FORJA, BATERIA }

    public static Variante variante() {
        Screen s = Minecraft.getInstance().screen;
        String n = s == null ? "" : s.getClass().getSimpleName();
        return switch (n) {
            case "LanternScreen", "PerfilScreen", "BauScreen", "TelaTradutor" -> Variante.ANEL;
            case "PortalScreen", "GuildaMenuScreen", "GuildaScreen", "QuadroScreen", "ComunicadorScreen" -> Variante.PLANETA;
            case "EntidadesScreen", "EmocoesScreen", "ArvoreScreen", "DesafiosScreen" -> Variante.ORBITAS;
            case "GuiaScreen", "JournalScreen" -> Variante.AURORA;
            case "OficinaScreen", "SimboloScreen", "ClientTecnicas", "LigacaoScreen" -> Variante.FORJA;
            case "JuramentoScreen" -> Variante.BATERIA;
            default -> Variante.NEBULOSA;
        };
    }

    /** O fundo animado inteiro da tela. */
    public static void fundo(GuiGraphics g, int w, int h) {
        fundo(g, w, h, variante());
    }

    public static void fundo(GuiGraphics g, int w, int h, Variante v) {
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
        RenderSystem.setShaderColor(1, 1, 1, 1);
        switch (v) {
            case NEBULOSA -> simbolo(g, w * 0.8f, h * 0.64f, Math.min(w, h) * 0.55f, t * 0.15f, c, 0.10f);
            case ANEL -> {
                // o símbolo grande atrás do painel, com um anel de luz respirando em volta
                simbolo(g, w * 0.5f, h * 0.5f, Math.min(w, h) * 0.95f, t * 0.05f, c, 0.07f);
                float r = Math.min(w, h) * (0.47f + 0.015f * (float) Math.sin(t * 1.2f));
                arco(g, w * 0.5f, h * 0.5f, r, 0, 6.2832f, Hud.argb(c, 40));
            }
            case PLANETA -> {
                // um planeta enorme nascendo no canto de baixo, girando devagar
                int r = (int) (Math.min(w, h) * 0.55f);
                int px = (int) (w * 0.9f), py = (int) (h + r * 0.45f);
                RenderSystem.enableBlend();
                int hr = (int) (r * 1.5f);
                tingir(c, 0.30f);
                g.blit(HALO, px - hr, py - hr, hr * 2, hr * 2, 0, 0, 128, 128, 128, 128);
                tingir(Hud.mix(c, 0x203040, 0.45f), 1f);
                g.blit(PLANETA_GRANDE, px - r, py - r, r * 2, r * 2, 0, 0, 256, 256, 256, 256);
                RenderSystem.setShaderColor(1, 1, 1, 1);
                simbolo(g, w * 0.12f, h * 0.2f, Math.min(w, h) * 0.22f, -t * 0.2f, c, 0.08f);
            }
            case ORBITAS -> {
                // órbitas finas com luzes girando, como um mapa de forças
                float cx = w * 0.5f, cy = h * 0.55f;
                for (int i = 0; i < 4; i++) {
                    float r = Math.min(w, h) * (0.22f + i * 0.11f);
                    arco(g, cx, cy, r, 0, 6.2832f, Hud.argb(c, 26 - i * 4));
                    float a = t * (0.35f - i * 0.07f) + i * 1.7f;
                    int px = (int) (cx + Math.cos(a) * r), py = (int) (cy + Math.sin(a) * r);
                    esfera(g, px, py, 3 + i, Hud.mix(c, 0xFFFFFF, 0.3f), i, t * 0.1f, true);
                }
            }
            case AURORA -> {
                // faixas de aurora correndo de lado
                for (int b = 0; b < 3; b++) {
                    int base = (int) (h * (0.2f + b * 0.27f));
                    for (int x = 0; x < w; x += 2) {
                        float o = (float) Math.sin(x * 0.012f + t * (0.5f + b * 0.2f) + b) * h * 0.05f;
                        int alt = (int) (10 + 8 * Math.sin(x * 0.03f + t + b));
                        g.fillGradient(x, base + (int) o - alt, x + 2, base + (int) o + alt, Hud.argb(c, 0), Hud.argb(b == 1 ? 0x3C78FF : c, 30));
                    }
                }
            }
            case FORJA -> {
                // grade de construto e faíscas subindo
                int passo = 24;
                int off = (int) (t * 6) % passo;
                for (int x = -passo + off; x < w; x += passo) g.fill(x, 0, x + 1, h, Hud.argb(c, 10));
                for (int y = -passo + off; y < h; y += passo) g.fill(0, y, w, y + 1, Hud.argb(c, 10));
                for (int i = 0; i < 40; i++) {
                    float vel = 0.03f + (float) hash(i * 5) * 0.06f;
                    float y = (float) (((hash(i * 9) - t * vel) % 1 + 1) % 1) * h;
                    int x = (int) (hash(i * 13) * w);
                    int a = (int) (40 + 160 * (1 - y / h));
                    g.fill(x, (int) y, x + 1, (int) y + 2, Hud.argb(Hud.mix(c, 0xFFFFFF, 0.4f), a));
                }
            }
            case BATERIA -> {
                // a luz da Bateria pulsando embaixo
                float p = 0.6f + 0.4f * (float) Math.sin(t * 2.2f);
                RenderSystem.enableBlend();
                int s2 = (int) (Math.max(w, h) * 0.9f);
                tingir(c, 0.45f * p);
                g.blit(HALO, w / 2 - s2 / 2, h - s2 / 3, s2, s2, 0, 0, 128, 128, 128, 128);
                RenderSystem.setShaderColor(1, 1, 1, 1);
                simbolo(g, w * 0.5f, h * 0.5f, Math.min(w, h) * 0.6f, 0, c, 0.05f + 0.04f * p);
            }
        }
        // estrelas
        for (int i = 0; i < 110; i++) {
            int x = (int) (hash(i * 3 + 1) * w), y = (int) (hash(i * 7 + 2) * h);
            float a = 0.2f + 0.45f * Math.abs((float) Math.sin(t * (0.6 + hash(i) * 0.8) + i));
            g.fill(x, y, x + 1, y + 1, Hud.argb(0xFFFFFF, (int) (a * 255)));
        }
    }

    private static void simbolo(GuiGraphics g, float x, float y, float tam, float giro, int c, float a) {
        RenderSystem.enableBlend();
        int sz = (int) tam;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotation(giro));
        tingir(Hud.mix(c, 0xFFFFFF, 0.55f), a);
        g.blit(SIMBOLO, -sz / 2, -sz / 2, sz, sz, 0, 0, 128, 128, 128, 128);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** Arco fino de pontos (órbitas, anéis). */
    public static void arco(GuiGraphics g, float cx, float cy, float r, float de, float ate, int argb) {
        int n = Math.max(24, (int) (r * (ate - de) / 2));
        for (int i = 0; i < n; i++) {
            double a = de + (ate - de) * i / n;
            int x = (int) (cx + Math.cos(a) * r), y = (int) (cy + Math.sin(a) * r);
            g.fill(x, y, x + 1, y + 1, argb);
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
