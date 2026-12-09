package com.lanterna.client.space;

import com.lanterna.space.SpaceBodies;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Céu do espaço: fundo preto, milhares de estrelas e os corpos celestes (Terra, planetas, Sol).
 *
 * Os planetas são desenhados como esferas de verdade, iluminadas pelo Sol (lado dia e lado noite),
 * com uma atmosfera brilhando na borda. Mesmo a milhares de blocos de distância eles aparecem
 * no tamanho certo, e vão crescendo conforme você se aproxima.
 */
public class SpaceSkyEffects extends DimensionSpecialEffects {
    /** Distância máxima em que os corpos são desenhados (mantém tudo dentro do campo de visão da câmera). */
    static final double DRAW_LIMIT = 150.0;
    private static final int LAT = 32;
    private static final int LON = 64;

    private VertexBuffer stars;

    public SpaceSkyEffects() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return Vec3.ZERO;
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                double camX, double camY, double camZ, Matrix4f projectionMatrix) {
        return true; // sem nuvens no espaço
    }

    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, net.minecraft.client.renderer.LightTexture lightTexture,
                                     double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        drawStars(poseStack, projectionMatrix);
        ProibidoRender.desenhar(poseStack.last().pose(), camera.getPosition(), ticks + partialTick);   // 1.8.0
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        drawBodies(level, poseStack, camera, ticks + partialTick);
        VisaoLongeCliente.desenharCeu(poseStack.last().pose(), camera.getPosition(), partialTick);

        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        return true;
    }

    // ===================== Estrelas =====================

    private void drawStars(PoseStack poseStack, Matrix4f projection) {
        if (stars == null) buildStars();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        stars.bind();
        stars.drawWithShader(poseStack.last().pose(), projection, GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
    }

    private void buildStars() {
        RandomSource r = RandomSource.create(10842L);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 3500; ++i) {
            double x = r.nextFloat() * 2 - 1, y = r.nextFloat() * 2 - 1, z = r.nextFloat() * 2 - 1;
            double size = 0.08 + r.nextFloat() * 0.22;
            double len = x * x + y * y + z * z;
            if (len >= 1.0 || len <= 0.01) continue;
            len = 1.0 / Math.sqrt(len);
            x *= len; y *= len; z *= len;
            double px = x * 100, py = y * 100, pz = z * 100;
            double yaw = Math.atan2(x, z), sinYaw = Math.sin(yaw), cosYaw = Math.cos(yaw);
            double pitch = Math.atan2(Math.sqrt(x * x + z * z), y), sinPitch = Math.sin(pitch), cosPitch = Math.cos(pitch);
            double spin = r.nextDouble() * Math.PI * 2, sinSpin = Math.sin(spin), cosSpin = Math.cos(spin);

            // Cor: quase todas brancas, algumas azuladas, amareladas ou avermelhadas
            int kind = r.nextInt(10);
            float bright = 0.55f + r.nextFloat() * 0.45f;
            float cr = bright, cg = bright, cb = bright;
            if (kind == 0) { cr *= 0.7f; cg *= 0.8f; }
            else if (kind == 1) { cb *= 0.7f; }
            else if (kind == 2) { cg *= 0.7f; cb *= 0.6f; }

            for (int j = 0; j < 4; ++j) {
                double a = ((j & 2) - 1) * size;
                double c = ((j + 1 & 2) - 1) * size;
                double d = a * cosSpin - c * sinSpin;
                double e = c * cosSpin + a * sinSpin;
                double f = d * sinPitch;
                double g = -d * cosPitch;
                double h = g * sinYaw - e * cosYaw;
                double k = e * sinYaw + g * cosYaw;
                b.vertex(px + h, py + f, pz + k).color(cr, cg, cb, 1f).endVertex();
            }
        }
        BufferBuilder.RenderedBuffer rendered = b.end();
        stars = new VertexBuffer(VertexBuffer.Usage.STATIC);
        stars.bind();
        stars.upload(rendered);
        VertexBuffer.unbind();
    }

    // ===================== Corpos celestes =====================

    private void drawBodies(ClientLevel level, PoseStack poseStack, Camera camera, float time) {
        Vec3 cam = camera.getPosition();
        List<SpaceBodies.Body> sorted = new ArrayList<>(SpaceBodies.near(cam, 3));
        if (!com.lanterna.client.mission.ClientLoreData.geneseRevealed()) sorted.removeIf(b -> SpaceBodies.isHidden(b.id()));
        sorted.removeIf(b -> b == SpaceBodies.SUN);   // o Sol agora é desenhado como os outros sóis (Perigos)
        // planetas, sóis e buracos negros juntos, do mais longe para o mais perto
        List<Object> todos = new ArrayList<>(sorted);
        todos.addAll(com.lanterna.space.Perigos.near(cam, 3));
        todos.sort(Comparator.comparingDouble((Object o) -> o instanceof SpaceBodies.Body b ? b.center().distanceToSqr(cam)
                : ((com.lanterna.space.Perigos.Perigo) o).centro().distanceToSqr(cam)).reversed());

        Matrix4f pose = poseStack.last().pose();
        RenderSystem.enableCull();
        for (Object obj : todos) {
            if (obj instanceof com.lanterna.space.Perigos.Perigo h) {
                PerigosRender.desenhar(pose, cam, h, time);
                continue;
            }
            SpaceBodies.Body body = (SpaceBodies.Body) obj;
            Vec3 rel = body.center().subtract(cam);
            double dist = rel.length();
            if (dist <= body.radius()) continue;
            if (body.radius() / dist < 0.0025 && body != SpaceBodies.SUN) continue; // pequeno demais para aparecer

            // Encolhe o corpo inteiro (inclusive o lado de trás) para caber no alcance da câmera,
            // mantendo o mesmo tamanho aparente
            double scale = Math.min(1.0, DRAW_LIMIT / (dist + body.radius()));
            Vec3 pos = rel.scale(scale);
            float radius0 = (float) (body.radius() * scale);
            // 2.10.0: o planeta sendo devorado pelo Parallax encolhe
            float radius = radius0 * com.lanterna.client.entidades.DevorarCliente.escala(body.id(), time % 1f);
            boolean isSun = body == SpaceBodies.SUN;
            Vec3 sunDir = SpaceBodies.SUN.center().subtract(body.center()).normalize();
            float spin = isSun ? 0f : time * 0.00012f * (float) (300.0 / body.radius());

            // 0.54.1: Ryut partida ao meio, sem atmosfera
            if ("ryut".equals(body.id()) && com.lanterna.client.necron.ClientSaga.ryutPartida) {
                RyutPartida.desenhar(pose, pos, radius, sunDir, time);
                continue;
            }
            // Planeta (os gerados ganham textura na hora, a partir da semente deles)
            if (body.procedural() != null) PlanetTextures.ensure(body);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, body.texture());
            RenderSystem.defaultBlendFunc();
            // Menos detalhe para planetas que aparecem pequenininhos (e nada para os que nem aparecem)
            double apparent = body.radius() / dist;
            int lat = apparent > 0.05 ? LAT : apparent > 0.012 ? 12 : 8;
            int lon = apparent > 0.05 ? LON : apparent > 0.012 ? 24 : 16;
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int i = 0; i < lat; i++) {
                for (int j = 0; j < lon; j++) {
                    // Ordem anti-horária vista de fora: desenha só o lado virado para a câmera
                    vertex(b, pose, pos, radius, i, j, lat, lon, sunDir, isSun, spin);
                    vertex(b, pose, pos, radius, i, j + 1, lat, lon, sunDir, isSun, spin);
                    vertex(b, pose, pos, radius, i + 1, j + 1, lat, lon, sunDir, isSun, spin);
                    vertex(b, pose, pos, radius, i + 1, j, lat, lon, sunDir, isSun, spin);
                }
            }
            BufferUploader.drawWithShader(b.end());

            // Atmosfera: brilho na borda (mais forte onde a luz passa de raspão)
            // Bem perto da superfície a atmosfera vira só um leve brilho (senão vira névoa)
            float closeness = (float) Mth.clamp((dist - body.radius()) / (body.radius() * 0.6), 0.15, 1.0);
            if (apparent > 0.012 || isSun) {
                drawAtmosphere(pose, pos, radius * (isSun ? 1.25f : 1.06f), body.atmosphere(), (isSun ? 0.9f : 0.75f) * closeness);
            }
            com.lanterna.client.entidades.DevorarCliente.desenhar(pose, body.id(), pos, radius, radius0, time, time % 1f);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.enableCull();
            // Planeta de guilda: campo de escudo na cor da Tropa e o símbolo da guilda virado para você
            var dono = com.lanterna.client.guilda.ClientGuildas.planeta(body.id());
            if (dono != null && apparent > 0.004) {
                var gd = com.lanterna.client.guilda.ClientGuildas.guilda(dono.guilda());
                if (gd != null) drawGuild(pose, pos, radius, gd, dono, time);
            }
        }
    }

    private static void drawGuild(Matrix4f pose, Vec3 center, float radius, com.lanterna.guilda.GuildasSyncPacket.G g,
                                  com.lanterna.guilda.GuildasSyncPacket.P p, float time) {
        boolean escudo = com.lanterna.client.guilda.ClientGuildas.escudoRestante(p) > 0;
        int color = p.invadindo() ? 0xFF3030 : g.cor();
        float pulse = 0.75f + 0.25f * Mth.sin(time * (p.invadindo() ? 0.4f : 0.06f));
        float strength = (escudo ? 1.0f : 0.45f) * pulse;
        float r = ((color >> 16) & 0xFF) / 255f, gg = ((color >> 8) & 0xFF) / 255f, bl = (color & 0xFF) / 255f;
        float shell = radius * 1.16f;
        // bolha (brilho na borda) e malha do campo
        drawAtmosphere(pose, center, shell, color, 1.6f * strength);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        Vec3 toCam = center.scale(-1).normalize();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        int lat = 12, lon = 24;
        float spin = time * 0.0004f;
        for (int i = 1; i < lat; i++) for (int j = 0; j < lon; j++) {
            gridLine(b, pose, center, shell, i, j, i, j + 1, lat, lon, spin, toCam, r, gg, bl, 0.35f * strength);
            gridLine(b, pose, center, shell, i, j, i + 1, j, lat, lon, spin, toCam, r, gg, bl, 0.35f * strength);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.defaultBlendFunc();
        // símbolo
        Vec3 right = new Vec3(0, 1, 0).cross(toCam);
        if (right.lengthSqr() < 1e-6) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = toCam.cross(right).normalize();
        Vec3 c = center.add(toCam.scale(shell * 1.01));
        float s = radius * 0.28f;
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, com.lanterna.client.guilda.ClientGuildas.simbolo(g.id()));
        float a = escudo ? 0.95f : 0.6f;
        BufferBuilder q = Tesselator.getInstance().getBuilder();
        q.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Vec3[] cs = {c.add(right.scale(-s)).add(up.scale(s)), c.add(right.scale(-s)).add(up.scale(-s)),
                c.add(right.scale(s)).add(up.scale(-s)), c.add(right.scale(s)).add(up.scale(s))};
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        RenderSystem.disableCull();
        for (int k = 0; k < 4; k++) q.vertex(pose, (float) cs[k].x, (float) cs[k].y, (float) cs[k].z).uv(uv[k][0], uv[k][1]).color(1f, 1f, 1f, a).endVertex();
        BufferUploader.drawWithShader(q.end());
        RenderSystem.enableCull();
    }

    private static void gridLine(BufferBuilder b, Matrix4f pose, Vec3 c, float radius, int i0, int j0, int i1, int j1, int lat, int lon,
                                 float spin, Vec3 toCam, float r, float g, float bl, float alpha) {
        for (int[] v : new int[][]{{i0, j0}, {i1, j1}}) {
            float theta = (float) Math.PI * v[0] / lat;
            float phi = (float) Math.PI * 2 * v[1] / lon + spin;
            float nx = Mth.sin(theta) * Mth.cos(phi), ny = Mth.cos(theta), nz = Mth.sin(theta) * Mth.sin(phi);
            float facing = (float) (nx * toCam.x + ny * toCam.y + nz * toCam.z);
            float a = alpha * Mth.clamp(0.35f + facing * 0.65f, 0.1f, 1f);
            b.vertex(pose, (float) (c.x + nx * radius), (float) (c.y + ny * radius), (float) (c.z + nz * radius)).color(r, g, bl, a).endVertex();
        }
    }

    static void vertex(BufferBuilder b, Matrix4f pose, Vec3 center, float radius, int lat, int lon,
                               int latN, int lonN, Vec3 sunDir, boolean isSun, float spin) {
        float theta = (float) Math.PI * lat / latN;           // 0 = polo norte
        float phi = (float) Math.PI * 2 * lon / lonN;
        float nx = Mth.sin(theta) * Mth.cos(phi);
        float ny = Mth.cos(theta);
        float nz = Mth.sin(theta) * Mth.sin(phi);
        float light;
        if (isSun) {
            light = 1f;
        } else {
            float d = (float) (nx * sunDir.x + ny * sunDir.y + nz * sunDir.z);
            // Lado da noite não fica preto: um pouco de luz refletida das estrelas
            light = Mth.clamp(0.22f + Math.max(0f, d) * 0.9f, 0.22f, 1f);
        }
        b.vertex(pose, (float) (center.x + nx * radius), (float) (center.y + ny * radius), (float) (center.z + nz * radius))
                .uv((float) lon / lonN + spin, (float) lat / latN)
                .color(light, light, light, 1f)
                .endVertex();
    }

    static void drawAtmosphere(Matrix4f pose, Vec3 center, float radius, int color, float strength) {
        float r = ((color >> 16) & 0xFF) / 255f, g = ((color >> 8) & 0xFF) / 255f, bl = (color & 0xFF) / 255f;
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        Vec3 toCam = center.scale(-1).normalize();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int lat = 24, lon = 48;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                atmoVertex(b, pose, center, radius, i, j, lat, lon, toCam, r, g, bl, strength);
                atmoVertex(b, pose, center, radius, i, j + 1, lat, lon, toCam, r, g, bl, strength);
                atmoVertex(b, pose, center, radius, i + 1, j + 1, lat, lon, toCam, r, g, bl, strength);
                atmoVertex(b, pose, center, radius, i + 1, j, lat, lon, toCam, r, g, bl, strength);
            }
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.defaultBlendFunc();
    }

    private static void atmoVertex(BufferBuilder b, Matrix4f pose, Vec3 center, float radius, int i, int j, int lat, int lon,
                                   Vec3 toCam, float r, float g, float bl, float strength) {
        float theta = (float) Math.PI * i / lat;
        float phi = (float) Math.PI * 2 * j / lon;
        float nx = Mth.sin(theta) * Mth.cos(phi), ny = Mth.cos(theta), nz = Mth.sin(theta) * Mth.sin(phi);
        float facing = (float) Math.abs(nx * toCam.x + ny * toCam.y + nz * toCam.z);
        float rim = (1f - facing);
        float alpha = Mth.clamp(rim * rim * strength, 0f, 1f);
        b.vertex(pose, (float) (center.x + nx * radius), (float) (center.y + ny * radius), (float) (center.z + nz * radius))
                .color(r, g, bl, alpha).endVertex();
    }
}
