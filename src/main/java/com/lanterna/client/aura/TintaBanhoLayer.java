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
 * 0.61.2: o banho na Bateria Central. Enquanto banhado pela luz da Bateria da sua Tropa, o jogador fica envolto
 * numa energia da cor da Tropa (1.0.3: translúcida, correndo pelo corpo), por baixo da aura de chama. Quem está com dois anéis só fica levemente puxado
 * para a cor (o uniforme da outra Tropa continua aparecendo).
 */
public class TintaBanhoLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** A textura de energia que corre (a mesma do creeper carregado), pintada na cor da Tropa. */
    private static final ResourceLocation BRANCO = LanternaMod.id("textures/misc/branco.png");
    private static final ResourceLocation ENERGIA = new ResourceLocation("textures/entity/creeper/creeper_armor.png");

    public TintaBanhoLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pai) { super(pai); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int luz, AbstractClientPlayer p, float limb, float limbAmt,
                       float pt, float idade, float cabeca, float pitch) {
        float tinta = ClientFonte.tinta(p.getId());
        if (tinta <= 0 || p.isInvisible()) return;
        int cor = ClientFonte.corAura(p.getId());
        float r = ((cor >> 16) & 255) / 255f, g = ((cor >> 8) & 255) / 255f, b = (cor & 255) / 255f;
        float t = p.tickCount + pt;
        // 1.0.3: um envoltório de energia da Tropa (translúcido, correndo pelo corpo), com a skin aparecendo por baixo.
        // A força acompanha a tinta: cheia no banho, fraca com dois anéis.
        float forca = Math.min(1f, tinta) * (0.75f + 0.25f * Mth.sin(t * 0.15f)) * 0.7f;
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        // só as partes de base (as camadas de cima já ficam por dentro), um pouco maiores que o corpo
        ModelPart[] base = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        ModelPart[] cima = {m.hat, m.jacket, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants};
        boolean[] vis = new boolean[cima.length];
        for (int i = 0; i < cima.length; i++) { vis[i] = cima[i].visible; cima[i].visible = false; }
        // 1) o banho de luz: uma película da cor da Tropa, acesa, por cima de skin e uniforme (os detalhes aparecem por baixo)
        float filme = Math.min(1f, tinta) * 0.62f;
        for (ModelPart q : base) { q.xScale = 1.08f; q.yScale = 1.08f; q.zScale = 1.08f; }
        m.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(BRANCO)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                r, g, b, filme);
        // 2) a energia correndo por cima
        float esc = 1.14f;
        for (ModelPart q : base) { q.xScale = esc; q.yScale = esc; q.zScale = esc; }
        var vc = buf.getBuffer(RenderType.energySwirl(ENERGIA, (t * 0.012f) % 1f, (t * 0.008f) % 1f));
        m.renderToBuffer(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, r * forca, g * forca, b * forca, 1f);
        for (ModelPart q : base) { q.xScale = 1f; q.yScale = 1f; q.zScale = 1f; }
        for (int i = 0; i < cima.length; i++) cima[i].visible = vis[i];
    }
}
