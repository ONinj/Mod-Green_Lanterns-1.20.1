package com.lanterna.client.entidades;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 0.60.6: formas lisas de luz (como massinha de energia) para as entidades: esferas, tubos que afinam e membranas.
 * Cada forma é desenhada duas vezes: a casca (cor da Tropa, mais transparente) e o miolo (mais claro), o que dá o
 * aspecto de energia viva. As juntas usam esferas no mesmo ponto onde os tubos se encontram (nada fica desconectado).
 */
public class Luz3D {
    final PoseStack ps;
    final VertexConsumer vc;
    public static long VERT_LUZ, VERT_PELE;

    /** 2.1.2: tabelas de seno/cosseno prontas (antes cada vértice recalculava 4 a 6 senos/cossenos). */
    private static final double[][] COS = new double[64][], SIN = new double[64][];
    static double[] cos(int n) { if (COS[n] == null) tab(n); return COS[n]; }
    static double[] sin(int n) { if (SIN[n] == null) tab(n); return SIN[n]; }
    private static synchronized void tab(int n) {
        double[] c = new double[n + 1], s = new double[n + 1];
        for (int i = 0; i <= n; i++) { c[i] = Math.cos(Math.PI * 2 * i / n); s[i] = Math.sin(Math.PI * 2 * i / n); }
        COS[n] = c; SIN[n] = s;
    }
    /** Latitudes (de -90° a 90°) em n faixas. */
    private static final double[][] LCOS = new double[64][], LSIN = new double[64][];
    static double[] lcos(int n) { if (LCOS[n] == null) ltab(n); return LCOS[n]; }
    static double[] lsin(int n) { if (LSIN[n] == null) ltab(n); return LSIN[n]; }
    private static synchronized void ltab(int n) {
        double[] c = new double[n + 1], s = new double[n + 1];
        for (int i = 0; i <= n; i++) { double t = Math.PI * i / n - Math.PI / 2; c[i] = Math.cos(t); s[i] = Math.sin(t); }
        LCOS[n] = c; LSIN[n] = s;
    }

    /**
     * 2.1.2: a luz por cima da pele (Forma Verdadeira) é só um brilho: menos faixas e sem o miolo claro (que ficaria
     * escondido dentro da pele). E o detalhe cai quando a criatura fica pequena na tela (longe).
     */
    public static boolean sobrePele;
    public static float detalheLuz = 1f;
    final float r, g, b, rc, gc, bc;
    float alfa = 1, tempo;
    /** 1.6.2: a próxima forma é osso (chifre, garra, dente): a versão de pele (Pele3D) usa a textura de osso. */
    boolean osso;
    /** 1.6.3: as ações (Animador): rugido 0..1, bote -0,35..1 (recuo e investida) e nado 0..1. */
    float rugido, bote, nado;

    Luz3D(PoseStack ps, VertexConsumer vc, int cor, float tempo) {
        this.ps = ps; this.vc = vc; this.tempo = tempo;
        r = ((cor >> 16) & 255) / 255f; g = ((cor >> 8) & 255) / 255f; b = (cor & 255) / 255f;
        rc = 0.55f + r * 0.45f; gc = 0.55f + g * 0.45f; bc = 0.55f + b * 0.45f;
    }

    private void v(Matrix4f m, double x, double y, double z, float cr, float cg, float cb, float a) {
        float u = (float) (x * 0.35 + z * 0.2 + tempo * 0.011), w = (float) (y * 0.35 - z * 0.17 - tempo * 0.017);
        if (FormaArautoCliente.MEDIR) VERT_LUZ++;
        vc.vertex(m, (float) x, (float) y, (float) z).color(cr, cg, cb, a).uv(u, w).endVertex();
    }

    /** Esfera lisa (elipsoide com raios rx, ry, rz). */
    void bola(Vec3 c, double rx, double ry, double rz) {
        camada(c, rx, ry, rz, r, g, b, 0.32f * alfa);
        if (!sobrePele) camada(c, rx * 0.62, ry * 0.62, rz * 0.62, rc, gc, bc, 0.42f * alfa);
    }

    void bola(Vec3 c, double raio) { bola(c, raio, raio, raio); }

