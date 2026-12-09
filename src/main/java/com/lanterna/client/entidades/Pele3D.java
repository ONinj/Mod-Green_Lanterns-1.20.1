package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 1.6.2: as entidades em carne: o mesmo esqueleto das formas de luz (CriaturasLuz), mas sólido, liso e com pele.
 * Cada esfera, tubo e membrana vira uma superfície fechada com normais (o jogo sombreia como qualquer criatura), coberta
 * pela textura da entidade (ferramentas/pele_entidades.py): pele no corpo, osso nos chifres, garras e dentes, membrana
 * clara e com veias nas asas e nadadeiras. Os olhos brilham: globo escuro, íris de luz na cor da Tropa e a pupila em fenda.
 */
public final class Pele3D extends Luz3D {
    /** Quantos blocos (no desenho) cada repetição da textura cobre. */
    private static final double T = 6.5;
    private final MultiBufferSource buf;
    private final int luz;
    private final RenderType pele, ossoTipo, membrana, brilho;
    private final float cr, cg, cb;

    public Pele3D(PoseStack ps, MultiBufferSource buf, Tropa t, float tempo, int luz) {
        super(ps, null, t.cor, tempo);
        this.buf = buf;
        this.luz = luz;
        this.pele = RenderType.entityCutoutNoCull(tex(t, "pele"));
        this.ossoTipo = RenderType.entityCutoutNoCull(tex(t, "osso"));
        this.membrana = RenderType.entityCutoutNoCull(tex(t, "membrana"));
        this.brilho = RenderType.eyes(LanternaMod.id("textures/entity/pele/brilho.png"));
        cr = ((t.cor >> 16) & 255) / 255f; cg = ((t.cor >> 8) & 255) / 255f; cb = (t.cor & 255) / 255f;
    }

    private static ResourceLocation tex(Tropa t, String parte) { return LanternaMod.id("textures/entity/pele/" + t.nome + "_" + parte + ".png"); }

    /**
     * 1.9.2: o lote. Antes, cada esfera e cada tubo pedia o seu tipo de desenho (pele, osso, membrana, brilho) ao jogo, e
     * cada troca de tipo mandava o que havia para a placa de vídeo: milhares de envios pequenos por quadro, e o jogo
     * travava em 5 FPS na Dimensão sem que a CPU ou a placa parecessem cheias. Agora cada tipo tem o seu próprio
     * acumulador, e a entidade inteira vai de uma vez só (um envio por tipo) no fim.
     */
    private static final java.util.Map<RenderType, com.mojang.blaze3d.vertex.BufferBuilder> LOTES = new java.util.HashMap<>();
    private static MultiBufferSource.BufferSource fonte;
    private static final MultiBufferSource LOTE = tipo -> {
        if (!LOTES.containsKey(tipo)) {
            if (LOTES.size() > 64) { fonte().endBatch(); LOTES.clear(); fonte = null; }
            LOTES.put(tipo, new com.mojang.blaze3d.vertex.BufferBuilder(1 << 16));
        }
        return fonte().getBuffer(tipo);
    };
    private static MultiBufferSource.BufferSource fonte() {
        if (fonte == null) fonte = MultiBufferSource.immediateWithBuffers(LOTES, new com.mojang.blaze3d.vertex.BufferBuilder(1 << 12));
        return fonte;
    }

    /** 1.9.2: quanto detalhe nas esferas e tubos (1 = tudo; menos para as entidades distantes). */
    public static float detalhe = 1f;

    /** Desenha a entidade em carne. */
    public static void desenhar(Tropa t, PoseStack ps, MultiBufferSource buf, float tempo, int luz) {
        CriaturasLuz.desenhar(t, new Pele3D(ps, LOTE, t, tempo, luz), tempo);
        fonte().endBatch();
    }

    /** 1.6.3: com o Animador (nado, rugido, bote); agora = o tempo do jogo. */
    public static void desenhar(Tropa t, PoseStack ps, MultiBufferSource buf, Animador an, float agora, int luz) {
        float tempo = an.tempo(agora);
        Pele3D l = new Pele3D(ps, LOTE, t, tempo, luz);
        an.aplicar(l, agora);
        CriaturasLuz.desenhar(t, l, tempo);
        fonte().endBatch();
    }

