package com.lanterna.client.fonte;

import com.lanterna.LanternaMod;
import com.lanterna.client.ClientRingData;
import com.lanterna.client.construct.EnergyShapes;
import com.lanterna.client.hud.Hud;
import com.lanterna.client.render.LanternaRenderTypes;
import com.lanterna.fonte.Fonte;
import com.lanterna.fonte.FontePackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * A Fonte no cliente: painel da Pressão e do Banho de Luz (dentro da Fonte) e a aura da sobrecarga — chamas de luz
 * na cor da Tropa subindo em volta do corpo, um halo pulsando e faíscas, visível para todo mundo.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientFonte {
    public static int pressao, banho, sobrecarga, essencia;
    public static boolean emFonte, bloqueado;
    /** Nós da Árvore da Luz do anel em uso e Tropas com Selo da Fonte. */
    public static java.util.Set<String> nos = new java.util.HashSet<>(), selos = new java.util.HashSet<>();

    public static boolean tem(String no) { return nos.contains(no); }

    private record AuraInfo(int cor, long ate, float tinta) {}

    /** Esse jogador está com a aura de chama (banhado pela luz)? */
    public static boolean temAura(int id) { return AURAS.containsKey(id); }
    public static int corAura(int id) { AuraInfo a = AURAS.get(id); return a == null ? -1 : a.cor; }
    /** Quanto o corpo fica pintado da cor da Tropa (banho na Bateria Central). */
    public static float tinta(int id) { AuraInfo a = AURAS.get(id); return a == null ? 0 : a.tinta; }

    private static final Map<Integer, AuraInfo> AURAS = new HashMap<>();

    public static void estado(FontePackets.Estado m) {
        pressao = m.pressao();
        banho = m.banho();
        sobrecarga = m.sobrecarga();
        emFonte = m.emFonte();
        bloqueado = m.bloqueado();
        essencia = m.essencia();
        nos = new java.util.HashSet<>(java.util.Arrays.asList(m.nos().split(",")));
        nos.remove("");
        selos = new java.util.HashSet<>(java.util.Arrays.asList(m.selos().split(",")));
        selos.remove("");
    }

    public static void aura(FontePackets.Aura m) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (m.ligada()) AURAS.put(m.entidade(), new AuraInfo(m.cor(), mc.level.getGameTime() + 120, m.tinta()));
        else AURAS.remove(m.entidade());
    }

    // ===================== HUD =====================

    public static final IGuiOverlay HUD = (gui, g, pt, w, h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || !emFonte) return;
        int cor = ClientRingData.color;
        int pw = 150, x = w - pw - 8, y = 8;
        Hud.panel(g, x, y, pw, 46, cor, 0.9f);
        float p = Math.min(1f, pressao / (float) Fonte.PRESSAO_MAX);
        boolean perigo = p >= 0.9f;
        boolean pisca = mc.level != null && (mc.level.getGameTime() / 8) % 2 == 0;
        g.drawString(mc.font, Hud.bold(Component.translatable("hud.lanterna.fonte.pressao")), x + 8, y + 6, 0xFFE8EEF2, false);
        Hud.textRight(g, Hud.body(Component.literal(Math.round(p * 100) + "%  ·  " + tempo(Fonte.PRESSAO_MAX - pressao))), x + pw - 8, y + 6,
                perigo && pisca ? 0xFFFF5050 : 0xFFB8C4CC);
        Hud.bar(g, x + 8, y + 16, pw - 16, 4, p, perigo ? 0xFF4040 : Hud.mix(cor, 0xFF5040, Mth.clamp((p - 0.5f) * 2f, 0, 1)), true);
        float b = Math.min(1f, banho / (float) Fonte.BANHO);
        g.drawString(mc.font, Hud.bold(Component.translatable("hud.lanterna.fonte.banho")), x + 8, y + 26, 0xFFE8EEF2, false);
        Component bt = b >= 1f ? Component.translatable("hud.lanterna.fonte.banho_ok") : Component.literal(tempo(Fonte.BANHO - banho));
        Hud.textRight(g, Hud.body(bt), x + pw - 8, y + 26, b >= 1f ? Hud.argb(cor, 255) : 0xFFB8C4CC);
        Hud.bar(g, x + 8, y + 36, pw - 16, 4, b, b >= 1f ? EnergyShapes.clarear(cor, 0.5f) : cor, false);
    };

    private static String tempo(int ticks) {
        int s = Math.max(0, ticks / 20);
        return s >= 3600 ? String.format("%dh%02d", s / 3600, (s / 60) % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    /** Barra extra da sobrecarga por cima da barra do anel (chamada pelo HUD do anel). */
    public static void barraSobrecarga(GuiGraphics g, int x, int y, int w, int max, int cor) {
        if (sobrecarga <= 0) return;
        float f = Math.min(1f, sobrecarga / (max * Fonte.SOBRECARGA));
        long t = System.currentTimeMillis();
        int brilho = Hud.argb(EnergyShapes.clarear(cor, 0.55f + 0.2f * Mth.sin(t / 180f)), 255);
        g.fill(x, y - 2, x + Math.round(w * f), y, brilho);
    }

    // ===================== Aura =====================

    private static final net.minecraft.resources.ResourceLocation BRANCO = LanternaMod.id("textures/misc/branco.png");

    /**
     * 0.61.2: a aura de quem está banhado pela luz é o mesmo halo da aura normal (o contorno desfocado), mas no formato
     * de uma chama grande em volta do corpo, como a aura dos guerreiros dos desenhos: larga nos ombros, fechando sob os
     * pés e subindo em línguas pontudas acima da cabeça, que tremulam. É desenhada no mesmo lugar do contorno (o halo),
     * então tem o mesmo brilho, a mesma borda forte e o mesmo meio transparente.
     */
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Post e) {
        Player p = e.getEntity();
        AuraInfo a = AURAS.get(p.getId());
        if (a == null || p.isInvisible()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.getGameTime() > a.ate) { AURAS.remove(p.getId()); VENTO.remove(p.getId()); return; }
        float t = p.tickCount + e.getPartialTick();
        var obs = mc.renderBuffers().outlineBufferSource();
        obs.setColor((a.cor >> 16) & 255, (a.cor >> 8) & 255, a.cor & 255, 255);
        VertexConsumer vc = obs.getBuffer(net.minecraft.client.renderer.RenderType.outline(BRANCO));
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        float s = p.getBbHeight() / 1.8f;
        var m = pose.last().pose();
        // 1.0.3: a chama segue o corpo (deitada no voo) e tem física: o vento a estica para trás e ela balança
        float pt = e.getPartialTick();
        float tilt = com.lanterna.client.flight.ClientFlight.tilt(p, pt);
        float ang = Math.abs(tilt) > 0.001f ? tilt * (-90f - com.lanterna.client.flight.ClientFlight.pitchCorpo(p, pt)) : 0f;
        float yaw = com.lanterna.client.flight.ClientFlight.yawCorpo(p, pt);
        org.joml.Quaternionf q = new org.joml.Quaternionf().rotationY((float) Math.toRadians(180f - yaw))
                .rotateX((float) Math.toRadians(ang)).rotateY((float) Math.toRadians(com.lanterna.client.flight.ClientFlight.bank(p, pt)));
        org.joml.Vector3f U = q.transform(new org.joml.Vector3f(0, 1, 0));
        float piv = 0.9f * s;
        // o lado da lâmina: de frente para a câmera, em volta do eixo do corpo
        var cam = mc.gameRenderer.getMainCamera().getPosition();
        org.joml.Vector3f olhar = new org.joml.Vector3f((float) (Mth.lerp(pt, p.xo, p.getX()) - cam.x),
                (float) (Mth.lerp(pt, p.yo, p.getY()) + piv - cam.y), (float) (Mth.lerp(pt, p.zo, p.getZ()) - cam.z));
        org.joml.Vector3f S = new org.joml.Vector3f(U).cross(olhar);
        if (S.lengthSquared() < 1e-6f) S = mc.gameRenderer.getMainCamera().getLeftVector().mul(-1, new org.joml.Vector3f());
        S.normalize();
        float[] vt = VENTO.get(p.getId());
        org.joml.Vector3f w = vt == null ? new org.joml.Vector3f()
                : new org.joml.Vector3f(Mth.lerp(pt, vt[6], vt[0]), Mth.lerp(pt, vt[7], vt[1]), Mth.lerp(pt, vt[8], vt[2]));
        float wl = w.length();
        org.joml.Vector3f wd = wl > 1e-4f ? new org.joml.Vector3f(w).div(wl) : new org.joml.Vector3f();
        java.util.List<float[]> pts = new java.util.ArrayList<>();
        // embaixo: um arco curto fechando sob os pés
        for (int i = 0; i <= 8; i++) {
            double f = -Math.PI + Math.PI * i / 8;
            pts.add(new float[]{(float) (0.42 * Math.cos(f)), (float) (0.16 + 0.24 * Math.sin(f))});
        }
        // lado direito subindo, rente ao corpo, abrindo um pouco até os ombros e ondulando de leve
        for (int i = 1; i <= 7; i++) {
            float y = 0.16f + 1.44f * i / 7;
            float x = 0.42f + 0.1f * Mth.sin(Mth.HALF_PI * Math.min(1f, (y - 0.16f) / 1.25f)) + 0.02f * Mth.sin(t * 0.3f + y * 6);
            pts.add(new float[]{x, y});
        }
        // em cima: uma cúpula em volta da cabeça com línguas curtas e finas que tremulam devagar
        int K = 9;
        for (int k = 0; k < K; k++) {
            float xm = 0.52f - 1.04f * (k + 0.5f) / K, x1 = 0.52f - 1.04f * (k + 1f) / K;
            float bm = 1.6f + 0.42f * (1 - (xm / 0.52f) * (xm / 0.52f)), b1 = 1.6f + 0.42f * (1 - (x1 / 0.52f) * (x1 / 0.52f));
            float alto = (0.1f + 0.3f * Mth.cos(Mth.PI * (k + 0.5f - K / 2f) / K)) * (0.6f + 0.4f * Mth.sin(t * 0.27f + k * 2.3f));
            float lado = 0.035f * Mth.sin(t * 0.19f + k * 1.3f);
            pts.add(new float[]{xm + lado, bm + alto});
            if (k < K - 1) pts.add(new float[]{x1, b1 + 0.03f * Mth.sin(t * 0.35f + k)});
        }
        // lado esquerdo descendo
        for (int i = 7; i >= 1; i--) {
            float y = 0.16f + 1.44f * i / 7;
            float x = 0.42f + 0.1f * Mth.sin(Mth.HALF_PI * Math.min(1f, (y - 0.16f) / 1.25f)) + 0.02f * Mth.sin(t * 0.27f + y * 5 + 2);
            pts.add(new float[]{-x, y});
        }
        // do 2D da chama (x de lado, y para cima do corpo) para o mundo, com o vento
        org.joml.Vector3f centro = new org.joml.Vector3f(0, piv, 0).add(new org.joml.Vector3f(U).mul((1.0f - 0.9f) * s));
        java.util.List<org.joml.Vector3f> mundo = new java.util.ArrayList<>();
        for (float[] p2 : pts) {
            org.joml.Vector3f P = new org.joml.Vector3f(0, piv, 0).add(new org.joml.Vector3f(S).mul(p2[0] * s)).add(new org.joml.Vector3f(U).mul((p2[1] - 0.9f) * s));
            org.joml.Vector3f d = new org.joml.Vector3f(P).sub(centro);
            float dist = d.length();
            if (wl > 1e-4f && dist > 1e-4f) {
                // as pontas a favor do vento esticam mais; as contra o vento quase não mexem
                float a2 = d.dot(wd) / dist;
                float peso = (float) Math.pow(Math.min(1.4f, dist / 1.1f), 1.3) * (0.25f + 0.75f * Math.max(0, a2));
                P.add(new org.joml.Vector3f(w).mul(peso));
                // um tremor de lado, mais forte quanto mais rápido
                float k = Math.min(1f, wl) * peso;
                P.add(new org.joml.Vector3f(S).mul(k * (0.1f * Mth.sin(t * 0.9f + p2[1] * 7f) + 0.05f * Mth.sin(t * 1.7f - p2[0] * 11f))));
                P.add(new org.joml.Vector3f(U).mul(k * 0.06f * Mth.sin(t * 1.3f + p2[0] * 9f)));
            }
            mundo.add(P);
        }
        org.joml.Vector3f C = new org.joml.Vector3f(centro).add(new org.joml.Vector3f(w).mul(0.15f));
        for (int i = 0; i < mundo.size(); i++) {
            org.joml.Vector3f p0 = mundo.get(i), p1 = mundo.get((i + 1) % mundo.size());
            // os dois lados (a chama é uma lâmina virada para a câmera)
            v(vc, m, C); v(vc, m, p0); v(vc, m, p1); v(vc, m, p1);
            v(vc, m, C); v(vc, m, p1); v(vc, m, p0); v(vc, m, p0);
        }
        // o recheio: um véu de luz bem fraco por dentro da chama, mais forte perto da borda
        VertexConsumer gl = e.getMultiBufferSource().getBuffer(LanternaRenderTypes.BRILHO);
        float r = ((a.cor >> 16) & 255) / 255f, g = ((a.cor >> 8) & 255) / 255f, b = (a.cor & 255) / 255f;
        for (int i = 0; i < mundo.size(); i++) {
            org.joml.Vector3f p0 = mundo.get(i), p1 = mundo.get((i + 1) % mundo.size());
            for (int lado = 0; lado < 2; lado++) {
                org.joml.Vector3f q0 = lado == 0 ? p0 : p1, q1 = lado == 0 ? p1 : p0;
                gl.vertex(m, C.x, C.y, C.z).color(r, g, b, 0f).uv(0, 0).endVertex();
                gl.vertex(m, q0.x, q0.y, q0.z).color(r, g, b, 0.09f).uv(0, 0).endVertex();
                gl.vertex(m, q1.x, q1.y, q1.z).color(r, g, b, 0.09f).uv(0, 0).endVertex();
                gl.vertex(m, q1.x, q1.y, q1.z).color(r, g, b, 0.09f).uv(0, 0).endVertex();
            }
        }
        pose.popPose();
    }

    private static void v(VertexConsumer vc, org.joml.Matrix4f m, org.joml.Vector3f p) {
        vc.vertex(m, p.x, p.y, p.z).color(255, 255, 255, 255).uv(0.5f, 0.5f).endVertex();
    }

    /** O vento de cada aura: deslocamento das pontas (x,y,z), velocidade da mola (x,y,z) e o deslocamento do tick anterior. */
    private static final Map<Integer, float[]> VENTO = new HashMap<>();
    /** Quanto o vento estica a chama, no máximo (blocos). */
    private static final float VENTO_MAX = 1.6f;

    /** A mola do vento: puxa para trás do movimento, passa um pouco do ponto e volta (balança). */
    private static void vento(net.minecraft.world.entity.Entity ent) {
        float[] v = VENTO.computeIfAbsent(ent.getId(), k -> new float[9]);
        float mx = (float) (ent.getX() - ent.xo), my = (float) (ent.getY() - ent.yo), mz = (float) (ent.getZ() - ent.zo);
        // o vento é contra o movimento; a chama também sobe um pouco sozinha quando está parada (no mundo)
        float tx = -mx * 0.9f, ty = -my * 0.9f, tz = -mz * 0.9f;
        float tl = Mth.sqrt(tx * tx + ty * ty + tz * tz);
        if (tl > VENTO_MAX) { float k = VENTO_MAX / tl; tx *= k; ty *= k; tz *= k; }
        // um sopro leve, mesmo parado
        float t = ent.tickCount;
        tx += 0.04f * Mth.sin(t * 0.21f + ent.getId());
        tz += 0.04f * Mth.cos(t * 0.17f + ent.getId());
        v[6] = v[0]; v[7] = v[1]; v[8] = v[2];
        float[] alvo = {tx, ty, tz};
        for (int i = 0; i < 3; i++) {
            v[3 + i] = (v[3 + i] + (alvo[i] - v[i]) * 0.28f) * 0.72f;
            v[i] += v[3 + i];
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused() || AURAS.isEmpty()) return;
        for (var en : AURAS.entrySet()) {
            var ent = mc.level.getEntity(en.getKey());
            if (ent == null) continue;
            vento(ent);
            // em primeira pessoa, as partículas da própria aura ficariam na frente da câmera
            if (ent == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            int c = en.getValue().cor;
            var r = mc.level.random;
            // faíscas de luz que sobem devagar e se desfazem
            if (r.nextInt(3) != 0) continue;
            mc.level.addParticle(com.lanterna.particle.GlowOrbOptions.of(c, 0.12f + r.nextFloat() * 0.1f),
                    ent.getX() + (r.nextDouble() - 0.5) * 0.7, ent.getY() + 0.6 + r.nextDouble() * ent.getBbHeight() * 0.8,
                    ent.getZ() + (r.nextDouble() - 0.5) * 0.7, (r.nextDouble() - 0.5) * 0.01, 0.025 + r.nextDouble() * 0.02, (r.nextDouble() - 0.5) * 0.01);
        }
    }

    private ClientFonte() {}
}
