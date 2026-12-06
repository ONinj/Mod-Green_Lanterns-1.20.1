package com.lanterna.client.hall;

import com.lanterna.LanternaMod;
import com.lanterna.hall.EstatuaEntity;
import com.lanterna.hall.HallHerois;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.texture.AutoGlowingTexture;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.0.3: a estátua 3D de um herói do Hall: o corpo (geo/entity/estatua_HEROI[_slim].geo.json, com a skin do jogador)
 * e a base (geo/entity/estatua_base_HEROI.geo.json: pedestal esculpido, anel, capa, selo, mochila...), que usam o mesmo
 * esqueleto. O texto da placa do pedestal é escrito aqui, no idioma do jogo.
 *
 * Skins (o dono troca sem mexer no código): textures/entity/estatua/HEROI.png (skin normal 64x64) ou HEROI_slim.png
 * (braço fino). Sem a skin, o corpo fica de mármore. O Shadow é uma sombra preta até a revelação.
 */
public class EstatuaRenderer extends GeoEntityRenderer<EstatuaEntity> {
    private static final ResourceLocation MARMORE = LanternaMod.id("textures/entity/estatua/marmore.png");
    static final float ESCALA = 1.25f;
    private static final Map<ResourceLocation, Boolean> EXISTE = new HashMap<>();

