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
        vc.vertex(m, (float) x, (float) y, (float) z).color(cr, cg, cb, a).uv(u, w).endVertex();
    }

    /** Esfera lisa (elipsoide com raios rx, ry, rz). */
    void bola(Vec3 c, double rx, double ry, double rz) {
        camada(c, rx, ry, rz, r, g, b, 0.32f * alfa);
        camada(c, rx * 0.62, ry * 0.62, rz * 0.62, rc, gc, bc, 0.42f * alfa);
    }

    void bola(Vec3 c, double raio) { bola(c, raio, raio, raio); }

    private void camada(Vec3 c, double rx, double ry, double rz, float cr, float cg, float cb, float a) {
        Matrix4f m = ps.last().pose();
        int lat = 9, lon = 14;
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat - Math.PI / 2, t1 = Math.PI * (i + 1) / lat - Math.PI / 2;
            for (int j = 0; j < lon; j++) {
                double p0 = Math.PI * 2 * j / lon, p1 = Math.PI * 2 * (j + 1) / lon;
                v(m, c.x + Math.cos(t0) * Math.cos(p0) * rx, c.y + Math.sin(t0) * ry, c.z + Math.cos(t0) * Math.sin(p0) * rz, cr, cg, cb, a);
                v(m, c.x + Math.cos(t1) * Math.cos(p0) * rx, c.y + Math.sin(t1) * ry, c.z + Math.cos(t1) * Math.sin(p0) * rz, cr, cg, cb, a);
                v(m, c.x + Math.cos(t1) * Math.cos(p1) * rx, c.y + Math.sin(t1) * ry, c.z + Math.cos(t1) * Math.sin(p1) * rz, cr, cg, cb, a);
                v(m, c.x + Math.cos(t0) * Math.cos(p1) * rx, c.y + Math.sin(t0) * ry, c.z + Math.cos(t0) * Math.sin(p1) * rz, cr, cg, cb, a);
            }
        }
    }

    /** Tubo liso que afina de r0 para r1 (10 lados), com o miolo claro. */
    void tubo(Vec3 a, Vec3 z, double r0, double r1) {
        tuboCamada(a, z, r0, r1, r, g, b, 0.32f * alfa);
        tuboCamada(a, z, r0 * 0.6, r1 * 0.6, rc, gc, bc, 0.42f * alfa);
    }

    private void tuboCamada(Vec3 a, Vec3 z, double r0, double r1, float cr, float cg, float cb, float al) {
        Vec3 d = z.subtract(a);
        if (d.lengthSqr() < 1e-8) return;
        Vec3 dir = d.normalize();
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = dir.cross(up).normalize(), w = dir.cross(u).normalize();
        Matrix4f m = ps.last().pose();
        int n = 10;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            Vec3 p0 = u.scale(Math.cos(a0)).add(w.scale(Math.sin(a0))), p1 = u.scale(Math.cos(a1)).add(w.scale(Math.sin(a1)));
            Vec3 q;
            q = a.add(p0.scale(r0)); v(m, q.x, q.y, q.z, cr, cg, cb, al);
            q = z.add(p0.scale(r1)); v(m, q.x, q.y, q.z, cr, cg, cb, al);
            q = z.add(p1.scale(r1)); v(m, q.x, q.y, q.z, cr, cg, cb, al);
            q = a.add(p1.scale(r0)); v(m, q.x, q.y, q.z, cr, cg, cb, al);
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
