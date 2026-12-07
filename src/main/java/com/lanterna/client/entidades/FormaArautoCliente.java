package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.6.1: o Arauto transformado na entidade. No lugar do corpo do jogador aparece o ser de energia dela (as mesmas
 * formas de luz da vitrine, CriaturasLuz), do tamanho de uma criatura grande, virado para onde o jogador olha.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FormaArautoCliente {
    /** Tamanho da forma (a vitrine usa 0,32; a forma do Arauto fica um pouco menor, uns 3 blocos). */
    public static float escala = 0.2f;
    private static final Map<Integer, Tropa> FORMAS = new HashMap<>();

    public static void receber(int id, int tropa) {
        if (tropa < 0) FORMAS.remove(id);
        else FORMAS.put(id, Tropa.values()[tropa]);
    }

    public static boolean transformado(int id) { return FORMAS.containsKey(id); }

    @SubscribeEvent
    public static void corpo(RenderPlayerEvent.Pre e) {
        Tropa t = FORMAS.get(e.getEntity().getId());
        if (t == null) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float tempo = mc.level.getGameTime() + e.getPartialTick();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        float yaw = net.minecraft.util.Mth.rotLerp(e.getPartialTick(), e.getEntity().yBodyRotO, e.getEntity().yBodyRot);
        ps.translate(0, 1.4 + Math.sin(tempo * 0.08) * 0.1, 0);
        // a frente da forma é -z; o jogador olha para (-sen yaw, cos yaw)
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ps.scale(escala, escala, escala);
        Luz3D l = new Luz3D(ps, e.getMultiBufferSource().getBuffer(com.lanterna.client.render.LanternaRenderTypes.BRILHO), t.cor, tempo);
        CriaturasLuz.desenhar(t, l, tempo);
        ps.popPose();
    }

    @SubscribeEvent
    public static void saiu(ClientPlayerNetworkEvent.LoggingOut e) { FORMAS.clear(); }

    private FormaArautoCliente() {}
}
