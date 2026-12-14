package com.lanterna.client.bolha;

import com.lanterna.morte.bolha.BolhaItens;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.List;

/** A bolha de construto: casca de luz na cor da Tropa, itens girando dentro e o anel orbitando por fora. */
public class BolhaRenderer extends EntityRenderer<BolhaItens> {
    public BolhaRenderer(EntityRendererProvider.Context c) {
        super(c);
    }

    @Override
    public void render(BolhaItens b, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        float t = (b.tickCount + pt);
        int cor = b.cor();
        float r = 0.8f + 0.03f * Mth.sin(t * 0.08f);
        ps.pushPose();
        ps.translate(0, 0.8f, 0);
        // itens flutuando dentro
        List<ItemStack> itens = b.amostra();
        var ir = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < itens.size(); i++) {
            ps.pushPose();
            float a = t * 0.03f + i * (Mth.TWO_PI / Math.max(1, itens.size()));
            float rr = itens.size() == 1 ? 0 : 0.38f;
            ps.translate(Mth.cos(a) * rr, Mth.sin(t * 0.06f + i) * 0.12f, Mth.sin(a) * rr);
            ps.mulPose(Axis.YP.rotation(t * 0.05f + i));
            ps.scale(0.45f, 0.45f, 0.45f);
            ir.renderStatic(itens.get(i), ItemDisplayContext.FIXED, 0xF000F0, OverlayTexture.NO_OVERLAY, ps, buf, b.level(), b.getId() + i);
            ps.popPose();
        }
        // o anel de fora, orbitando
        ItemStack anel = b.anelFora();
        if (!anel.isEmpty()) {
            ps.pushPose();
            float a = t * 0.05f;
            ps.translate(Mth.cos(a) * (r + 0.35f), 0.25f + Mth.sin(t * 0.1f) * 0.1f, Mth.sin(a) * (r + 0.35f));
            ps.mulPose(Axis.YP.rotation(-a));
            ps.scale(0.5f, 0.5f, 0.5f);
            ir.renderStatic(anel, ItemDisplayContext.FIXED, 0xF000F0, OverlayTexture.NO_OVERLAY, ps, buf, b.level(), b.getId() + 99);
            ps.popPose();
        }
        // a casca de luz
        VertexConsumer vc = buf.getBuffer(com.lanterna.client.render.LanternaRenderTypes.ENERGY);
        Matrix4f m = ps.last().pose();
        float cr = ((cor >> 16) & 255) / 255f, cg = ((cor >> 8) & 255) / 255f, cb = (cor & 255) / 255f;
        int LAT = 14, LON = 24;
        for (int i = 0; i < LAT; i++) {
            float t0 = Mth.PI * i / LAT, t1 = Mth.PI * (i + 1) / LAT;
            for (int j = 0; j < LON; j++) {
                float p0 = Mth.TWO_PI * j / LON + t * 0.01f, p1 = Mth.TWO_PI * (j + 1) / LON + t * 0.01f;
                // linhas de construto: faixas mais claras a cada 3
                float al = (i % 3 == 0 || j % 4 == 0) ? 0.42f : 0.10f;
                v(vc, m, r, t0, p0, cr, cg, cb, al);
                v(vc, m, r, t1, p0, cr, cg, cb, al);
                v(vc, m, r, t1, p1, cr, cg, cb, al);
                v(vc, m, r, t0, p1, cr, cg, cb, al);
            }
        }
        ps.popPose();
        super.render(b, yaw, pt, ps, buf, luz);
    }

    private static void v(VertexConsumer vc, Matrix4f m, float r, float th, float ph, float cr, float cg, float cb, float a) {
        vc.vertex(m, r * Mth.sin(th) * Mth.cos(ph), r * Mth.cos(th), r * Mth.sin(th) * Mth.sin(ph)).color(cr, cg, cb, a).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(BolhaItens b) {
        return new ResourceLocation("minecraft", "textures/misc/white.png");
    }
}
