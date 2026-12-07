package com.lanterna.especies.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import com.lanterna.especies.TemEspecie;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

/**
 * Modelo de uma espécie:
 *   geo:        geo/entity/especie_<id>.geo.json
 *   textura:    textures/entity/especie_<id>_v<n>.png  (+ _glowmask)
 *               ou textures/entity/corrupcao_<id>.png quando isCorrompido()
 *   animações:  animations/entity/especie_<id>.animation.json (misc.extra)
 *               e, como fallback, animations/entity/corpo_<tipo>.animation.json (todas as do corpo)
 */
public class EspecieGeoModel<T extends Entity & GeoAnimatable & TemEspecie> extends GeoModel<T> {
    private final String modid;

    public EspecieGeoModel(String modid) { this.modid = modid; }

    private ResourceLocation rl(String p) { return new ResourceLocation(modid, p); }

    @Override public ResourceLocation getModelResource(T e) {
        return rl("geo/entity/especie_" + e.getEspecie() + ".geo.json");
    }
    @Override public ResourceLocation getTextureResource(T e) {
        if (e.isCorrompido()) return rl("textures/entity/corrupcao_" + e.getEspecie() + ".png");
        return rl("textures/entity/especie_" + e.getEspecie() + "_v" + e.getVariantePele() + ".png");
    }
    @Override public ResourceLocation getAnimationResource(T e) {
        return rl("animations/entity/especie_" + e.getEspecie() + ".animation.json");
    }
    @Override public ResourceLocation[] getAnimationResourceFallbacks(T e) {
        return new ResourceLocation[] { rl("animations/entity/corpo_" + e.getTipoCorpo() + ".animation.json") };
    }
    /**
     * 1.6.1: o Lanterna ferido deitado no espaço: braços e pernas abertos (ou retos, dentro da cúpula), sem o anel, e o
     * braço esquerdo faltando em quem perdeu. Os ossos são do modelo (compartilhados), então tudo é posto de volta
     * em quem não está ferido.
     */
    @Override
    public void setCustomAnimations(T e, long id, software.bernie.geckolib.core.animation.AnimationState<T> st) {
        super.setCustomAnimations(e, id, st);
        int f = e instanceof com.lanterna.especies.LanternaEntity l ? l.ferido() : 0;
        var proc = getAnimationProcessor();
        for (String b : new String[]{"arm_l", "forearm_l", "hand_l", "roupa_ombreira_l", "anel", "emissor"}) {
            var osso = proc.getBone(b);
            if (osso == null) continue;
            boolean esconder = f != 0 && (b.equals("anel") || b.equals("emissor") || (f & com.lanterna.especies.LanternaEntity.FERIDO_SEM_BRACO) != 0);
            osso.setHidden(esconder);
        }
        if (f == 0) return;
        boolean aberto = (f & com.lanterna.especies.LanternaEntity.FERIDO_ABERTO) != 0;
        float tempo = (e.tickCount + st.getPartialTick()) * 0.03f + e.getId();
        gira(proc, "arm_r", 0, 0, aberto ? -1.55f + 0.05f * (float) Math.sin(tempo) : -0.08f);
        gira(proc, "arm_l", 0, 0, aberto ? 1.55f + 0.05f * (float) Math.sin(tempo + 1) : 0.08f);
        gira(proc, "forearm_r", 0, 0, aberto ? 0.3f : 0);
        gira(proc, "forearm_l", 0, 0, aberto ? -0.3f : 0);
        gira(proc, "leg_r", 0, 0, aberto ? -0.55f : -0.03f);
        gira(proc, "leg_l", 0, 0, aberto ? 0.55f : 0.03f);
        gira(proc, "shin_r", aberto ? 0.12f : 0, 0, 0);
        gira(proc, "shin_l", aberto ? 0.2f : 0, 0, 0);
        gira(proc, "head", aberto ? 0.15f : 0, aberto ? 0.35f : 0, 0);
        gira(proc, "body", 0, 0, 0);
        gira(proc, "capa", 0, 0, 0);
    }

    private static void gira(software.bernie.geckolib.core.animation.AnimationProcessor<?> proc, String nome, float x, float y, float z) {
        var b = proc.getBone(nome);
        if (b == null) return;
        b.setRotX(x); b.setRotY(y); b.setRotZ(z);
        b.setPosX(0); b.setPosY(0); b.setPosZ(0);
    }

    /** Lumi'ae e Aurith têm partes semitransparentes (corpo gelatinoso / asas). Corrompidos ficam opacos. */
    @Override public RenderType getRenderType(T e, ResourceLocation tex) {
        if (e.isTranslucida() && !e.isCorrompido()) return RenderType.entityTranslucent(tex);
        return RenderType.entityCutoutNoCull(tex);
    }
}