    private void camada(Vec3 c, double rx, double ry, double rz, float cr, float cg, float cb, float a) {
        Matrix4f m = ps.last().pose();
        float k = sobrePele ? 0.65f * detalheLuz : detalheLuz;
        int lat = Math.max(5, Math.round(9 * k)), lon = Math.max(8, Math.round(14 * k));
        double[] lc = lcos(lat), ls = lsin(lat), pc = cos(lon), pss = sin(lon);
        double cx = c.x, cy = c.y, cz = c.z;
        for (int i = 0; i < lat; i++) {
            double c0 = lc[i], s0 = ls[i], c1 = lc[i + 1], s1 = ls[i + 1];
            for (int j = 0; j < lon; j++) {
                double q0 = pc[j], w0 = pss[j], q1 = pc[j + 1], w1 = pss[j + 1];
                v(m, cx + c0 * q0 * rx, cy + s0 * ry, cz + c0 * w0 * rz, cr, cg, cb, a);
                v(m, cx + c1 * q0 * rx, cy + s1 * ry, cz + c1 * w0 * rz, cr, cg, cb, a);
                v(m, cx + c1 * q1 * rx, cy + s1 * ry, cz + c1 * w1 * rz, cr, cg, cb, a);
                v(m, cx + c0 * q1 * rx, cy + s0 * ry, cz + c0 * w1 * rz, cr, cg, cb, a);
            }
        }
    }

    /** Tubo liso que afina de r0 para r1 (10 lados), com o miolo claro. */
    void tubo(Vec3 a, Vec3 z, double r0, double r1) {
        tuboCamada(a, z, r0, r1, r, g, b, 0.32f * alfa);
        if (!sobrePele) tuboCamada(a, z, r0 * 0.6, r1 * 0.6, rc, gc, bc, 0.42f * alfa);
    }

    private void tuboCamada(Vec3 a, Vec3 z, double r0, double r1, float cr, float cg, float cb, float al) {
        double dx = z.x - a.x, dy = z.y - a.y, dz = z.z - a.z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4) return;
        dx /= len; dy /= len; dz /= len;
        // u = dir × up, w = dir × u (sem criar vetores)
        double ux, uy, uz;
        if (Math.abs(dy) > 0.95) { ux = 0; uy = dz; uz = -dy; } else { ux = -dz; uy = 0; uz = dx; }
        double ul = Math.sqrt(ux * ux + uy * uy + uz * uz); ux /= ul; uy /= ul; uz /= ul;
        double wx = dy * uz - dz * uy, wy = dz * ux - dx * uz, wz = dx * uy - dy * ux;
        Matrix4f m = ps.last().pose();
        int n = Math.max(6, Math.round((sobrePele ? 7 : 10) * detalheLuz));
        double[] co = cos(n), si = sin(n);
        for (int i = 0; i < n; i++) {
            double px0 = ux * co[i] + wx * si[i], py0 = uy * co[i] + wy * si[i], pz0 = uz * co[i] + wz * si[i];
            double px1 = ux * co[i + 1] + wx * si[i + 1], py1 = uy * co[i + 1] + wy * si[i + 1], pz1 = uz * co[i + 1] + wz * si[i + 1];
            v(m, a.x + px0 * r0, a.y + py0 * r0, a.z + pz0 * r0, cr, cg, cb, al);
            v(m, z.x + px0 * r1, z.y + py0 * r1, z.z + pz0 * r1, cr, cg, cb, al);
            v(m, z.x + px1 * r1, z.y + py1 * r1, z.z + pz1 * r1, cr, cg, cb, al);
            v(m, a.x + px1 * r0, a.y + py1 * r0, a.z + pz1 * r0, cr, cg, cb, al);
        }
    }

    /** Uma cadeia contínua (coluna, cauda, tentáculo, perna): tubos entre os pontos e esferas nas juntas. */
    void cadeia(Vec3[] p, double[] raio) {
        for (int i = 0; i < p.length; i++) {
            if (i < p.length - 1) tubo(p[i], p[i + 1], raio[i], raio[i + 1]);
            bola(p[i], raio[i] * 1.02);
        }
    }

    /** Membrana (asa, nadadeira): uma tira entre duas linhas de pontos, translúcida e clara. */
    void membrana(Vec3[] a, Vec3[] z) {
        Matrix4f m = ps.last().pose();
        float al = 0.22f * alfa;
        for (int i = 0; i < a.length - 1 && i < z.length - 1; i++) {
            v(m, a[i].x, a[i].y, a[i].z, rc, gc, bc, al);
            v(m, z[i].x, z[i].y, z[i].z, r, g, b, al * 0.6f);
            v(m, z[i + 1].x, z[i + 1].y, z[i + 1].z, r, g, b, al * 0.6f);
            v(m, a[i + 1].x, a[i + 1].y, a[i + 1].z, rc, gc, bc, al);
        }
        // a borda e a nervura
        for (int i = 0; i < z.length - 1; i++) tuboCamada(z[i], z[i + 1], 0.06, 0.06, rc, gc, bc, 0.5f * alfa);
    }

    /** Ponto branco brilhante (olho). */
    void olho(Vec3 c, double raio) {
        camada(c, raio, raio, raio, 1, 1, 1, 0.9f * alfa);
        camada(c, raio * 1.8, raio * 1.8, raio * 1.8, rc, gc, bc, 0.35f * alfa);
    }

    static Vec3 p(double x, double y, double z) { return new Vec3(x, y, z); }
}