    public EstatuaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Modelo());
        withScale(ESCALA);
        addRenderLayer(new Base(this));
        addRenderLayer(new Anel(this));
        shadowRadius = 1.3f;
    }

    static boolean existe(ResourceLocation rl) {
        return EXISTE.computeIfAbsent(rl, r -> Minecraft.getInstance().getResourceManager().getResource(r).isPresent());
    }

    static boolean sombra(EstatuaEntity e) {
        return HallHerois.SHADOW.equals(e.heroi()) && !e.revelado();
    }

    /** Só para testes: uma skin para ver o corpo pintado. */
    public static ResourceLocation skinTeste;

    /** A skin do herói (null: mármore). */
    static ResourceLocation skin(EstatuaEntity e) {
        if (sombra(e)) return null;
        if (skinTeste != null) return skinTeste;
        ResourceLocation slim = LanternaMod.id("textures/entity/estatua/" + e.heroi() + "_slim.png");
        if (existe(slim)) return slim;
        ResourceLocation wide = LanternaMod.id("textures/entity/estatua/" + e.heroi() + ".png");
        return existe(wide) ? wide : null;
    }

    static class Modelo extends GeoModel<EstatuaEntity> {
        @Override
        public ResourceLocation getModelResource(EstatuaEntity e) {
            ResourceLocation s = skin(e);
            boolean fino = s != null && s.getPath().endsWith("_slim.png");
            return LanternaMod.id("geo/entity/estatua_" + e.heroi() + (fino ? "_slim" : "") + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(EstatuaEntity e) {
            ResourceLocation s = skin(e);
            return s == null ? MARMORE : s;
        }

        @Override
        public ResourceLocation getAnimationResource(EstatuaEntity e) {
            return LanternaMod.id("animations/entity/aelinos.animation.json");
        }

        @Override
        public RenderType getRenderType(EstatuaEntity e, ResourceLocation tex) {
            return RenderType.entityCutoutNoCull(tex);
        }
    }

    /** A sombra: o corpo todo preto. */
    @Override
    public Color getRenderColor(EstatuaEntity e, float pt, int light) {
        return sombra(e) ? Color.ofRGBA(0.05f, 0.05f, 0.06f, 1f) : Color.WHITE;
    }

    @Override
    protected void applyRotations(EstatuaEntity e, PoseStack pose, float age, float yaw, float pt) {
        super.applyRotations(e, pose, age, e.getYRot(), pt);
    }

    @Override
    public void render(EstatuaEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        float t = e.tamanho();
        shadowRadius = 1.3f * t;
        ps.pushPose();
        ps.scale(t, t, t);
        super.render(e, yaw, pt, ps, buf, luz);
        placa(e, ps, buf, luz);
        ps.popPose();
    }

    /** O anel do Shadow: o exclusivo dele (aço + luz laranja). */
    public static final ResourceLocation ANEL_SHADOW = LanternaMod.id("item/ring/anel_shadow");
    public static final ResourceLocation ANEL_SHADOW_LUZ = LanternaMod.id("item/ring/anel_shadow_luz");
    /** O anel do PizzaMan: o anel verde (Vontade) do mod. */
    public static final ResourceLocation ANEL_PIZZAMAN = LanternaMod.id("item/ring/anel_vontade_verde");

    /** Os modelos de anel que as estátuas usam (registrados como modelos extras). */
    public static void registrarModelos(net.minecraftforge.client.event.ModelEvent.RegisterAdditional ev) {
        ev.register(ANEL_SHADOW);
        ev.register(ANEL_SHADOW_LUZ);
        ev.register(ANEL_PIZZAMAN);
    }

    /**
     * O anel 3D na mão direita, no punho fechado (na face dos dedos), com a pedra para fora. Usa o modelo 3D do anel
     * (o mesmo formato dos itens do mod). Fica no osso do antebraço, então acompanha a pose da estátua.
     * Ajuste fino: ANEL_TAM (tamanho) e ANEL_ALTURA (pixels acima da ponta do punho).
     */
    private static class Anel extends GeoRenderLayer<EstatuaEntity> {
        static final float ANEL_TAM = 0.45f, ANEL_ALTURA = 1.9f;

        Anel(EstatuaRenderer r) { super(r); }

        @Override
        public void renderForBone(PoseStack pose, EstatuaEntity e, software.bernie.geckolib.cache.object.GeoBone bone, RenderType rt,
                                  MultiBufferSource buf, VertexConsumer vc, float pt, int light, int overlay) {
            if (!"forearm_r".equals(bone.getName())) return;
            boolean shadow = HallHerois.SHADOW.equals(e.heroi());
            ResourceLocation s = skin(e);
            float aw = s != null && s.getPath().endsWith("_slim.png") ? 3 : 4;
            // a ponta do punho no modelo (pedestal 18 + quadril; ver ferramentas/modelo_estatuas.py)
            float punho = 18 + (shadow ? 6.5f : 12f);
            // o Shadow tem o punho no chão (o anel na frente); o PizzaMan ergue o braço (o anel vira para o outro lado)
            float lado = shadow ? -1 : 1;
            var mm = Minecraft.getInstance().getModelManager();
            var mr = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
            VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS));
            pose.pushPose();
            pose.translate((4 + aw / 2) / 16f, (punho + ANEL_ALTURA) / 16f, lado * 1.75f / 16f);
            pose.mulPose(Axis.XP.rotationDegrees(lado * 90f));
            pose.scale(ANEL_TAM, ANEL_TAM, ANEL_TAM);
            pose.translate(-0.5f, -7.3f / 16f, -0.5f);
            if (shadow) {
                mr.renderModel(pose.last(), v, null, mm.getModel(ANEL_SHADOW), 1, 1, 1, Math.max(light, LightTexture.pack(8, 8)),
                        OverlayTexture.NO_OVERLAY, net.minecraftforge.client.model.data.ModelData.EMPTY, RenderType.cutout());
                mr.renderModel(pose.last(), v, null, mm.getModel(ANEL_SHADOW_LUZ), 1, 1, 1, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, net.minecraftforge.client.model.data.ModelData.EMPTY, RenderType.cutout());
            } else {
                mr.renderModel(pose.last(), v, null, mm.getModel(ANEL_PIZZAMAN), 1, 1, 1, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, net.minecraftforge.client.model.data.ModelData.EMPTY, RenderType.cutout());
            }
            pose.popPose();
            buf.getBuffer(rt);
        }
    }

    /** O pedestal e os detalhes, com a textura própria (e a luz do anel e do selo). */
    private static class Base extends GeoRenderLayer<EstatuaEntity> {
        Base(EstatuaRenderer r) { super(r); }

        @Override
        public void render(PoseStack pose, EstatuaEntity e, BakedGeoModel model, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
                           float pt, int light, int overlay) {
            BakedGeoModel b = GeckoLibCache.getBakedModels().get(LanternaMod.id("geo/entity/estatua_base_" + e.heroi() + ".geo.json"));
            if (b == null) return;
            ResourceLocation tex = LanternaMod.id("textures/entity/estatua/base_" + e.heroi() + ".png");
            RenderType tipo = RenderType.entityCutoutNoCull(tex);
            getRenderer().reRender(b, pose, buf, e, tipo, buf.getBuffer(tipo), pt, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            if (!sombra(e)) {
                RenderType brilho = AutoGlowingTexture.getRenderType(tex);
                getRenderer().reRender(b, pose, buf, e, brilho, buf.getBuffer(brilho), pt, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        }
    }

    /** O texto da placa, na frente do pedestal: hall.lanterna.placa.LIVRO.1..4. */
    private void placa(EstatuaEntity e, PoseStack ps, MultiBufferSource buf, int luz) {
        Font f = Minecraft.getInstance().font;
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - e.getYRot()));
        ps.scale(ESCALA, ESCALA, ESCALA);
        ps.translate(0, 11.25 / 16, -11.95 / 16);
        float larg = 17f / 16, alt = 7f / 16;
        float s = alt / 40f;
        String livro = e.livro();
        int n = 0;
        for (int i = 1; i <= 4; i++) if (net.minecraft.client.resources.language.I18n.exists("hall.lanterna.placa." + livro + "." + i)) n = i;
        float y0 = -(n * 10 - 1) / 2f;
        for (int i = 1; i <= n; i++) {
            Component t = Component.translatable("hall.lanterna.placa." + livro + "." + i);
            int w = f.width(t);
            float sl = Math.min(s * (i == 1 ? 1.3f : 1f), larg / Math.max(1, w));
            ps.pushPose();
            ps.translate(0, -(y0 + (i - 1) * 10 + 4.5f) * s, 0);
            ps.scale(-sl, -sl, sl);
            int cor = HallHerois.SHADOW.equals(e.heroi()) ? (i == 1 ? 0xD8DCE8 : 0x9AA0B0) : (i == 1 ? 0xFFE08A : 0xF0D8A8);
            f.drawInBatch(t, -w / 2f, -4.5f, cor, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
        ps.popPose();
    }
}
