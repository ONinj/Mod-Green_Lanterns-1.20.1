package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.Corpo;
import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.9.0: mobs desenhados com o corpo de uma entidade (pele, animação e o brilho de energia em volta), como a Sombra do
 * Parallax nas provas da Dimensão. Andando, a criatura nada mais rápido; levando dano, treme; atacando, dá o bote.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT)
public final class CorposEntidade {
    private record Info(Tropa t, float escala, Animador an) {}
    private static final Map<Integer, Info> CORPOS = new HashMap<>();

    public static void receber(Corpo m) {
        var mc = Minecraft.getInstance();
        if (m.tropa() < 0) { CORPOS.remove(m.id()); return; }
        Info i = CORPOS.get(m.id());
        if (i == null || i.t.ordinal() != m.tropa() || i.escala != m.escala()) {
            i = new Info(Tropa.values()[m.tropa()], m.escala(), i == null ? new Animador() : i.an);
            CORPOS.put(m.id(), i);
        }
        if (m.acao() != 0 && mc.level != null) i.an.agir(m.acao(), mc.level.getGameTime());
    }

    public static boolean tem(int id) { return CORPOS.containsKey(id); }

    @SubscribeEvent
    public static void desenhar(RenderLivingEvent.Pre<?, ?> e) {
        Info i = CORPOS.get(e.getEntity().getId());
        if (i == null) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var ent = e.getEntity();
        float pt = e.getPartialTick();
        float agora = mc.level.getGameTime() + pt;
        double vel = ent.position().subtract(ent.xo, ent.yo, ent.zo).length() * 20;
        i.an.nado += ((float) Math.min(1, vel / 6) - i.an.nado) * 0.08f;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        float yaw = Mth.rotLerp(pt, ent.yBodyRotO, ent.yBodyRot);
        ps.translate(0, ent.getBbHeight() * 0.55 + Math.sin(agora * 0.07) * 0.15, 0);
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        // levou dano: um tranco
        if (ent.hurtTime > 0) ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(ent.hurtTime * 1.7f) * ent.hurtTime * 0.8f));
        ps.scale(i.escala, i.escala, i.escala);
        int luz = net.minecraft.client.renderer.LightTexture.pack(Math.max(10, mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, ent.blockPosition())), 15);
        Pele3D.desenhar(i.t, ps, e.getMultiBufferSource(), i.an, agora, luz);
        // a energia em volta: a forma de luz um pouco maior, por cima da pele
        ps.scale(1.06f, 1.06f, 1.06f);
        CriaturasLuz.desenharLuz(i.t, ps, e.getMultiBufferSource(), i.an, agora);
        ps.popPose();
    }

    @SubscribeEvent
    public static void saiu(ClientPlayerNetworkEvent.LoggingOut e) { CORPOS.clear(); }

    private CorposEntidade() {}
}
