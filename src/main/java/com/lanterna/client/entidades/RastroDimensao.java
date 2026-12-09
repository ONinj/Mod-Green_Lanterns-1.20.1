package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.Sentir;
import com.lanterna.baterias.Tropa;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 1.9.4: o Sentir na Dimensão das Entidades: um feixe de luz na cor da sua entidade sobe de onde ela está (dá para ver
 * de longe), e uma seta no alto da tela aponta para ela, com a distância.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RastroDimensao {
    private static Sentir.Rastro atual;
    private static long ate;

    public static void receber(Sentir.Rastro m) {
        var mc = Minecraft.getInstance();
        atual = m.tropas().length == 0 ? null : m;
        ate = mc.level == null ? 0 : mc.level.getGameTime() + m.falta();
    }

    private static boolean ativo(Minecraft mc) {
        if (atual == null || mc.level == null || mc.player == null) return false;
        if (!mc.level.dimension().equals(com.lanterna.proibido.SetorProibido.ENTIDADES) || mc.level.getGameTime() > ate) { atual = null; return false; }
        return true;
    }

    @SubscribeEvent
    public static void feixe(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (!ativo(mc)) return;
        var cam = e.getCamera().getPosition();
        var ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        long tempo = mc.level.getGameTime();
        for (int i = 0; i < atual.tropas().length; i++) {
            Tropa t = Tropa.values()[atual.tropas()[i]];
            float[] cor = {((t.cor >> 16) & 255) / 255f, ((t.cor >> 8) & 255) / 255f, (t.cor & 255) / 255f};
            double x = atual.xs()[i], y = atual.ys()[i], z = atual.zs()[i];
            double dist = Math.sqrt((x - cam.x) * (x - cam.x) + (z - cam.z) * (z - cam.z));
            float largo = (float) Mth.clamp(dist / 60, 1, 6);   // de longe fica mais largo, para continuar visível
            ps.pushPose();
            ps.translate(x - cam.x - 0.5, y - 8 - cam.y, z - cam.z - 0.5);
            BeaconRenderer.renderBeaconBeam(ps, buf, BeaconRenderer.BEAM_LOCATION, e.getPartialTick(), 1f, tempo, 0, 320, cor, 0.35f * largo, 0.6f * largo);
            ps.popPose();
        }
        buf.endBatch();
    }

    @SubscribeEvent
    public static void seta(RenderGuiEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (!ativo(mc) || mc.options.hideGui) return;
        var g = e.getGuiGraphics();
        int w = g.guiWidth();
        for (int i = 0; i < atual.tropas().length; i++) {
            Tropa t = Tropa.values()[atual.tropas()[i]];
            double dx = atual.xs()[i] - mc.player.getX(), dz = atual.zs()[i] - mc.player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            float para = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float rel = Mth.wrapDegrees(para - mc.player.getYRot());
            String seta = Math.abs(rel) < 22.5 ? "↑" : rel > 157.5 || rel < -157.5 ? "↓" : rel > 0 ? (rel < 67.5 ? "↗" : rel < 112.5 ? "→" : "↘") : (rel > -67.5 ? "↖" : rel > -112.5 ? "←" : "↙");
            Component linha = Component.literal(seta + " ").append(Component.translatable("prisao.lanterna." + t.nome + ".nome"))
                    .append(Component.translatable("arauto.lanterna.rastro_dist", (int) dist));
            int y = 46 + i * 12;
            g.drawCenteredString(mc.font, linha, w / 2, y, 0xFF000000 | t.cor);
        }
    }

    private RastroDimensao() {}
}
