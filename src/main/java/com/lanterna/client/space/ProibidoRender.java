package com.lanterna.client.space;

import com.lanterna.LanternaMod;
import com.lanterna.space.Setores;
import com.lanterna.space.SpaceBodies;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 1.8.0: o Setor Proibido visto do espaço.
 * <ul>
 *  <li>A galáxia: poeira cósmica redonda de uns 20 mil blocos, no estilo do disco do buraco negro (a mesma textura
 *      turbulenta, em várias camadas e com todas as cores misturadas), nuvens de poeira em volume (texturas em pixel),
 *      estrelas brilhando e mini sóis nas cores das sete entidades.</li>
 *  <li>O Portão das Entidades, no meio: modelado em blocos (cada "pixel" é um cubo de 4 blocos), com sombreamento por
 *      face como o do Minecraft. Um anel de pedra escura com borda dourada e runas, a luz de todas as cores girando
 *      dentro, sete cristais (um por entidade) apontando para fora com feixes de luz, a base em degraus flutuando
 *      com estalactites de cristal e fragmentos orbitando.</li>
 * </ul>
 * Tudo é desenhado com o truque do céu do espaço (encolhido em volta da câmera, mantendo o tamanho aparente).
 */
public final class ProibidoRender {
    /** O jogador é Arauto (o servidor avisa): vê o setor no mapa e pode ir pelo piloto automático. */
    public static boolean arauto;

    private static final ResourceLocation DISCO = LanternaMod.id("textures/space/disco_buraco.png");
    private static final ResourceLocation POEIRA = LanternaMod.id("dynamic/poeira_proibida");
    private static boolean poeiraPronta;

    /** As cores das sete entidades (verde, amarelo, vermelho, laranja, azul, índigo, violeta). */
    static final int[] CORES = {0x4CFF8A, 0xFFE040, 0xFF3A20, 0xFF9A30, 0x5ABAFF, 0x8A70FF, 0xFF6AD0};
    /** Tamanho de cada "pixel" do portão, em blocos. */
    private static final float B = 4f;

    private record Nuvem(Vec3 p, float tam, float r, float g, float b, float a, float giro, int tipo) {}
    private record Estrela(Vec3 p, float tam, float r, float g, float b, float fase) {}
    private record Sol(Vec3 p, float raio, int cor) {}
    /** Uma face do portão: 4 cantos (em pixels do portão), cor já sombreada e se brilha sozinha. */
    private record Face(float[] v, float r, float g, float b, boolean luz, float fase) {}
    private record Lasca(float raio, float tam, float vel, float fase, float incl, int cor) {}

    private static List<Nuvem> nuvens;
    private static List<Estrela> estrelas;
    private static List<Sol> sois;
    private static List<Face> faces;
    private static List<Lasca> lascas;
    /** O plano da galáxia (n = normal) e os eixos do portão (F = de frente para a Terra). */
    private static Vec3 n, u, w, F, R;
    private static final Vec3 U = new Vec3(0, 1, 0);

    // ====================================================================== montagem

