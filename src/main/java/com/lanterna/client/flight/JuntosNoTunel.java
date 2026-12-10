package com.lanterna.client.flight;

import com.lanterna.LanternaMod;
import com.lanterna.space.Hiperespaco;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.8.4: quem voa no mesmo hiperespaço se vê. O corpo de verdade de cada um fica guardado (invisível) no ponto de
 * partida, longe dos outros; então aqui cada companheiro é desenhado com a própria pele, deitado como quem voa, ao seu
 * lado dentro do túnel, na ordem da fila (o líder no meio, os outros alternando direita e esquerda).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT)
public final class JuntosNoTunel {
    private static final double LADO = 2.4;
    private static Hiperespaco.Juntos grupo;
    private static long recebido;
    private static final Map<UUID, RemotePlayer> CORPOS = new HashMap<>();

    public static void receber(Hiperespaco.Juntos m) {
        var mc = Minecraft.getInstance();
        grupo = m;
        recebido = mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static void limpar() { grupo = null; CORPOS.clear(); }

    /** Quantos estão no seu túnel além de você (para o teste). */
    public static int quantos() {
        var mc = Minecraft.getInstance();
        if (grupo == null || mc.player == null) return 0;
        int n = 0;
        for (UUID u : grupo.ids()) if (!u.equals(mc.player.getUUID())) n++;
        return n;
    }

    /** O lugar de lado de cada posição da fila: 0 no meio, 1 à esquerda, 2 à direita, 3 mais à esquerda... */
    private static double lado(int fila) { return fila == 0 ? 0 : (fila % 2 == 0 ? 1 : -1) * ((fila + 1) / 2) * LADO; }

    @SubscribeEvent
    public static void desenhar(RenderLevelStageEvent e) {
        if (grupo == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!HiperespacoCliente.noTunelDoAnel() || mc.level.getGameTime() - recebido > 60) { limpar(); return; }
        int minha = -1;
        for (int i = 0; i < grupo.ids().length; i++) if (grupo.ids()[i].equals(mc.player.getUUID())) minha = grupo.filas()[i];
        if (minha < 0) return;
        float yaw = HiperespacoCliente.yawEixo(), pitch = HiperespacoCliente.pitchEixo();
        Vec3 D = Vec3.directionFromRotation(pitch, yaw);
        Vec3 ref = Math.abs(D.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 S = D.cross(ref).normalize();
        float pt = e.getPartialTick();
        var p = mc.player;
        Vec3 eu = new Vec3(Mth.lerp(pt, p.xo, p.getX()), Mth.lerp(pt, p.yo, p.getY()) + 0.9, Mth.lerp(pt, p.zo, p.getZ()));
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        var disp = mc.getEntityRenderDispatcher();
        float t = mc.level.getGameTime() + pt;
        for (int i = 0; i < grupo.ids().length; i++) {
            UUID u = grupo.ids()[i];
            if (u.equals(p.getUUID())) continue;
            RemotePlayer corpo = CORPOS.get(u);
            if (corpo == null || corpo.level() != mc.level) {
                corpo = new RemotePlayer(mc.level, new GameProfile(u, grupo.nomes()[i]));
                CORPOS.put(u, corpo);
            }
            // 2.7.6: o mesmo id do corpo de verdade: o traje, o anel e a aura da Tropa (guardados pelo id) aparecem nele
            if (grupo.ents()[i] >= 0 && corpo.getId() != grupo.ents()[i]) corpo.setId(grupo.ents()[i]);
            corpo.setYRot(0); corpo.yRotO = 0; corpo.yBodyRot = 0; corpo.yBodyRotO = 0; corpo.yHeadRot = 0; corpo.yHeadRotO = 0; corpo.setXRot(-70); corpo.xRotO = -70;
            // um balanço leve, cada um no seu ritmo
            double bal = Math.sin(t * 0.08 + i * 1.7) * 0.25;
            Vec3 onde = eu.add(S.scale(lado(grupo.filas()[i]) - lado(minha))).add(0, bal, 0);
            ps.pushPose();
            ps.translate(onde.x - cam.x, onde.y - cam.y, onde.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(-yaw));
            ps.mulPose(Axis.XP.rotationDegrees(pitch + 90));
            ps.translate(0, -0.9, 0);
            disp.render(corpo, 0, 0, 0, 0, pt, ps, buf, 0xF000F0);
            ps.popPose();
        }
        buf.endBatch();
    }

    private JuntosNoTunel() {}
}
