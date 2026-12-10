package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * As entidades emocionais em luz (CriaturasLuz) fora da prisão: a vitrine dos testes e o /lantern entity.
 * 0.62: saíram os modelos antigos de cubos (GeckoLib) que nadavam dentro das Baterias e na cela antiga.
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = net.minecraftforge.api.distmarker.Dist.CLIENT, bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.FORGE)
public final class EntidadesBateria {
    // ===================== teste: vitrine (uma entidade parada no ar, sem a bateria) =====================

    public static Tropa vitrine;
    public static net.minecraft.world.phys.Vec3 vitrinePos = net.minecraft.world.phys.Vec3.ZERO;
    public static float vitrineGiro;
    /** 1.6.2: a vitrine mostra a entidade em carne (pele) em vez de energia. */
    public static boolean vitrinePele;
    /** 1.6.3: as ações da vitrine (os testes mandam rugir e atacar). */
    public static final Animador vitrineAnim = new Animador();

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void vitrine(net.minecraftforge.client.event.RenderLevelStageEvent e) {
        if (vitrine == null || e.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return;
        var cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        float agora = mc.level.getGameTime() + e.getPartialTick();
        ps.pushPose();
        ps.translate(vitrinePos.x - cam.x, vitrinePos.y - cam.y, vitrinePos.z - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(vitrineGiro));
        ps.scale(0.32f, 0.32f, 0.32f);
        if (vitrinePele) {
            Pele3D.desenhar(vitrine, ps, buf, vitrineAnim, agora, luz(mc.level, vitrinePos));
            ps.popPose();
            buf.endBatch();
            return;
        }
        CriaturasLuz.desenharLuz(vitrine, ps, buf, vitrineAnim, agora);
        ps.popPose();
        buf.endBatch(com.lanterna.client.render.LanternaRenderTypes.BRILHO);
    }

    // ===================== /lantern entity (0.61.6) e a entidade errante (1.6.1) =====================

    /**
     * 1.6.3: cada entidade mostrada é viva: anda suave entre as posições que o servidor manda (a errante nada pelo
     * espaço), vira a cabeça e o corpo para quem chega perto, ruge quando alguém se aproxima e dá o bote em quem chega
     * perto demais (só a imagem: não causa dano).
     */
    private static final class Exibida {
        final String dim; final Tropa t;
        net.minecraft.world.phys.Vec3 de, para;
        float giroDe, giroPara, recebido, escala, olhar, ultimo = Float.NaN;
        float ultimaReacao = -1e9f, ultimoBote = -1e9f;
        boolean pele;
        final Animador an = new Animador();
        Exibida(String dim, Tropa t) { this.dim = dim; this.t = t; }

        net.minecraft.world.phys.Vec3 pos(float agora) {
            double k = Math.min(1, Math.max(0, (agora - recebido) / INTERVALO));
            return de.add(para.subtract(de).scale(k));
        }
        float giro(float agora) {
            double k = Math.min(1, Math.max(0, (agora - recebido) / INTERVALO));
            return giroDe + net.minecraft.util.Mth.wrapDegrees(giroPara - giroDe) * (float) k;
        }
    }
    /** De quanto em quanto tempo (ticks) a errante manda a posição nova. */
    private static final float INTERVALO = 40;

    /** A luz no lugar da entidade (no escuro ela ainda aparece: pelo menos luz 9). */
    static int luz(net.minecraft.world.level.Level l, net.minecraft.world.phys.Vec3 v) {
        var b = net.minecraft.core.BlockPos.containing(v);
        int bl = Math.max(9, l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, b)), sk = l.getBrightness(net.minecraft.world.level.LightLayer.SKY, b);
        return net.minecraft.client.renderer.LightTexture.pack(bl, sk);
    }
    private static final java.util.List<Exibida> EXIBIDAS = new java.util.ArrayList<>();
    private static final String DIM_ENTIDADES = com.lanterna.proibido.SetorProibido.ENTIDADES.location().toString();

    public static String DEBUG = "";

