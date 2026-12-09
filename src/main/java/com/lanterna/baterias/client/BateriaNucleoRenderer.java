package com.lanterna.baterias.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import com.lanterna.baterias.BateriaNucleoBlockEntity;
import com.lanterna.baterias.ModBaterias;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Registro (cliente):  BlockEntityRenderers.register(ModBaterias.NUCLEO_BE.get(), BateriaNucleoRenderer::new);
 */
public class BateriaNucleoRenderer extends GeoBlockRenderer<BateriaNucleoBlockEntity> {
    public BateriaNucleoRenderer(BlockEntityRendererProvider.Context ctx) {
        super(new Modelo());
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            // 2.7.0: a Bateria quebrada está apagada (sem brilho)
            @Override
            public void render(com.mojang.blaze3d.vertex.PoseStack ps, BateriaNucleoBlockEntity b, software.bernie.geckolib.cache.object.BakedGeoModel m,
                               RenderType rt, net.minecraft.client.renderer.MultiBufferSource buf, com.mojang.blaze3d.vertex.VertexConsumer vc,
                               float pt, int luz, int ov) {
                if (!quebrada(b)) super.render(ps, b, m, rt, buf, vc, pt, luz, ov);
            }
        });
    }

    static boolean quebrada(BateriaNucleoBlockEntity b) {
        return com.lanterna.parallax.Dominio.CLIENTE.contains(b.getTropa().corps().id().getPath());
    }

    /** Quebrada: cinza e escura, sem a cor viva da Tropa. */
    @Override
    public software.bernie.geckolib.core.object.Color getRenderColor(BateriaNucleoBlockEntity b, float pt, int luz) {
        return quebrada(b) ? software.bernie.geckolib.core.object.Color.ofRGBA(0.32f, 0.3f, 0.3f, 1f) : super.getRenderColor(b, pt, luz);
    }
    @Override public boolean shouldRenderOffScreen(BateriaNucleoBlockEntity be) { return true; }

    @Override public int getViewDistance() { return 256; }

    static class Modelo extends GeoModel<BateriaNucleoBlockEntity> {
        private static ResourceLocation rl(String p) { return new ResourceLocation(ModBaterias.MODID, p); }
        @Override public ResourceLocation getModelResource(BateriaNucleoBlockEntity b) { return rl("geo/block/bateria_central_" + b.getTropa().nome + (quebrada(b) ? "_quebrada" : "") + ".geo.json"); }
        @Override public ResourceLocation getTextureResource(BateriaNucleoBlockEntity b) { return rl("textures/block/bateria_central_" + b.getTropa().nome + ".png"); }
        @Override public ResourceLocation getAnimationResource(BateriaNucleoBlockEntity b) { return rl("animations/block/bateria_central_" + b.getTropa().nome + ".animation.json"); }
        /** vidro do núcleo e campo de energia são semitransparentes */
        @Override public RenderType getRenderType(BateriaNucleoBlockEntity b, ResourceLocation tex) { return RenderType.entityTranslucent(tex); }
    }
}
