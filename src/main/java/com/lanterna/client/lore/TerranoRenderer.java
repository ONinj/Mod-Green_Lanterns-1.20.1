package com.lanterna.client.lore;

import com.lanterna.LanternaMod;
import com.lanterna.lore.entity.RaceEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/** Os humanos da Terra (Vila Aurora, Base Vigília): modelo de jogador com skins próprias por função. */
public class TerranoRenderer extends HumanoidMobRenderer<RaceEntity, PlayerModel<RaceEntity>> {
    private static final ResourceLocation[] MORADORES = new ResourceLocation[4];

    static {
        for (int i = 0; i < 4; i++) MORADORES[i] = LanternaMod.id("textures/entity/terrano/terrano_morador_" + i + ".png");
    }

    public TerranoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
        addLayer(new Aneis(this));
    }

    /** 1.4.2: quantos anéis o Dario usa (a memória do Capítulo 3 mostra ele com os anéis que arrancou). */
    public static int aneis(RaceEntity e) {
        return switch (e.role()) {
            case "dario" -> 1;
            case "dario_memoria" -> 4;
            case "dario_parallax" -> 8;
            default -> 0;
        };
    }

    /** O Dario é Lanterna: brilha como o jogador de anel ligado (verde; amarelo-ouro na memória, já tomado pelo medo). */
    public static int brilho(RaceEntity e) {
        return switch (e.role()) {
            case "dario" -> 0x2BD94A;
            case "dario_memoria", "dario_parallax" -> 0xF2C230;
            default -> -1;
        };
    }

    private static final java.util.Map<Integer, net.minecraft.world.item.ItemStack> ANEL = new java.util.HashMap<>();

    /**
     * O anel 3D embaixo do punho, como no jogador. Com mais anéis, cada um fica menor e eles se espalham pelos dedos
     * (embaixo da mão, numa grade).
     */
    static final class Aneis extends net.minecraft.client.renderer.entity.layers.RenderLayer<RaceEntity, PlayerModel<RaceEntity>> {
        Aneis(net.minecraft.client.renderer.entity.RenderLayerParent<RaceEntity, PlayerModel<RaceEntity>> p) { super(p); }

        @Override
        public void render(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, int luz, RaceEntity e,
                           float a, float b, float pt, float idade, float yaw, float pitch) {
            int n = aneis(e);
            if (n <= 0 || e.isInvisible() || !getParentModel().rightArm.visible) return;
            int cor = brilho(e) == 0xF2C230 ? 0x7CFF6A : 0x2BD94A;
            var anel = ANEL.computeIfAbsent(cor, c -> com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.GREEN.id(), c, 100));
            float esc = 0.24f * (n == 1 ? 1f : n == 2 ? 0.8f : n <= 4 ? 0.62f : 0.46f);
            // 1.5.0: até 9 anéis, numa grade de 2x2 ou 3x3 embaixo da mão
            int col = n <= 4 ? 2 : 3;
            float passo = col == 2 ? 1.8f : 1.2f;
            for (int i = 0; i < n; i++) {
                ps.pushPose();
                getParentModel().rightArm.translateAndRotate(ps);
                int cx = i % col, cz = i / col, linhas = (n + col - 1) / col;
                float ox = n == 1 ? 0 : (cx - (Math.min(n, col) - 1) / 2f) * passo, oz = n <= 2 ? 0 : (cz - (linhas - 1) / 2f) * passo;
                ps.translate((-1f + ox) / 16f, 9.75f / 16f, oz / 16f);
                ps.scale(esc, esc, esc);
                net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(anel, net.minecraft.world.item.ItemDisplayContext.FIXED,
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ps, buf, e.level(), 0);
                ps.popPose();
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(RaceEntity e) {
        String r = e.role();
        if (r.equals("cientista") || r.equals("assistente")) return LanternaMod.id("textures/entity/terrano/terrano_cientista.png");
        if (r.equals("seguranca")) return LanternaMod.id("textures/entity/terrano/terrano_seguranca.png");
        if (r.equals("dario_parallax")) return LanternaMod.id("textures/entity/terrano/terrano_dario_parallax2.png");
        if (r.equals("dario_memoria")) return LanternaMod.id("textures/entity/terrano/terrano_dario_parallax.png");
        if (r.equals("dario")) return LanternaMod.id("textures/entity/terrano/terrano_dario.png");
        return MORADORES[Math.floorMod(e.getUUID().hashCode(), 4)];
    }
}
