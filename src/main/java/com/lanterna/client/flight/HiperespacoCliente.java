package com.lanterna.client.flight;

import com.lanterna.LanternaMod;
import com.lanterna.client.ClientRingData;
import com.lanterna.client.construct.EnergyShapes;
import com.lanterna.client.hud.Hud;
import com.lanterna.client.render.LanternaRenderTypes;
import com.lanterna.network.ModNetwork;
import com.lanterna.space.Hiperespaco;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * 0.61.7: o hiperespaço visto de dentro (o túnel de estrelas passando, como o salto das naves dos filmes) e de fora
 * (o rastro de luz gigante, de ponta a ponta). Quem controla a entrada é o ClientFlight (Ctrl+W no máximo, no espaço);
 * a saída é soltar o W.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HiperespacoCliente {
    public static boolean ativo;
    private static double limiteAtual;
    private static long desde;
    private static double vel;
    private static String preso;
    private static int pedidoSair;
    /** Para o teste automático. */
    public static double ultimaDistancia;
    /** A distância percorrida até agora (para o teste). */
    public static double distanciaAgora() { var mc = Minecraft.getInstance(); return mc.level == null ? 0 : vel * (mc.level.getGameTime() - desde); }

    // ===================== entrada e saída =====================

    /** Chamado pelo ClientFlight quando a carga da hiperpropulsão completa no espaço. */
    static void entrar(Vec3 dir, double velocidade, double limite) {
        if (ativo) return;
        limiteAtual = limite;
        ativo = true;
        vel = velocidade;
        preso = null;
        pedidoSair = 0;
        var mc = Minecraft.getInstance();
        desde = mc.level == null ? 0 : mc.level.getGameTime();
        ModNetwork.sendToServer(new Hiperespaco.Pedido(true, dir.x, dir.y, dir.z, velocidade, limite));
        HyperEffects.flash(1f);
        if (mc.player != null) mc.player.playSound(SoundEvents.BEACON_POWER_SELECT, 1f, 0.5f);
    }

    /** A cada tick do voo enquanto está no hiperespaço: quer continuar (segurando W)? */
    static void tick(boolean querContinuar) {
        if (!ativo) return;
        if (!querContinuar && --pedidoSair <= 0) {
            ModNetwork.sendToServer(new Hiperespaco.Pedido(false, 0, 0, 0, 0, 0));
            pedidoSair = 20;
        }
    }

    public static void estado(Hiperespaco.Estado m) {
        var mc = Minecraft.getInstance();
        if (m.ativo()) {
            preso = m.preso();
            if (preso != null && mc.player != null)
                mc.player.displayClientMessage(Component.translatable("hiper.lanterna.preso"), true);
            return;
        }
        if (ativo) {
            ativo = false;
            ultimaDistancia = m.dist();
            HyperEffects.flash(0.8f);
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.BEACON_DEACTIVATE, 1f, 1.3f);
                ClientFlight.saiuDoHiperespaco();
            }
        }
    }

    // ===================== o rastro (visto de fora) =====================

    private record RastroInfo(Vec3 inicio, Vec3 dir, double vel, long t0, int cor, double fim, long fimEm) {}
    private static final Map<Integer, RastroInfo> RASTROS = new HashMap<>();

    public static void rastro(Hiperespaco.Rastro m) {
        var mc = Minecraft.getInstance();
        long agora = mc.level == null ? 0 : mc.level.getGameTime();
        RASTROS.put(m.jogador(), new RastroInfo(m.inicio(), m.dir(), m.vel(), m.t0(), m.cor(), m.fim(), m.fim() < 0 ? -1 : agora));
    }

    @SubscribeEvent
    public static void desenharRastros(RenderLevelStageEvent e) {
        if (RASTROS.isEmpty() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().equals(com.lanterna.space.SpaceBodies.SPACE)) { RASTROS.clear(); return; }
        long agora = mc.level.getGameTime();
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        var pose = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(LanternaRenderTypes.BRILHO);
        RASTROS.values().removeIf(r -> r.fimEm >= 0 && agora - r.fimEm > 160);
        for (RastroInfo r : RASTROS.values()) {
            double comp = r.fim >= 0 ? r.fim : r.vel * (agora + pt - r.t0);
            float some = r.fimEm < 0 ? 1f : 1f - Mth.clamp((agora + pt - r.fimEm) / 160f, 0, 1);
            Vec3 a = r.inicio.add(0, 0.9, 0).subtract(cam), b = r.inicio.add(0, 0.9, 0).add(r.dir.scale(comp)).subtract(cam);
            float pulso = 0.85f + 0.15f * Mth.sin((agora + pt) * 0.5f);
            // núcleo claro, luz da Tropa em volta e um halo largo
            EnergyShapes.tube(pose, vc, a, b, 0.5f, 0.5f, EnergyShapes.clarear(r.cor, 0.7f), 0.9f * some * pulso, 6);
            EnergyShapes.tube(pose, vc, a, b, 1.6f, 1.6f, r.cor, 0.45f * some, 8);
            EnergyShapes.tube(pose, vc, a, b, 4.5f, 4.5f, r.cor, 0.14f * some, 8);
        }
        buf.endBatch(LanternaRenderTypes.BRILHO);
    }

    // ===================== o túnel (visto de dentro) =====================

    private static final int ESTRELAS = 320;
    private static final float[] ANG = new float[ESTRELAS], FASE = new float[ESTRELAS], CORK = new float[ESTRELAS];
    static {
        var r = new java.util.Random(42);
        for (int i = 0; i < ESTRELAS; i++) { ANG[i] = r.nextFloat() * Mth.TWO_PI; FASE[i] = r.nextFloat(); CORK[i] = r.nextFloat(); }
    }

    @SubscribeEvent
    public static void tunel(RenderGuiEvent.Post e) {
        if (!ativo) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float t = mc.level.getGameTime() - desde + e.getPartialTick();
        float entrada = Mth.clamp(t / 18f, 0, 1);   // no salto, as estrelas se esticam
        int cor = ClientRingData.hasRing ? ClientRingData.color : 0x80C0FF;
        float cr = ((cor >> 16) & 255) / 255f, cg = ((cor >> 8) & 255) / 255f, cb = (cor & 255) / 255f;
        // o fundo: azul profundo, mais claro no centro (o "fim" do túnel)
        g.fill(0, 0, w, h, 0xF0040612);
        float cx = w / 2f, cy = h / 2f, diag = Mth.sqrt(cx * cx + cy * cy);
        Matrix4f m = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // o brilho do fundo do túnel
        for (int k = 0; k < 24; k++) {
            float a0 = k * Mth.TWO_PI / 24, a1 = (k + 1) * Mth.TWO_PI / 24, rr = diag * 0.22f;
            bb.vertex(m, cx, cy, 0).color(0.8f + cr * 0.2f, 0.85f + cg * 0.15f, 1f, 0.55f).endVertex();
            bb.vertex(m, cx + Mth.cos(a0) * rr, cy + Mth.sin(a0) * rr, 0).color(cr, cg, cb, 0f).endVertex();
            bb.vertex(m, cx + Mth.cos(a1) * rr, cy + Mth.sin(a1) * rr, 0).color(cr, cg, cb, 0f).endVertex();
            bb.vertex(m, cx, cy, 0).color(0.8f, 0.85f, 1f, 0.55f).endVertex();
        }
        // as estrelas passando: cada uma vem do centro e acelera para a borda, virando um risco
        for (int i = 0; i < ESTRELAS; i++) {
            float z = 1f - ((t * 0.035f + FASE[i]) % 1f);          // 1 = longe, 0 = passando por você
            float r1 = diag * 0.04f / Math.max(0.03f, z);
            float r0 = diag * 0.04f / Math.max(0.03f, z + 0.03f + 0.25f * entrada * (1 - z));
            if (r0 > diag * 1.2f) continue;
            float br = Mth.clamp(1.2f - z, 0, 1);
            float ax = Mth.cos(ANG[i] + t * 0.004f), ay = Mth.sin(ANG[i] + t * 0.004f);
            float px = -ay, py = ax, lw = 0.4f + 1.6f * (1 - z);
            float sr = CORK[i] < 0.3f ? cr : 0.85f, sg = CORK[i] < 0.3f ? cg : 0.9f, sb = CORK[i] < 0.3f ? cb : 1f;
            bb.vertex(m, cx + ax * r0 - px * lw * 0.3f, cy + ay * r0 - py * lw * 0.3f, 0).color(sr, sg, sb, 0f).endVertex();
            bb.vertex(m, cx + ax * r0 + px * lw * 0.3f, cy + ay * r0 + py * lw * 0.3f, 0).color(sr, sg, sb, 0f).endVertex();
            bb.vertex(m, cx + ax * r1 + px * lw, cy + ay * r1 + py * lw, 0).color(sr, sg, sb, br).endVertex();
            bb.vertex(m, cx + ax * r1 - px * lw, cy + ay * r1 - py * lw, 0).color(sr, sg, sb, br).endVertex();
        }
        // as paredes do túnel: anéis de luz da Tropa passando
        for (int k = 0; k < 7; k++) {
            float z = 1f - ((t * 0.02f + k / 7f) % 1f);
            float rr = diag * 0.1f / Math.max(0.05f, z);
            if (rr > diag * 1.5f) continue;
            float al = 0.18f * Mth.clamp(1.1f - z, 0, 1);
            float lw = 2 + 10 * (1 - z);
            for (int s = 0; s < 32; s++) {
                float a0 = s * Mth.TWO_PI / 32, a1 = (s + 1) * Mth.TWO_PI / 32;
                bb.vertex(m, cx + Mth.cos(a0) * rr, cy + Mth.sin(a0) * rr, 0).color(cr, cg, cb, al).endVertex();
                bb.vertex(m, cx + Mth.cos(a1) * rr, cy + Mth.sin(a1) * rr, 0).color(cr, cg, cb, al).endVertex();
                bb.vertex(m, cx + Mth.cos(a1) * (rr + lw), cy + Mth.sin(a1) * (rr + lw), 0).color(cr, cg, cb, 0).endVertex();
                bb.vertex(m, cx + Mth.cos(a0) * (rr + lw), cy + Mth.sin(a0) * (rr + lw), 0).color(cr, cg, cb, 0).endVertex();
            }
        }
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.defaultBlendFunc();
        // o painel: distância e como sair
        double dist = vel * t;
        if (limiteAtual > 0) dist = Math.min(dist, limiteAtual);
        Component l1 = Component.translatable("hiper.lanterna.hud", String.format("%,d", (long) dist), String.format("%,d", (long) (vel * 20)));
        Component l2 = Component.translatable(preso != null ? "hiper.lanterna.preso" : "hiper.lanterna.como_piloto");
        Hud.textCenter(g, Hud.bold(l1), w / 2, h - 46, 0xFFFFFFFF);
        Hud.textCenter(g, Hud.body(l2), w / 2, h - 34, preso != null ? 0xFFFFB060 : 0xFFB8C8D8);
    }

    private HiperespacoCliente() {}
}
