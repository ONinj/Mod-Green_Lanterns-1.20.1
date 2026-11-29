package com.lanterna.client.aura;

import com.lanterna.LanternaMod;
import com.lanterna.client.fonte.ClientFonte;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 0.61.2: o banho na Bateria Central. Enquanto banhado pela luz da Bateria da sua Tropa, o corpo inteiro (skin e
 * uniforme) fica da cor da Tropa, aceso, por baixo da aura de chama. Quem está com dois anéis só fica levemente puxado
 * para a cor (o uniforme da outra Tropa continua aparecendo).
 */
public class TintaBanhoLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation BRANCO = LanternaMod.id("textures/misc/branco.png");

    public TintaBanhoLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pai) { super(pai); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int luz, AbstractClientPlayer p, float limb, float limbAmt,
                       float pt, float idade, float cabeca, float pitch) {
        float tinta = ClientFonte.tinta(p.getId());
        if (tinta <= 0 || p.isInvisible()) return;
        int cor = ClientFonte.corAura(p.getId());
        float r = ((cor >> 16) & 255) / 255f, g = ((cor >> 8) & 255) / 255f, b = (cor & 255) / 255f;
        // respira devagar, como luz viva
        float pulso = 0.9f + 0.1f * Mth.sin((p.tickCount + pt) * 0.15f);
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        // um pouco maior que o corpo, para cobrir também o uniforme
        ModelPart[] partes = {m.head, m.hat, m.body, m.jacket, m.rightArm, m.leftArm, m.rightSleeve, m.leftSleeve,
                m.rightLeg, m.leftLeg, m.rightPants, m.leftPants};
        for (ModelPart q : partes) { q.xScale = 1.09f; q.yScale = 1.09f; q.zScale = 1.09f; }
        var vc = buf.getBuffer(RenderType.entityTranslucentEmissive(BRANCO));
        m.renderToBuffer(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, r * pulso, g * pulso, b * pulso, tinta >= 1 ? 0.88f : tinta);
        for (ModelPart q : partes) { q.xScale = 1f; q.yScale = 1f; q.zScale = 1f; }
    }
}
