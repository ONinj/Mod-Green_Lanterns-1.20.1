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

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void vitrine(net.minecraftforge.client.event.RenderLevelStageEvent e) {
        if (vitrine == null || e.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return;
        var cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        ps.pushPose();
        ps.translate(vitrinePos.x - cam.x, vitrinePos.y - cam.y, vitrinePos.z - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(vitrineGiro));
        ps.scale(0.32f, 0.32f, 0.32f);
        if (vitrinePele) {
            Pele3D.desenhar(vitrine, ps, buf, mc.level.getGameTime() + e.getPartialTick(), luz(mc.level, vitrinePos));
            ps.popPose();
            buf.endBatch();
            return;
        }
        Luz3D l = new Luz3D(ps, buf.getBuffer(com.lanterna.client.render.LanternaRenderTypes.BRILHO), vitrine.cor, mc.level.getGameTime() + e.getPartialTick());
        CriaturasLuz.desenhar(vitrine, l, mc.level.getGameTime() + e.getPartialTick());
        ps.popPose();
        buf.endBatch(com.lanterna.client.render.LanternaRenderTypes.BRILHO);
    }

    // ===================== /lantern entity (0.61.6) =====================
    private record Exibida(String dim, Tropa t, net.minecraft.world.phys.Vec3 pos, float giro, float escala, boolean pele) {}

    /** A luz no lugar da entidade (no escuro ela ainda aparece: pelo menos luz 9). */
    static int luz(net.minecraft.world.level.Level l, net.minecraft.world.phys.Vec3 v) {
        var b = net.minecraft.core.BlockPos.containing(v);
        int bl = Math.max(9, l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, b)), sk = l.getBrightness(net.minecraft.world.level.LightLayer.SKY, b);
        return net.minecraft.client.renderer.LightTexture.pack(bl, sk);
    }
    private static final java.util.List<Exibida> EXIBIDAS = new java.util.ArrayList<>();

    public static void exibir(com.lanterna.fonte.ExibirEntidade.Mostrar m) {
        if (m.tropa() < 0) { EXIBIDAS.removeIf(e -> e.dim.equals(m.dim())); return; }
        Tropa t = Tropa.values()[m.tropa()];
        EXIBIDAS.removeIf(e -> e.dim.equals(m.dim()) && e.t == t);
        EXIBIDAS.add(new Exibida(m.dim(), t, new net.minecraft.world.phys.Vec3(m.x(), m.y(), m.z()), m.giro(), m.escala(), m.pele()));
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
        float tempo = mc.level.getGameTime() + e.getPartialTick();
        for (Exibida x : EXIBIDAS) {
            if (!x.dim.equals(dim)) continue;
            ps.pushPose();
            ps.translate(x.pos.x - cam.x, x.pos.y - cam.y, x.pos.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(x.giro));
            ps.scale(0.32f * x.escala, 0.32f * x.escala, 0.32f * x.escala);
            if (x.pele) Pele3D.desenhar(x.t, ps, buf, tempo, luz(mc.level, x.pos));
            else {
                Luz3D l = new Luz3D(ps, buf.getBuffer(com.lanterna.client.render.LanternaRenderTypes.BRILHO), x.t.cor, tempo);
                CriaturasLuz.desenhar(x.t, l, tempo);
            }
            ps.popPose();
        }
        buf.endBatch();
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void saiu(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) { EXIBIDAS.clear(); }

    private EntidadesBateria() {}
}
