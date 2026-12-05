package com.lanterna.client.hall;

import com.lanterna.LanternaMod;
import com.lanterna.hall.EstatuaEntity;
import com.lanterna.hall.HallHerois;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.0.3: a estátua de um herói do Hall: o corpo de jogador, 1,25x maior, parado numa pose.
 *
 * Skins (o dono pode trocar sem mexer no código): textures/entity/estatua/shadow.png e pizzaman.png (skin normal de
 * jogador, 64x64). Se o arquivo terminar em _slim.png (shadow_slim.png...), usa o corpo de braço fino. Sem a skin, a
 * estátua fica de mármore. A do Shadow é uma sombra preta até a revelação.
 */
public class EstatuaRenderer extends EntityRenderer<EstatuaEntity> {
    private static final ResourceLocation MARMORE = LanternaMod.id("textures/entity/estatua/marmore.png");
    private static final float ESCALA = 1.25f;
    private final PlayerModel<LivingEntity> largo, fino;
    private static final Map<ResourceLocation, Boolean> EXISTE = new HashMap<>();

    public EstatuaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        largo = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
        fino = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        shadowRadius = 0.5f;
    }

    private static boolean existe(ResourceLocation rl) {
        return EXISTE.computeIfAbsent(rl, r -> Minecraft.getInstance().getResourceManager().getResource(r).isPresent());
    }

    /** {textura, fino?} da skin do herói, ou null (mármore). */
    private static Object[] skin(String heroi) {
        ResourceLocation slim = LanternaMod.id("textures/entity/estatua/" + heroi + "_slim.png"), wide = LanternaMod.id("textures/entity/estatua/" + heroi + ".png");
        if (existe(slim)) return new Object[]{slim, true};
        if (existe(wide)) return new Object[]{wide, false};
        return null;
    }

    @Override
    public void render(EstatuaEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        String h = e.heroi();
        boolean sombra = HallHerois.SHADOW.equals(h) && !e.revelado();
        Object[] s = sombra ? null : skin(h);
        ResourceLocation tex = s == null ? MARMORE : (ResourceLocation) s[0];
        PlayerModel<LivingEntity> m = s != null && (Boolean) s[1] ? fino : largo;
        pose(m, h, sombra, e.tickCount + pt);

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - e.getYRot()));
        ps.scale(-ESCALA, -ESCALA, ESCALA);
        ps.translate(0, -1.501, 0);
        if (sombra) {
            // a sombra: todo preto, sem rosto, com uma borda de fumaça escura em volta
            m.renderToBuffer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(tex)), luz, OverlayTexture.NO_OVERLAY, 0.03f, 0.03f, 0.04f, 1f);
            ps.pushPose();
            ps.translate(0, 0.75, 0);
            ps.scale(1.06f, 1.03f, 1.06f);
            ps.translate(0, -0.75, 0);
            float a = 0.35f + 0.1f * (float) Math.sin((e.tickCount + pt) * 0.08f);
            m.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), luz, OverlayTexture.NO_OVERLAY, 0f, 0f, 0f, a);
            ps.popPose();
        } else {
            m.renderToBuffer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(tex)), luz, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, luz);
    }

    /** As poses: a sombra de cabeça baixa e braços caídos; o Primeiro Lanterna com o punho do anel à frente; o PizzaMan de punho para o alto. */
    private static void pose(PlayerModel<LivingEntity> m, String h, boolean sombra, float t) {
        m.young = false;
        m.crouching = false;
        m.riding = false;
        m.head.resetPose(); m.body.resetPose(); m.rightArm.resetPose(); m.leftArm.resetPose(); m.rightLeg.resetPose(); m.leftLeg.resetPose();
        m.head.xRot = 0; m.head.yRot = 0; m.head.zRot = 0;
        m.rightArm.xRot = 0; m.rightArm.yRot = 0; m.rightArm.zRot = 0.06f;
        m.leftArm.xRot = 0; m.leftArm.yRot = 0; m.leftArm.zRot = -0.06f;
        m.rightLeg.xRot = 0; m.rightLeg.yRot = 0; m.rightLeg.zRot = 0.03f;
        m.leftLeg.xRot = 0; m.leftLeg.yRot = 0; m.leftLeg.zRot = -0.03f;
        if (sombra) {
            m.head.xRot = 0.35f;
            m.rightArm.zRot = 0.12f; m.leftArm.zRot = -0.12f;
        } else if (HallHerois.SHADOW.equals(h)) {
            m.rightArm.xRot = -1.5f; m.rightArm.yRot = -0.1f;
            m.leftArm.zRot = -0.15f;
        } else {
            m.rightArm.xRot = (float) Math.PI; m.rightArm.zRot = -0.15f;
            m.leftArm.xRot = -0.25f; m.leftArm.zRot = -0.45f;
            m.rightLeg.xRot = -0.12f; m.leftLeg.xRot = 0.12f;
            m.head.xRot = -0.12f;
        }
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    @Override
    public ResourceLocation getTextureLocation(EstatuaEntity e) {
        return MARMORE;
    }
}
