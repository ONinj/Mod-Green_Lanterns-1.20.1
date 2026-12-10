package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 2.7.2: no espaço, as formas dos Arautos e as entidades vagando aparecem de longe. O jogo corta o que fica além da
 * distância de visão, então elas são puxadas para perto da câmera e encolhidas na mesma proporção (o tamanho na tela
 * fica o de verdade), e ganham um brilho na cor delas que nunca fica menor que um pontinho de estrela.
 */
public final class Longe {
    private static final ResourceLocation BRILHO = LanternaMod.id("textures/space/brilho_longe.png");
    /** Até onde a câmera desenha sem cortar (as coisas mais longe são puxadas para dentro disso). */
    public static final double PERTO = 150.0;

    /** Quanto encolher (e puxar) algo a esta distância. */
    public static float k(double dist, double raio) {
        return (float) Math.min(1.0, PERTO / Math.max(1, dist + raio));
    }

    /**
     * O brilho na cor (rel = posição relativa à câmera, já puxada; raio = tamanho real também já encolhido).
     * Some quando a criatura é grande o bastante na tela para ser vista sozinha.
     */
    public static void brilho(Matrix4f pose, Camera cam, Vec3 rel, float raio, int cor, float tempo) {
        double d = rel.length();
        if (d < 1) return;
        float aparente = (float) (raio / d);
        if (aparente > 0.05f) return;
        float forca = aparente > 0.02f ? (0.05f - aparente) / 0.03f : 1f;
        // nunca menor que ~0,9 grau na tela; pulsa devagar
        float s = (float) Math.max(raio * 1.6, d * 0.034) * (1f + 0.12f * (float) Math.sin(tempo * 0.12));
        Vector3f esq = new Vector3f(cam.getLeftVector()), cima = new Vector3f(cam.getUpVector());
        float r = ((cor >> 16) & 255) / 255f, g = ((cor >> 8) & 255) / 255f, b = (cor & 255) / 255f;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, BRILHO);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        quad(bb, pose, rel, s, esq, cima, r, g, b, 0.95f * forca);
        quad(bb, pose, rel, s * 0.35f, esq, cima, 1f, 1f, 1f, 0.8f * forca);   // o miolo claro
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }

    private static void quad(BufferBuilder b, Matrix4f m, Vec3 c, float s, Vector3f esq, Vector3f cima, float r, float g, float bl, float a) {
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        float ex = esq.x() * s, ey = esq.y() * s, ez = esq.z() * s, cx = cima.x() * s, cy = cima.y() * s, cz = cima.z() * s;
        b.vertex(m, x - ex - cx, y - ey - cy, z - ez - cz).uv(0, 1).color(r, g, bl, a).endVertex();
        b.vertex(m, x + ex - cx, y + ey - cy, z + ez - cz).uv(1, 1).color(r, g, bl, a).endVertex();
        b.vertex(m, x + ex + cx, y + ey + cy, z + ez + cz).uv(1, 0).color(r, g, bl, a).endVertex();
        b.vertex(m, x - ex + cx, y - ey + cy, z - ez + cz).uv(0, 0).color(r, g, bl, a).endVertex();
    }

    private Longe() {}
}