    private void vt(VertexConsumer vc, Matrix4f m, Matrix3f n, double x, double y, double z, double u, double v,
                    double nx, double ny, double nz, float r, float g, float b, int l) {
        if (FormaArautoCliente.MEDIR) VERT_PELE++;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-9) { nx = 0; ny = 1; nz = 0; len = 1; }
        vc.vertex(m, (float) x, (float) y, (float) z).color(r, g, b, 1f).uv((float) u, (float) v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(l).normal(n, (float) (nx / len), (float) (ny / len), (float) (nz / len)).endVertex();
    }

    private static int rep(double comprimento) { return Math.max(1, (int) Math.round(comprimento / T)); }

    // ===================== as formas =====================

    @Override
    void bola(Vec3 c, double rx, double ry, double rz) {
        esfera(osso ? ossoTipo : pele, c, rx, ry, rz, 1, 1, 1, luz);
    }

    private void esfera(RenderType tipo, Vec3 c, double rx, double ry, double rz, float r, float g, float b, int l) {
        VertexConsumer vc = buf.getBuffer(tipo);
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int lat = Math.max(6, Math.round(12 * detalhe)), lon = Math.max(8, Math.round(20 * detalhe));
        // as esferas pequenas (garras, dentes, juntas) não precisam de tantas faixas
        double maior = Math.max(rx, Math.max(ry, rz));
        if (maior < 0.25) { lat = Math.min(lat, 6); lon = Math.min(lon, 8); }
        else if (maior < 0.6) { lat = Math.min(lat, 8); lon = Math.min(lon, 12); }
        int ku = rep(Math.PI * 2 * Math.max(rx, rz)), kv = rep(Math.PI * ry);
        // 2.1.2: a grade da esfera é calculada uma vez (cada ponto servia a 4 quadrados e era recalculado 4 vezes)
        double[] lc = lcos(lat), ls = lsin(lat), pc = cos(lon), pss = sin(lon);
        int tamGrade = (lat + 1) * (lon + 1);
        if (GX.length < tamGrade) { GX = new double[tamGrade]; GY = new double[tamGrade]; GZ = new double[tamGrade]; NX = new double[tamGrade]; NY = new double[tamGrade]; NZ = new double[tamGrade]; }
        for (int i = 0; i <= lat; i++) for (int j = 0; j <= lon; j++) {
            int k = i * (lon + 1) + j;
            double ex = lc[i] * pc[j], ey = ls[i], ez = lc[i] * pss[j];
            GX[k] = c.x + ex * rx; GY[k] = c.y + ey * ry; GZ[k] = c.z + ez * rz;
            NX[k] = ex / rx; NY[k] = ey / ry; NZ[k] = ez / rz;
        }
        for (int i = 0; i < lat; i++) {
            double v0 = kv * (double) i / lat, v1 = kv * (double) (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                double u0 = ku * (double) j / lon, u1 = ku * (double) (j + 1) / lon;
                int a = i * (lon + 1) + j, bq = (i + 1) * (lon + 1) + j;
                ponto(vc, m, n, a, u0, v0, r, g, b, l);
                ponto(vc, m, n, bq, u0, v1, r, g, b, l);
                ponto(vc, m, n, bq + 1, u1, v1, r, g, b, l);
                ponto(vc, m, n, a + 1, u1, v0, r, g, b, l);
            }
        }
    }

    private static double[] GX = new double[0], GY = GX, GZ = GX, NX = GX, NY = GX, NZ = GX;

    private void ponto(VertexConsumer vc, Matrix4f m, Matrix3f n, int k, double u, double v, float r, float g, float b, int l) {
        vt(vc, m, n, GX[k], GY[k], GZ[k], u, v, NX[k], NY[k], NZ[k], r, g, b, l);
    }

    @Override
    void tubo(Vec3 a, Vec3 z, double r0, double r1) {
        cilindro(osso ? ossoTipo : pele, a, z, r0, r1);
    }

