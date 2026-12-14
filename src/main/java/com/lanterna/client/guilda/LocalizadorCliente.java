package com.lanterna.client.guilda;

import com.lanterna.LanternaMod;
import com.lanterna.guilda.Localizador;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 2.10.1: a seta e o feixe do Localizador de Bandeira. */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LocalizadorCliente {
    private static Localizador.Alvo atual;
    private static long ate;
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> mundo;

    public static void receber(Localizador.Alvo m) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        atual = m;
        ate = mc.level.getGameTime() + m.falta();
        mundo = mc.level.dimension();
    }

    private static boolean ativo(Minecraft mc) {
        if (atual == null || mc.level == null || mc.player == null) return false;
        if (!mc.level.dimension().equals(mundo) || mc.level.getGameTime() > ate) { atual = null; return false; }
        return true;
    }

    @SubscribeEvent
    public static void feixe(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (!ativo(mc)) return;
        var cam = e.getCamera().getPosition();
        int c = atual.cor();
        float[] cor = {((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f};
        double dist = Math.hypot(atual.x() - cam.x, atual.z() - cam.z);
        // longe demais para o jogo desenhar: o feixe vem para perto, na mesma direção
        double k = dist > 180 ? 180 / dist : 1;
        float largo = (float) Mth.clamp(dist / 60, 1, 5) * (float) k;
        var ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        ps.pushPose();
        ps.translate((atual.x() - cam.x) * k - 0.5, atual.y() - cam.y, (atual.z() - cam.z) * k - 0.5);
        BeaconRenderer.renderBeaconBeam(ps, buf, BeaconRenderer.BEAM_LOCATION, e.getPartialTick(), 1f, mc.level.getGameTime(), 0, 256, cor, 0.35f * largo, 0.6f * largo);
        ps.popPose();
        buf.endBatch();
    }

    @SubscribeEvent
    public static void seta(RenderGuiEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (!ativo(mc) || mc.options.hideGui) return;
        double dx = atual.x() - mc.player.getX(), dz = atual.z() - mc.player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        float rel = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot());
        String seta = Math.abs(rel) < 22.5 ? "↑" : rel > 157.5 || rel < -157.5 ? "↓" : rel > 0 ? (rel < 67.5 ? "↗" : rel < 112.5 ? "→" : "↘") : (rel > -67.5 ? "↖" : rel > -112.5 ? "←" : "↙");
        Component nome = GuildaScreen.texto(atual.nomeJson());
        Component linha = Component.literal(seta + " ").append(Component.translatable("guilda.lanterna.localizador.seta", nome, (int) dist));
        e.getGuiGraphics().drawCenteredString(mc.font, linha, e.getGuiGraphics().guiWidth() / 2, 46, 0xFF000000 | atual.cor());
    }

    private LocalizadorCliente() {}
}