    private static void montar() {
        if (nuvens != null) return;
        Vec3 c = Setores.CENTRO;
        Vec3 terra = SpaceBodies.EARTH.center().subtract(c);
        F = new Vec3(terra.x, 0, terra.z).normalize();
        R = U.cross(F).normalize();
        // a galáxia inclinada para quem chega da Terra ver a espiral de frente (e não de lado)
        n = F.scale(0.75).add(U.scale(0.66)).normalize();
        u = n.cross(U).normalize();
        w = n.cross(u).normalize();

        RandomSource r = RandomSource.create(0x5E70B0L);
        double RAIO = Setores.RAIO_PROIBIDO;
        nuvens = new ArrayList<>();
        int bracos = 4;
        for (int i = 0; i < 1500; i++) {
            int braco = i % bracos;
            double f = Math.pow(r.nextDouble(), 0.75);
            double raio = 350 + f * (RAIO - 900);
            double ang = braco * Math.PI * 2 / bracos + f * Math.PI * 2.4 + r.nextGaussian() * (0.22 + 0.25 * f);
            double alt = r.nextGaussian() * (180 + 650 * (1 - f));
            Vec3 p = c.add(u.scale(Math.cos(ang) * raio)).add(w.scale(Math.sin(ang) * raio)).add(n.scale(alt));
            float hue = (float) ((braco * 0.27 + f * 0.55 + r.nextDouble() * 0.18) % 1.0);
            int cor = Mth.hsvToRgb(hue, 0.55f + r.nextFloat() * 0.3f, 1f);
            float[] k = rgb(cor);
            if (f < 0.18) {   // miolo quente, quase branco
                float t = (float) (f / 0.18);
                k = new float[]{Mth.lerp(t, 1f, k[0]), Mth.lerp(t, 0.9f, k[1]), Mth.lerp(t, 0.7f, k[2])};
            }
            float tam = (float) (500 + r.nextDouble() * 1100 * (0.6 + f));
            float a = (float) (0.10 + r.nextDouble() * 0.12 + (1 - f) * 0.10);
            nuvens.add(new Nuvem(p, tam, k[0], k[1], k[2], a, r.nextFloat() * 6.28f, r.nextInt(4)));
        }
        estrelas = new ArrayList<>();
        for (int i = 0; i < 1100; i++) {
            double f = Math.sqrt(r.nextDouble());
            double raio = f * RAIO, ang = r.nextDouble() * Math.PI * 2;
            Vec3 p = c.add(u.scale(Math.cos(ang) * raio)).add(w.scale(Math.sin(ang) * raio)).add(n.scale(r.nextGaussian() * (250 + 500 * (1 - f))));
            int tipo = r.nextInt(6);
            float br = 0.8f + r.nextFloat() * 0.2f;
            float[] k = tipo == 0 ? new float[]{0.7f, 0.8f, 1f} : tipo == 1 ? new float[]{1f, 0.85f, 0.6f} : tipo == 2 ? rgb(CORES[r.nextInt(7)]) : new float[]{1f, 1f, 1f};
            estrelas.add(new Estrela(p, 6 + r.nextFloat() * 22, k[0] * br, k[1] * br, k[2] * br, r.nextFloat() * 6.28f));
        }
        sois = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            double raio = 1800 + r.nextDouble() * (RAIO - 2600), ang = Math.PI * 2 * i / 14 + r.nextDouble() * 0.4;
            Vec3 p = c.add(u.scale(Math.cos(ang) * raio)).add(w.scale(Math.sin(ang) * raio)).add(n.scale(r.nextGaussian() * 200));
            sois.add(new Sol(p, 70 + r.nextFloat() * 150, i < 7 ? CORES[i] : (i % 2 == 0 ? 0xFFF2C0 : 0xBFD8FF)));
        }
        lascas = new ArrayList<>();
        for (int i = 0; i < 28; i++)
            lascas.add(new Lasca(31 + r.nextFloat() * 16, 0.6f + r.nextFloat() * 1.4f, (0.004f + r.nextFloat() * 0.006f) * (r.nextBoolean() ? 1 : -1),
                    r.nextFloat() * 6.28f, (r.nextFloat() - 0.5f) * 0.9f, CORES[i % 7]));
        faces = portao();
    }

    // ---------------------------------------------------------------- o portão em pixels

    private static long chave(int x, int y, int z) { return ((long) (x + 512) << 22) | ((long) (y + 512) << 11) | (z + 512); }

    /** Cada pixel: cor e se brilha sozinho (1 = luz). */
    private static void px(Map<Long, int[]> m, int x, int y, int z, int cor, boolean luz) { m.put(chave(x, y, z), new int[]{x, y, z, cor, luz ? 1 : 0}); }

    private static int variar(int cor, int x, int y, int z, float q) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        float f = 1f + ((h & 0xFF) / 255f - 0.5f) * q;
        int r = Mth.clamp((int) (((cor >> 16) & 0xFF) * f), 0, 255), g = Mth.clamp((int) (((cor >> 8) & 0xFF) * f), 0, 255), b = Mth.clamp((int) ((cor & 0xFF) * f), 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    private static List<Face> portao() {
        Map<Long, int[]> m = new HashMap<>();
        int PEDRA = 0x3B2F5C, ESCURA = 0x251C3A, OURO = 0xD8B04A, RUNA = 0xB98CFF;
        // o anel: 3 de espessura, de dentro (18) para fora (24)
        for (int x = -25; x <= 25; x++)
            for (int y = -25; y <= 25; y++) {
                double r = Math.sqrt(x * x + y * y);
                if (r < 18 || r >= 24.5) continue;
                double ang = Math.atan2(y, x);
                int idx = (int) Math.floor((ang + Math.PI) / (Math.PI * 2) * 63);
                for (int z = -1; z <= 1; z++) {
                    if (r < 19.2) {
                        // a borda de dentro: a luz de todas as cores
                        px(m, x, y, z, Mth.hsvToRgb((float) ((ang + Math.PI) / (Math.PI * 2)), 0.6f, 1f), true);
                    } else if (r >= 23.4) {
                        px(m, x, y, z, z == 0 ? variar(ESCURA, x, y, z, 0.25f) : variar(OURO, x, y, z, 0.22f), false);
                    } else if (z != 0 && r >= 20.6 && r < 21.6 && idx % 3 == 0) {
                        px(m, x, y, z, RUNA, true);
                    } else {
                        px(m, x, y, z, variar(r < 20.2 ? ESCURA : PEDRA, x, y, z, 0.3f), false);
                    }
                }
            }
        // a moldura de ouro saliente na frente e atrás (um degrau a mais)
        for (int x = -25; x <= 25; x++)
            for (int y = -25; y <= 25; y++) {
                double r = Math.sqrt(x * x + y * y);
                if ((r >= 22.6 && r < 23.6) || (r >= 19.2 && r < 19.9))
                    for (int z : new int[]{-2, 2}) px(m, x, y, z, variar(OURO, x, y, z, 0.2f), false);
            }
        // os sete cristais, apontando para fora (e uma joia na borda de dentro)
        for (int k = 0; k < 7; k++) {
            double a = Math.PI / 2 + k * Math.PI * 2 / 7;
            double dx = Math.cos(a), dy = Math.sin(a), tx = -dy, ty = dx;
            for (int d = 0; d <= 11; d++) {
                int h = d < 4 ? 1 : d < 9 ? 1 : 0;
                int hz = d < 6 ? 1 : 0;
                for (int o = -h; o <= h; o++)
                    for (int z = -hz; z <= hz; z++) {
                        if (d >= 4 && d < 9 && Math.abs(o) == 1 && z != 0) continue;   // afina
                        int x = (int) Math.round(dx * (24 + d) + tx * o), y = (int) Math.round(dy * (24 + d) + ty * o);
                        if (d < 2) px(m, x, y, z, variar(OURO, x, y, z, 0.2f), false);
                        else px(m, x, y, z, variar(CORES[k], x, y, z, 0.18f), true);
                    }
            }
            for (int o = 0; o <= 1; o++) {
                int x = (int) Math.round(dx * 17.6 + tx * o * 0.9), y = (int) Math.round(dy * 17.6 + ty * o * 0.9);
                px(m, x, y, 0, CORES[k], true);
            }
        }
        // a base em degraus, flutuando debaixo do anel
        for (int t = 0; t < 4; t++) {
            int hx = 7 + t * 5, hz = 3 + t * 2;
            for (int yy = 0; yy < 2; yy++) {
                int y = -24 - t * 2 - yy;
                for (int x = -hx; x <= hx; x++)
                    for (int z = -hz; z <= hz; z++) {
                        boolean borda = (Math.abs(x) == hx || Math.abs(z) == hz) && yy == 0;
                        px(m, x, y, z, borda ? 0x9A6CFF : variar(yy == 0 ? PEDRA : ESCURA, x, y, z, 0.3f), borda);
                    }
            }
        }
        // as estalactites de cristal debaixo da base
        RandomSource r = RandomSource.create(77L);
        for (int i = 0; i < 16; i++) {
            int x = r.nextInt(37) - 18, z = r.nextInt(17) - 8, len = 3 + r.nextInt(7);
            int cor = CORES[i % 7];
            for (int d = 0; d < len; d++) px(m, x, -32 - d, z, variar(cor, x, d, z, 0.2f), d > 0);
        }
        // as faces de fora (as escondidas entre dois pixels não são desenhadas)
        int[][] dirs = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
        float[] sombra = {1f, 0.5f, 0.7f, 0.7f, 0.85f, 0.85f};
        List<Face> out = new ArrayList<>();
        for (int[] p : m.values()) {
            for (int d = 0; d < 6; d++) {
                int[] dd = dirs[d];
                if (m.containsKey(chave(p[0] + dd[0], p[1] + dd[1], p[2] + dd[2]))) continue;
                float s = p[4] == 1 ? 1f : sombra[d];
                float[] k = rgb(p[3]);
                out.add(new Face(cantos(p[0], p[1], p[2], d), k[0] * s, k[1] * s, k[2] * s, p[4] == 1, (p[0] * 0.3f + p[1] * 0.2f)));
            }
        }
        return out;
    }

    /** Os 4 cantos de uma face do cubo (x,y,z) virada para a direção d, no sentido anti-horário visto de fora. */
    private static float[] cantos(int x, int y, int z, int d) {
        float x0 = x - 0.5f, x1 = x + 0.5f, y0 = y - 0.5f, y1 = y + 0.5f, z0 = z - 0.5f, z1 = z + 0.5f;
        return switch (d) {
            case 0 -> new float[]{x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
            case 1 -> new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1};
            case 2 -> new float[]{x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1};
            case 3 -> new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0};
            case 4 -> new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1};
            default -> new float[]{x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0};
        };
    }

    // ---------------------------------------------------------------- a textura da poeira (em pixels)

    private static void poeira() {
        if (poeiraPronta) return;
        poeiraPronta = true;
        NativeImage img = new NativeImage(64, 64, false);
        for (int v = 0; v < 4; v++) {
            RandomSource r = RandomSource.create(900 + v);
            float[][] g = new float[9][9];
            for (float[] l : g) for (int i = 0; i < 9; i++) l[i] = r.nextFloat();
            float[][] g2 = new float[17][17];
            for (float[] l : g2) for (int i = 0; i < 17; i++) l[i] = r.nextFloat();
            int ox = (v % 2) * 32, oy = (v / 2) * 32;
            for (int y = 0; y < 32; y++)
                for (int x = 0; x < 32; x++) {
                    float n1 = interp(g, x / 4f, y / 4f), n2 = interp(g2, x / 2f, y / 2f);
                    float ruido = n1 * 0.65f + n2 * 0.35f;
                    float dx = (x - 15.5f) / 16f, dy = (y - 15.5f) / 16f;
                    float queda = Mth.clamp(1f - (dx * dx + dy * dy), 0, 1);
                    float a = Mth.clamp((ruido * 1.5f - 0.35f) * queda * 1.6f, 0, 1);
                    int al = (int) (a * 255), br = (int) (200 + 55 * ruido);
                    img.setPixelRGBA(ox + x, oy + y, (al << 24) | (br << 16) | (br << 8) | br);
                }
        }
        Minecraft.getInstance().getTextureManager().register(POEIRA, new DynamicTexture(img));
    }

    private static float interp(float[][] g, float x, float y) {
        int x0 = (int) x, y0 = (int) y;
        float fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        return Mth.lerp(fy, Mth.lerp(fx, g[y0][x0], g[y0][x0 + 1]), Mth.lerp(fx, g[y0 + 1][x0], g[y0 + 1][x0 + 1]));
    }

    // ====================================================================== desenho

    static void desenhar(Matrix4f pose, Vec3 cam, float time) {
        Vec3 c = Setores.CENTRO;
        double dist = cam.distanceTo(c);
        if (dist > 1_600_000) return;
        montar();
        poeira();
        double RAIO = Setores.RAIO_PROIBIDO;
        double s = SpaceSkyEffects.DRAW_LIMIT / (dist + RAIO * 1.2);
        // de longe a galáxia some aos poucos (a 600 mil blocos ela é um borrão de luz)
        float longe = (float) Mth.clamp(1.4 - dist / 900_000.0, 0.35, 1.0);
        // por dentro, as nuvens se somam (ficava tudo branco): mais fraco quanto mais para o miolo
        longe *= (float) (0.3 + 0.7 * Mth.clamp((dist - RAIO * 0.2) / (RAIO * 1.3), 0, 1));

        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        discos(pose, cam, s, time, longe);
        nuvens(pose, cam, s, time, longe);
        brilho(pose, c.subtract(cam).scale(s), (float) (2600 * s), new float[]{1f, 0.85f, 0.65f}, 0.55f * longe);
        brilho(pose, c.subtract(cam).scale(s), (float) (9000 * s), new float[]{0.7f, 0.5f, 1f}, 0.18f * longe);
        estrelas(pose, cam, s, time, dist);
        for (Sol sol : sois) sol(pose, cam, s, sol, time, dist);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();

        if (dist < 80_000) portao(pose, cam, time);
    }

    private static float[] rgb(int c) { return new float[]{((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f}; }

    private static void v(BufferBuilder b, Matrix4f pose, Vec3 p, float r, float g, float bl, float a) {
        b.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(r, g, bl, a).endVertex();
    }

    /** O disco da galáxia: a textura do buraco negro em espiral, três camadas, todas as cores. */
    private static void discos(Matrix4f pose, Vec3 cam, double s, float time, float longe) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, DISCO);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Vec3 c = Setores.CENTRO.subtract(cam).scale(s);
        int seg = 120, aneis = 14;
        double R0 = 250, R1 = Setores.RAIO_PROIBIDO;
        float[] camadas = {-260, 0, 260}, forcas = {0.45f, 1f, 0.45f};
        // vista de lado o disco fica fino: some um pouco para não virar uma linha forte
        Vec3 toCam = cam.subtract(Setores.CENTRO).normalize();
        float frente = (float) (0.35 + 0.65 * Math.abs(toCam.dot(n)));
        for (int L = 0; L < 3; L++) {
            Vec3 cc = c.add(n.scale(camadas[L] * s));
            for (int a = 0; a < aneis; a++) {
                float fa = (float) a / aneis, fb = (float) (a + 1) / aneis;
                double ra = (R0 + (R1 - R0) * fa * fa) * s, rb = (R0 + (R1 - R0) * fb * fb) * s;
                for (int k = 0; k < seg; k++) {
                    double t0 = Math.PI * 2 * k / seg, t1 = Math.PI * 2 * (k + 1) / seg;
                    dv(b, pose, cc, ra, t0, fa, (float) k / seg, time, L, forcas[L] * frente * longe);
                    dv(b, pose, cc, ra, t1, fa, (float) (k + 1) / seg, time, L, forcas[L] * frente * longe);
                    dv(b, pose, cc, rb, t1, fb, (float) (k + 1) / seg, time, L, forcas[L] * frente * longe);
                    dv(b, pose, cc, rb, t0, fb, (float) k / seg, time, L, forcas[L] * frente * longe);
                }
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void dv(BufferBuilder b, Matrix4f pose, Vec3 c, double rad, double t, float f, float k, float time, int camada, float forca) {
        Vec3 p = c.add(u.scale(Math.cos(t) * rad)).add(w.scale(Math.sin(t) * rad));
        float hue = (k * 2 + f * 0.7f + camada * 0.21f + time * 0.00005f) % 1f;
        float[] cor = rgb(Mth.hsvToRgb(hue, 0.65f, 1f));
        if (f < 0.25f) { float q = f / 0.25f; cor = new float[]{Mth.lerp(q, 1f, cor[0]), Mth.lerp(q, 0.92f, cor[1]), Mth.lerp(q, 0.75f, cor[2])}; }
        // os braços: mais luz onde a espiral passa
        float braco = 0.55f + 0.45f * Mth.sin((float) (t * 4 - f * 15 + camada));
        float alpha = forca * braco * (float) Math.pow(1 - f, 0.8) * 0.75f;
        float tu = k * 3 + f * 1.6f + camada * 0.33f - time * 0.0004f / (0.3f + f);
        b.vertex(pose, (float) p.x, (float) p.y, (float) p.z).uv(tu, Math.min(0.999f, 0.05f + f * 0.9f)).color(cor[0], cor[1], cor[2], alpha).endVertex();
    }

    /** As nuvens de poeira, viradas para a câmera (e sumindo quando você passa por dentro delas). */
    private static void nuvens(Matrix4f pose, Vec3 cam, double s, float time, float longe) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, POEIRA);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (Nuvem nv : nuvens) {
            Vec3 rel = nv.p.subtract(cam);
            double d = rel.length();
            float a = nv.a * longe;
            if (d < nv.tam * 1.3) a *= (float) Mth.clamp((d - nv.tam * 0.25) / (nv.tam * 1.05), 0, 1);
            if (a < 0.004f) continue;
            Vec3 pos = rel.scale(s);
            Vec3 toCam = rel.scale(-1).normalize();
            Vec3 dir = U.cross(toCam);
            if (dir.lengthSqr() < 1e-6) dir = new Vec3(1, 0, 0);
            dir = dir.normalize();
            Vec3 cima = toCam.cross(dir).normalize();
            float g = nv.giro + time * 0.0002f;
            Vec3 e1 = dir.scale(Math.cos(g)).add(cima.scale(Math.sin(g))).scale(nv.tam * s);
            Vec3 e2 = dir.scale(-Math.sin(g)).add(cima.scale(Math.cos(g))).scale(nv.tam * s);
            float u0 = (nv.tipo % 2) * 0.5f, v0 = (nv.tipo / 2) * 0.5f;
            Vec3 p0 = pos.subtract(e1).subtract(e2), p1 = pos.add(e1).subtract(e2), p2 = pos.add(e1).add(e2), p3 = pos.subtract(e1).add(e2);
            b.vertex(pose, (float) p0.x, (float) p0.y, (float) p0.z).uv(u0, v0).color(nv.r, nv.g, nv.b, a).endVertex();
            b.vertex(pose, (float) p1.x, (float) p1.y, (float) p1.z).uv(u0 + 0.5f, v0).color(nv.r, nv.g, nv.b, a).endVertex();
            b.vertex(pose, (float) p2.x, (float) p2.y, (float) p2.z).uv(u0 + 0.5f, v0 + 0.5f).color(nv.r, nv.g, nv.b, a).endVertex();
            b.vertex(pose, (float) p3.x, (float) p3.y, (float) p3.z).uv(u0, v0 + 0.5f).color(nv.r, nv.g, nv.b, a).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
    }

    /** Estrelas: quadradinhos piscando (de longe ficam com um tamanho mínimo para continuar aparecendo). */
    private static void estrelas(Matrix4f pose, Vec3 cam, double s, float time, double distGal) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Estrela e : estrelas) {
            Vec3 rel = e.p.subtract(cam);
            double d = rel.length();
            double tam = Math.max(e.tam, d * 0.0016) * (0.75 + 0.25 * Math.sin(time * 0.09 + e.fase));
            float a = (float) Mth.clamp(1.2 - distGal / 1_200_000.0, 0.25, 1.0);
            Vec3 pos = rel.scale(s);
            Vec3 toCam = rel.scale(-1).normalize();
            Vec3 dir = U.cross(toCam);
            if (dir.lengthSqr() < 1e-6) dir = new Vec3(1, 0, 0);
            dir = dir.normalize().scale(tam * s);
            Vec3 cima = toCam.cross(dir.normalize()).scale(tam * s);
            // uma cruz de luz (dois losangos finos) e o miolo
            v(b, pose, pos.subtract(dir.scale(2.2)), e.r, e.g, e.b, 0f);
            v(b, pose, pos.subtract(cima.scale(0.25)), e.r, e.g, e.b, a);
            v(b, pose, pos.add(dir.scale(2.2)), e.r, e.g, e.b, 0f);
            v(b, pose, pos.add(cima.scale(0.25)), e.r, e.g, e.b, a);
            v(b, pose, pos.subtract(cima.scale(2.2)), e.r, e.g, e.b, 0f);
            v(b, pose, pos.add(dir.scale(0.25)), e.r, e.g, e.b, a);
            v(b, pose, pos.add(cima.scale(2.2)), e.r, e.g, e.b, 0f);
            v(b, pose, pos.subtract(dir.scale(0.25)), e.r, e.g, e.b, a);
            Vec3 d1 = dir.scale(0.5), c1 = cima.scale(0.5);
            v(b, pose, pos.subtract(d1).subtract(c1), 1, 1, 1, a);
            v(b, pose, pos.add(d1).subtract(c1), 1, 1, 1, a);
            v(b, pose, pos.add(d1).add(c1), 1, 1, 1, a);
            v(b, pose, pos.subtract(d1).add(c1), 1, 1, 1, a);
        }
        BufferUploader.drawWithShader(b.end());
    }

    /** Um mini sol: o miolo branco, a cor da entidade em volta e um halo grande. */
    private static void sol(Matrix4f pose, Vec3 cam, double s, Sol sol, float time, double distGal) {
        Vec3 rel = sol.p.subtract(cam);
        double d = rel.length();
        if (d < sol.raio) return;
        float raio = (float) (Math.max(sol.raio, d * 0.003) * s);
        Vec3 pos = rel.scale(s);
        float[] k = rgb(sol.cor);
        float pulso = 0.9f + 0.1f * Mth.sin(time * 0.05f + sol.raio);
        brilho(pose, pos, raio * 7f, k, 0.25f * pulso);
        brilho(pose, pos, raio * 2.6f, k, 0.6f * pulso);
        brilho(pose, pos, raio * 1.15f, new float[]{Math.min(1, k[0] * 0.4f + 0.6f), Math.min(1, k[1] * 0.4f + 0.6f), Math.min(1, k[2] * 0.4f + 0.6f)}, 1f);
        brilho(pose, pos, raio * 0.8f, new float[]{1, 1, 1}, 1f);
    }

    /** Um disco de luz virado para a câmera (forte no meio, sumindo na borda). */
    private static void brilho(Matrix4f pose, Vec3 c, float raio, float[] cor, float alpha) {
        Vec3 toCam = c.scale(-1).normalize();
        Vec3 dir = U.cross(toCam);
        if (dir.lengthSqr() < 1e-6) dir = new Vec3(1, 0, 0);
        dir = dir.normalize();
        Vec3 cima = toCam.cross(dir).normalize();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        int seg = 40;
        for (int k = 0; k < seg; k++) {
            double a0 = Math.PI * 2 * k / seg, a1 = Math.PI * 2 * (k + 1) / seg;
            v(b, pose, c, cor[0], cor[1], cor[2], alpha);
            v(b, pose, c.add(dir.scale(Math.cos(a0) * raio)).add(cima.scale(Math.sin(a0) * raio)), cor[0], cor[1], cor[2], 0f);
            v(b, pose, c.add(dir.scale(Math.cos(a1) * raio)).add(cima.scale(Math.sin(a1) * raio)), cor[0], cor[1], cor[2], 0f);
        }
        BufferUploader.drawWithShader(b.end());
    }

    // ---------------------------------------------------------------- o portão

    private static void portao(Matrix4f pose, Vec3 cam, float time) {
        Vec3 rel = Setores.CENTRO.subtract(cam);
        double d = rel.length();
        double tamanho = 50 * B;
        double s = Math.min(1.0, SpaceSkyEffects.DRAW_LIMIT / (d + tamanho));
        Vec3 o = rel.scale(s);
        Vec3 ax = R.scale(B * s), ay = U.scale(B * s), az = F.scale(B * s);
        float pulso = 0.85f + 0.15f * Mth.sin(time * 0.08f);

        // os blocos, com profundidade (o céu não usa) e depois a profundidade é limpa para o resto do mundo
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(515);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Face f : faces) {
            float m = f.luz ? (0.8f + 0.2f * Mth.sin(time * 0.08f + f.fase)) : 1f;
            for (int i = 0; i < 4; i++) {
                float x = f.v[i * 3], y = f.v[i * 3 + 1], z = f.v[i * 3 + 2];
                double px = o.x + ax.x * x + ay.x * y + az.x * z, py = o.y + ax.y * x + ay.y * y + az.y * z, pz = o.z + ax.z * x + ay.z * y + az.z * z;
                b.vertex(pose, (float) px, (float) py, (float) pz).color(Math.min(1, f.r * m), Math.min(1, f.g * m), Math.min(1, f.b * m), 1f).endVertex();
            }
        }
        // os fragmentos orbitando (cubinhos girando)
        for (Lasca l : lascas) {
            double a = l.fase + time * l.vel;
            double cx = Math.cos(a) * l.raio, cy = Math.sin(a) * l.raio * Math.cos(l.incl), cz = Math.sin(a) * l.raio * Math.sin(l.incl) * 3;
            float[] k = rgb(l.cor);
            cubo(b, pose, o, ax, ay, az, cx, cy, cz, l.tam * 0.5, a * 2, k, pulso);
        }
        BufferUploader.drawWithShader(b.end());

        // a luz dentro do anel: a textura do buraco negro girando em espiral, com todas as cores
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, DISCO);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int seg = 96, aneis = 12;
        float rmax = 18.2f;
        for (int camada = 0; camada < 2; camada++)
            for (int a = 0; a < aneis; a++) {
                float fa = (float) a / aneis, fb = (float) (a + 1) / aneis;
                for (int k = 0; k < seg; k++) {
                    float k0 = (float) k / seg, k1 = (float) (k + 1) / seg;
                    hv(b, pose, o, ax, ay, rmax * fa, k0, fa, time, camada);
                    hv(b, pose, o, ax, ay, rmax * fa, k1, fa, time, camada);
                    hv(b, pose, o, ax, ay, rmax * fb, k1, fb, time, camada);
                    hv(b, pose, o, ax, ay, rmax * fb, k0, fb, time, camada);
                }
            }
        BufferUploader.drawWithShader(b.end());

        // os feixes de luz saindo dos sete cristais
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int k = 0; k < 7; k++) {
            double a = Math.PI / 2 + k * Math.PI * 2 / 7;
            Vec3 dir = ax.scale(Math.cos(a)).add(ay.scale(Math.sin(a)));
            Vec3 lado = ax.scale(-Math.sin(a)).add(ay.scale(Math.cos(a))).normalize().scale(0.8 * B * s);
            Vec3 frente = az.normalize().scale(0.8 * B * s);
            Vec3 p0 = o.add(dir.scale(35)), p1 = o.add(dir.scale(35 + 160));
            float[] c = rgb(CORES[k]);
            float al = 0.55f * pulso;
            for (Vec3 l : new Vec3[]{lado, frente}) {
                v(b, pose, p0.subtract(l), c[0], c[1], c[2], al);
                v(b, pose, p0.add(l), c[0], c[1], c[2], al);
                v(b, pose, p1.add(l.scale(3)), c[0], c[1], c[2], 0f);
                v(b, pose, p1.subtract(l.scale(3)), c[0], c[1], c[2], 0f);
            }
        }
        BufferUploader.drawWithShader(b.end());
        brilho(pose, o, (float) (30 * B * s), new float[]{0.85f, 0.7f, 1f}, 0.35f * pulso);

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.clear(256, Minecraft.ON_OSX);
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
    }

    private static void hv(BufferBuilder b, Matrix4f pose, Vec3 o, Vec3 ax, Vec3 ay, float rad, float k, float f, float time, int camada) {
        double t = Math.PI * 2 * k;
        Vec3 p = o.add(ax.scale(Math.cos(t) * rad)).add(ay.scale(Math.sin(t) * rad));
        float giro = (camada == 0 ? -1 : 0.6f) * time * 0.003f / (0.25f + f);
        float hue = (k + f * 0.5f + time * 0.002f * (camada == 0 ? 1 : -1)) % 1f;
        if (hue < 0) hue += 1;
        float[] c = rgb(Mth.hsvToRgb(hue, Math.min(1f, f * 1.1f), 1f));
        float a = camada == 0 ? 0.95f : 0.5f;
        b.vertex(pose, (float) p.x, (float) p.y, (float) p.z).uv(k * 4 + f * 1.4f + giro, Math.min(0.999f, 0.02f + f * 0.6f)).color(c[0], c[1], c[2], a).endVertex();
    }

    /** Um cubinho girando (os fragmentos em volta do portão). */
    private static void cubo(BufferBuilder b, Matrix4f pose, Vec3 o, Vec3 ax, Vec3 ay, Vec3 az, double cx, double cy, double cz,
                             double h, double giro, float[] k, float pulso) {
        double cg = Math.cos(giro), sg = Math.sin(giro);
        double[][] cs = new double[8][];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -h : h, y = (i & 2) == 0 ? -h : h, z = (i & 4) == 0 ? -h : h;
            double rx = x * cg - z * sg, rz = x * sg + z * cg;
            double ry = y * Math.cos(giro * 0.7) - rz * Math.sin(giro * 0.7), rz2 = y * Math.sin(giro * 0.7) + rz * Math.cos(giro * 0.7);
            cs[i] = new double[]{cx + rx, cy + ry, cz + rz2};
        }
        int[][] q = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        float[] sh = {0.85f, 0.85f, 0.6f, 1f, 0.75f, 0.75f};
        for (int f = 0; f < 6; f++)
            for (int i = 0; i < 4; i++) {
                double[] p = cs[q[f][i]];
                Vec3 w = o.add(ax.scale(p[0])).add(ay.scale(p[1])).add(az.scale(p[2]));
                float m = sh[f] * pulso;
                b.vertex(pose, (float) w.x, (float) w.y, (float) w.z).color(Math.min(1, k[0] * m + 0.1f), Math.min(1, k[1] * m + 0.1f), Math.min(1, k[2] * m + 0.1f), 1f).endVertex();
            }
    }

    private ProibidoRender() {}
}
