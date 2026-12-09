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
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false) {
            // 2.7.0: no ar (o Dario e as projeções voam sem gravidade) não anda: voa
            @Override
            public void setupAnim(RaceEntity e, float limb, float amt, float idade, float cab, float pitch) {
                super.setupAnim(e, limb, amt, idade, cab, pitch);
                float v = voo(e, net.minecraft.client.Minecraft.getInstance().getFrameTime());
                if (v < 0) return;
                float onda = net.minecraft.util.Mth.sin(idade * 0.12f);
                if (v > 0.5f) {
                    // em voo rápido: um punho à frente (acima da cabeça, com o corpo deitado), o outro junto ao corpo
                    rightArm.xRot = -3.0f; rightArm.yRot = -0.1f; rightArm.zRot = 0.05f;
                    leftArm.xRot = 0.15f; leftArm.yRot = 0f; leftArm.zRot = -0.12f;
                    rightLeg.xRot = 0.08f + onda * 0.05f; leftLeg.xRot = 0.12f - onda * 0.05f;
                    rightLeg.yRot = leftLeg.yRot = 0; rightLeg.zRot = 0.02f; leftLeg.zRot = -0.02f;
                } else {
                    // pairando: braços um pouco abertos, pernas soltas balançando devagar
                    rightArm.xRot = -0.15f + onda * 0.05f; rightArm.zRot = 0.25f;
                    leftArm.xRot = -0.15f - onda * 0.05f; leftArm.zRot = -0.25f;
                    rightLeg.xRot = 0.2f + onda * 0.08f; leftLeg.xRot = 0.05f - onda * 0.08f;
                    rightLeg.zRot = 0.06f; leftLeg.zRot = -0.06f;
                }
                leftPants.copyFrom(leftLeg); rightPants.copyFrom(rightLeg);
                leftSleeve.copyFrom(leftArm); rightSleeve.copyFrom(rightArm);
            }
        }, 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
        addLayer(new Aneis(this));
    }

    /** 1.4.2: quantos anéis o Dario usa (a memória do Capítulo 3 mostra ele com os anéis que arrancou). */
    public static int aneis(RaceEntity e) {
        return switch (e.role()) {
            case "dario" -> 1;
            case "dario_memoria" -> 4;
            case "dario_parallax", "eco_parallax" -> 8;
            default -> 0;
        };
    }

    /** O Dario é Lanterna: brilha como o jogador de anel ligado (verde; amarelo-ouro na memória, já tomado pelo medo). */
    public static int brilho(RaceEntity e) {
        return switch (e.role()) {
            case "dario" -> 0x2BD94A;
            case "dario_memoria", "dario_parallax", "eco_parallax" -> 0xF2C230;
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

    /**
     * Quanto este Terrano está voando: -1 = não está no ar sem gravidade (anda normal), 0..0.5 = pairando,
     * acima de 0.5 = voando rápido (o corpo deita na direção do voo).
     */
    static float voo(RaceEntity e, float pt) {
        if (!e.isNoGravity() || e.onGround()) return -1;
        double dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
        double h = Math.sqrt(dx * dx + dz * dz);
        return (float) Math.min(1, h / 0.25);
    }

    @Override
    public void render(RaceEntity e, float yaw, float pt, com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, int luz) {
        if (voo(e, pt) >= 0) e.walkAnimation.setSpeed(0);   // sem o passo de caminhada no ar
        super.render(e, yaw, pt, ps, buf, luz);
    }

    @Override
    protected void setupRotations(RaceEntity e, com.mojang.blaze3d.vertex.PoseStack ps, float bob, float yaw, float pt) {
        super.setupRotations(e, ps, bob, yaw, pt);
        float v = voo(e, pt);
        if (v < 0) return;
        if (v > 0.5f) {
            // vira o corpo para onde está indo e deita (estilo super-herói)
            double dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
            float rumo = (float) Math.toDegrees(Math.atan2(-dx, dz));
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - rumo));
            float deita = 75f * Math.min(1f, (v - 0.5f) * 2.5f);
            ps.translate(0, 0.9, 0);
            ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-deita));
            ps.translate(0, -0.9, 0);
        } else {
            // pairando: um leve balanço
            ps.translate(0, net.minecraft.util.Mth.sin((e.tickCount + pt) * 0.08f) * 0.06, 0);
        }
    }

    /** 2.9.0: a skin do jogador que virou o Parallax (o eco dele aparece com ela). */
    private static ResourceLocation skinDoParallax() {
        String[] d = com.lanterna.parallax.Dominio.DONO_CLIENTE;
        if (d[0].isEmpty()) return net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin();
        java.util.UUID id = java.util.UUID.fromString(d[0]);
        var mc = net.minecraft.client.Minecraft.getInstance();
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
        if (info != null) return info.getSkinLocation();
        var perfil = new com.mojang.authlib.GameProfile(id, d[1]);
        if (!d[2].isEmpty()) perfil.getProperties().put("textures", new com.mojang.authlib.properties.Property("textures", d[2], d[3].isEmpty() ? null : d[3]));
        return mc.getSkinManager().getInsecureSkinLocation(perfil);
    }

    @Override
    public ResourceLocation getTextureLocation(RaceEntity e) {
        String r = e.role();
        if (r.equals("cientista") || r.equals("assistente")) return LanternaMod.id("textures/entity/terrano/terrano_cientista.png");
        if (r.equals("seguranca")) return LanternaMod.id("textures/entity/terrano/terrano_seguranca.png");
        if (r.equals("eco_parallax")) return skinDoParallax();
        if (r.equals("dario_parallax")) return LanternaMod.id("textures/entity/terrano/terrano_dario_parallax2.png");
        if (r.equals("dario_memoria")) return LanternaMod.id("textures/entity/terrano/terrano_dario_parallax.png");
        if (r.equals("dario")) return LanternaMod.id("textures/entity/terrano/terrano_dario.png");
        return MORADORES[Math.floorMod(e.getUUID().hashCode(), 4)];
    }
}