    public static void exibir(com.lanterna.fonte.ExibirEntidade.Mostrar m) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        float agora = mc.level == null ? 0 : mc.level.getGameTime();
        if (m.tropa() < 0) {
            // tropa -1 sem ação limpa tudo nessa dimensão; com ação, todas ali rugem ou atacam
            if (m.acao() == 0) EXIBIDAS.removeIf(e -> e.dim.equals(m.dim()));
            else for (Exibida x : EXIBIDAS) if (x.dim.equals(m.dim())) x.an.agir(m.acao(), agora);
            return;
        }
        Tropa t = Tropa.values()[m.tropa()];
        var alvo = new net.minecraft.world.phys.Vec3(m.x(), m.y(), m.z());
        Exibida x = null;
        // 1.9.3: na Dimensão pode haver mais de uma da mesma Tropa: é a mesma se estava perto do ponto novo
        double melhor = 150;
        for (Exibida e : EXIBIDAS) if (e.dim.equals(m.dim()) && e.t == t) {
            double d = e.para.distanceTo(alvo);
            if (!m.dim().equals(DIM_ENTIDADES) || d < melhor) { x = e; melhor = d; }
        }
        if (x != null && x.escala == m.escala() && x.para.distanceTo(alvo) < 400 * Math.max(1, m.escala() / 10)) {
            // a mesma entidade andando: segue de onde está agora até o ponto novo
            x.de = x.pos(agora); x.giroDe = x.giro(agora);
        } else {
            if (x != null) EXIBIDAS.remove(x);
            x = new Exibida(m.dim(), t);
            x.de = alvo; x.giroDe = m.giro();
            EXIBIDAS.add(x);
        }
        x.para = alvo; x.giroPara = m.giro(); x.recebido = agora; x.escala = m.escala(); x.pele = m.pele();
        if (m.acao() != 0) x.an.agir(m.acao(), agora);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void exibidas(net.minecraftforge.client.event.RenderLevelStageEvent e) {
        if (EXIBIDAS.isEmpty() || e.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return;
        String dim = mc.level.dimension().location().toString();
        var cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        float agora = mc.level.getGameTime() + e.getPartialTick();
        // 1.9.3: na Dimensão, quem parou de ser mandada (ficou longe) some
        EXIBIDAS.removeIf(x -> x.dim.equals(DIM_ENTIDADES) && agora - x.recebido > 160);
        for (Exibida x : EXIBIDAS) {
            if (!x.dim.equals(dim)) continue;
            var pos = x.pos(agora);
            float dt = Float.isNaN(x.ultimo) ? 0 : Math.max(0, Math.min(10, agora - x.ultimo));
            x.ultimo = agora;
            reagir(mc, x, pos, cam, agora, dt);
            // 1.9.2: só desenha o que a câmera vê, e com menos detalhe quanto mais longe
            double raio = 9 * x.escala;
            double dist = pos.distanceTo(cam);
            // 2.7.2: no espaço ela aparece de qualquer distância (puxada para perto da câmera e encolhida, com brilho)
            boolean espaco = dim.equals(com.lanterna.space.SpaceBodies.SPACE.location().toString());
            float k = espaco ? Longe.k(dist, raio) : 1f;
            if (!espaco && dist > mc.options.getEffectiveRenderDistance() * 16 + raio) continue;
            DEBUG = "dist=" + (int) dist + " k=" + k + " espaco=" + espaco + " n=" + EXIBIDAS.size();
            if (espaco) {
                var rel = pos.subtract(cam).scale(k);
                Longe.brilho(ps.last().pose(), e.getCamera(), rel, (float) raio * k, x.t.cor, agora);
            }
            if (k >= 1f && !e.getFrustum().isVisible(new net.minecraft.world.phys.AABB(pos.x - raio, pos.y - raio, pos.z - raio, pos.x + raio, pos.y + raio * 1.5, pos.z + raio))) continue;
            Pele3D.detalhe = dist > 90 ? 0.45f : dist > 45 ? 0.7f : 1f;
            ps.pushPose();
            ps.scale(k, k, k);
            ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            // o corpo vira para quem está perto (olhar 0..1)
            float base = x.giro(agora);
            float paraMim = (float) Math.toDegrees(Math.atan2(-(cam.x - pos.x), -(cam.z - pos.z)));
            ps.mulPose(Axis.YP.rotationDegrees(base + net.minecraft.util.Mth.wrapDegrees(paraMim - base) * x.olhar));
            ps.scale(0.32f * x.escala, 0.32f * x.escala, 0.32f * x.escala);
            if (x.pele) Pele3D.desenhar(x.t, ps, buf, x.an, agora, luz(mc.level, pos));
            else CriaturasLuz.desenharLuz(x.t, ps, buf, x.an, agora);
            ps.popPose();
            Pele3D.detalhe = 1f;
        }
        // 2.7.2: sem a névoa de distância (no espaço ela é preta e apagava as criaturas puxadas de longe)
        float fogIni = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        buf.endBatch();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(fogIni);
    }

    /** Quem chega perto: ela olha, ruge (a cada 30 s no máximo) e, perto demais, dá o bote (a cada 4 s). */
    private static void reagir(net.minecraft.client.Minecraft mc, Exibida x, net.minecraft.world.phys.Vec3 pos, net.minecraft.world.phys.Vec3 cam, float agora, float dt) {
        // nado: o quanto anda por segundo em relação ao tamanho do corpo
        double vel = x.para.distanceTo(x.de) / INTERVALO * 20;
        double corpo = 0.32 * x.escala * 20;
        boolean andando = agora - x.recebido < INTERVALO * 1.5;
        float nadoAlvo = andando ? (float) Math.min(1, vel / corpo * 6) : 0;
        x.an.nado += (nadoAlvo - x.an.nado) * Math.min(1, dt * 0.05f);
        double alcance = 0.32 * x.escala * 28;
        double d = cam.distanceTo(pos);
        boolean perto = d < alcance;
        x.olhar += ((perto ? 1 : 0) - x.olhar) * Math.min(1, dt * 0.04f);
        if (!perto || x.an.agindo(agora)) return;
        if (d < alcance * 0.45 && agora - x.ultimoBote > 80) {
            x.ultimoBote = agora;
            x.an.agir(Animador.ATACAR, agora);
            som(mc, cam, pos, net.minecraft.sounds.SoundEvents.RAVAGER_ATTACK, 0.7f);
        } else if (agora - x.ultimaReacao > 600) {
            x.ultimaReacao = agora;
            x.an.agir(Animador.RUGIR, agora);
            som(mc, cam, pos, net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL, 0.55f + x.t.ordinal() * 0.06f);
        }
    }

    /** O som vem da direção da entidade (para as gigantes, de um ponto a 12 blocos de quem ouve). */
    private static void som(net.minecraft.client.Minecraft mc, net.minecraft.world.phys.Vec3 cam, net.minecraft.world.phys.Vec3 pos, net.minecraft.sounds.SoundEvent s, float tom) {
        var dir = pos.subtract(cam);
        var at = dir.length() > 12 ? cam.add(dir.normalize().scale(12)) : pos;
        mc.level.playLocalSound(at.x, at.y, at.z, s, net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, tom, false);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void saiu(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) { EXIBIDAS.clear(); }

    private EntidadesBateria() {}
}