    private void cilindro(RenderType tipo, Vec3 a, Vec3 z, double r0, double r1) {
        Vec3 d = z.subtract(a);
        double len = d.length();
        if (len < 1e-6) return;
        Vec3 dir = d.scale(1 / len);
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = dir.cross(up).normalize(), w = dir.cross(u).normalize();
        VertexConsumer vc = buf.getBuffer(tipo);
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int lados = Math.max(6, Math.round(16 * detalhe));
        if (Math.max(r0, r1) < 0.25) lados = Math.min(lados, 8);
        else if (Math.max(r0, r1) < 0.6) lados = Math.min(lados, 12);
        int ku = rep(Math.PI * 2 * Math.max(r0, r1));
        double kv = len / T;
        // a inclinação do cone entra na normal (a luz fica certa no chifre que afina)
        double incl = (r0 - r1) / len;
        double[] co = cos(lados), si = sin(lados);
        for (int i = 0; i < lados; i++) {
            double px0 = u.x * co[i] + w.x * si[i], py0 = u.y * co[i] + w.y * si[i], pz0 = u.z * co[i] + w.z * si[i];
            double px1 = u.x * co[i + 1] + w.x * si[i + 1], py1 = u.y * co[i + 1] + w.y * si[i + 1], pz1 = u.z * co[i + 1] + w.z * si[i + 1];
            double nx0 = px0 + dir.x * incl, ny0 = py0 + dir.y * incl, nz0 = pz0 + dir.z * incl;
            double nx1 = px1 + dir.x * incl, ny1 = py1 + dir.y * incl, nz1 = pz1 + dir.z * incl;
            double u0 = ku * (double) i / lados, u1 = ku * (double) (i + 1) / lados;
            vt(vc, m, n, a.x + px0 * r0, a.y + py0 * r0, a.z + pz0 * r0, u0, 0, nx0, ny0, nz0, 1, 1, 1, luz);
            vt(vc, m, n, z.x + px0 * r1, z.y + py0 * r1, z.z + pz0 * r1, u0, kv, nx0, ny0, nz0, 1, 1, 1, luz);
            vt(vc, m, n, z.x + px1 * r1, z.y + py1 * r1, z.z + pz1 * r1, u1, kv, nx1, ny1, nz1, 1, 1, 1, luz);
            vt(vc, m, n, a.x + px1 * r0, a.y + py1 * r0, a.z + pz1 * r0, u1, 0, nx1, ny1, nz1, 1, 1, 1, luz);
        }
    }

    @Override
    void membrana(Vec3[] a, Vec3[] z) {
        VertexConsumer vc = buf.getBuffer(membrana);
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        double ua = 0;
        for (int i = 0; i < a.length - 1 && i < z.length - 1; i++) {
            Vec3 lado = z[i].subtract(a[i]), frente = a[i + 1].subtract(a[i]);
            Vec3 nor = lado.cross(frente);
            double passo = Math.max(a[i + 1].distanceTo(a[i]), z[i + 1].distanceTo(z[i])) / T;
            double v0 = z[i].distanceTo(a[i]) / T, v1 = z[i + 1].distanceTo(a[i + 1]) / T;
            vt(vc, m, n, a[i].x, a[i].y, a[i].z, ua, 0, nor.x, nor.y, nor.z, 1, 1, 1, luz);
            vt(vc, m, n, z[i].x, z[i].y, z[i].z, ua, v0, nor.x, nor.y, nor.z, 1, 1, 1, luz);
            vt(vc, m, n, z[i + 1].x, z[i + 1].y, z[i + 1].z, ua + passo, v1, nor.x, nor.y, nor.z, 1, 1, 1, luz);
            vt(vc, m, n, a[i + 1].x, a[i + 1].y, a[i + 1].z, ua + passo, 0, nor.x, nor.y, nor.z, 1, 1, 1, luz);
            ua += passo;
        }
        // a borda: um tubinho de pele
        for (int i = 0; i < z.length - 1; i++) {
            cilindro(pele, z[i], z[i + 1], 0.09, 0.09);
            esfera(pele, z[i + 1], 0.09, 0.09, 0.09, 1, 1, 1, luz);
        }
    }

    @Override
    void olho(Vec3 c, double raio) {
        // o globo escuro e úmido, a íris de luz virada para fora e para a frente, e a pupila em fenda
        esfera(pele, c, raio * 1.15, raio * 1.15, raio * 1.15, 0.12f, 0.09f, 0.08f, luz);
        Vec3 fora = new Vec3(Math.signum(c.x) * 0.75, 0.1, -1).normalize();
        Vec3 iris = c.add(fora.scale(raio * 0.62));
        esfera(brilho, iris, raio * 0.66, raio * 0.66, raio * 0.66, Math.min(1, cr * 0.6f + 0.45f), Math.min(1, cg * 0.6f + 0.45f), Math.min(1, cb * 0.6f + 0.45f), 0xF000F0);
        Vec3 pup = c.add(fora.scale(raio * 1.18));
        esfera(pele, pup, raio * 0.12, raio * 0.45, raio * 0.12, 0.02f, 0.02f, 0.02f, luz);
    }
}
