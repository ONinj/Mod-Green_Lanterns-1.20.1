package com.lanterna.client.fonte;

import com.lanterna.LanternaMod;
import com.lanterna.fonte.AtividadesFonte;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** 0.61.0: os anéis da corrida de voo e os fragmentos de emoção, desenhados em luz dentro da Fonte. */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtividadesCliente {
    public static boolean corridaAtiva;
    public static int proxAnel;
    public static List<Vec3> fragmentos = new ArrayList<>();

    @SubscribeEvent
    public static void desenhar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || com.lanterna.fonte.Fonte.fonteDe(mc.level) == null) return;
        String nome = com.lanterna.fonte.Fonte.fonteDe(mc.level);
        var tr = com.lanterna.fonte.Desafios.tropa(nome);
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        float tempo = mc.level.getGameTime() + e.getPartialTick();
        var cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(com.lanterna.client.render.LanternaRenderTypes.BRILHO);
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        // os anéis da corrida (só para quem está correndo): o próximo bem aceso, o seguinte fraco
        if (corridaAtiva) {
            Vec3[] an = AtividadesFonte.ANEIS;
            for (int i = proxAnel; i < Math.min(an.length, proxAnel + 3); i++) {
                Vec3 c = an[i];
                Vec3 dir = (i + 1 < an.length ? an[i + 1] : an[i]).subtract(i > 0 ? an[i - 1] : mc.player.position()).normalize();
                anel(ps, vc, c, dir, 3.6, i == proxAnel ? 0xFFFFFF : cor, i == proxAnel ? 1f : 0.35f, tempo);
            }
        }
        // os fragmentos: cristais de luz girando e subindo e descendo
        com.lanterna.client.entidades.Luz3DPublico.fragmentos(ps, vc, fragmentos, cor, tempo);
        ps.popPose();
        buf.endBatch(com.lanterna.client.render.LanternaRenderTypes.BRILHO);
    }

    static void anel(PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, Vec3 c, Vec3 dir, double r, int cor, float alfa, float tempo) {
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = dir.cross(up).normalize(), v = dir.cross(u).normalize();
        double pulso = 1 + 0.06 * Math.sin(tempo * 0.2);
        int n = 32;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n + tempo * 0.02, a1 = Math.PI * 2 * (i + 1) / n + tempo * 0.02;
            Vec3 p0 = c.add(u.scale(Math.cos(a0) * r * pulso)).add(v.scale(Math.sin(a0) * r * pulso));
            Vec3 p1 = c.add(u.scale(Math.cos(a1) * r * pulso)).add(v.scale(Math.sin(a1) * r * pulso));
            com.lanterna.client.construct.EnergyShapes.tube(ps, vc, p0, p1, 0.28f, 0.28f, cor, alfa * 0.8f, 6);
        }
    }

    private AtividadesCliente() {}
}
