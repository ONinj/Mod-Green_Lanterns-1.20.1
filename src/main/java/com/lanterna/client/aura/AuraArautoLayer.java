package com.lanterna.client.aura;

import com.lanterna.baterias.Tropa;
import com.lanterna.client.render.LanternaRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * 2.1.0: os poderes do Arauto ligados (Alt+G). Os olhos brilham na cor da entidade e a energia "vaza" do corpo:
 * risquinhos de luz que nascem na pele, sobem ondulando e somem, sem parar. O contorno (o mesmo do anel ligado)
 * fica na cor da entidade (ver AuraOutline). Com o anel ligado junto, o uniforme da Tropa continua por baixo.
 */
public class AuraArautoLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    /** id do jogador → cor da entidade (só de quem está com os poderes ligados). */
    private static final Map<Integer, Integer> COR = new HashMap<>();

    public static void receber(int id, int tropa) {
        if (tropa < 0 || tropa >= Tropa.values().length) COR.remove(id);
        else COR.put(id, Tropa.values()[tropa].cor);
    }

    public static int cor(int id) { return COR.getOrDefault(id, -1); }

    public static void limpar() { COR.clear(); }

    public AuraArautoLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pai) { super(pai); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int luz, AbstractClientPlayer p, float limb, float limbAmt,
                       float pt, float idade, float cabeca, float pitch) {
        if (p.isInvisible()) return;
        int cor = cor(p.getId());
        if (cor < 0) return;
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        float t = idade + p.getId() * 7.3f;
        VertexConsumer vc = buf.getBuffer(LanternaRenderTypes.BRILHO);
        olhos(ps, vc, m.head, cor, t, com.lanterna.visual.Visual.olhosArauto(com.lanterna.client.visual.ClientVisual.of(p.getId()).flags()) / 4f);
        vazar(ps, vc, m.head, -4, -8, -4, 4, 0, 4, cor, t, 0, 7);
        vazar(ps, vc, m.body, -4, 0, -2, 4, 12, 2, cor, t, 1, 10);
        vazar(ps, vc, m.rightArm, -3, -2, -2, 1, 10, 2, cor, t, 2, 6);
        vazar(ps, vc, m.leftArm, -1, -2, -2, 3, 10, 2, cor, t, 3, 6);
        vazar(ps, vc, m.rightLeg, -2, 0, -2, 2, 12, 2, cor, t, 4, 5);
        vazar(ps, vc, m.leftLeg, -2, 0, -2, 2, 12, 2, cor, t, 5, 5);
    }

    /** Os dois olhos acesos, com um halo em volta que pulsa. */
    private static void olhos(PoseStack ps, VertexConsumer vc, ModelPart cab, int cor, float t, float subir) {
        if (!cab.visible) return;
        ps.pushPose();
        cab.translateAndRotate(ps);
        ps.translate(0, -subir / 16f, 0);   // 2.7.0: altura ajustável no Alt+B (positivo = para cima)
        Matrix4f m = ps.last().pose();
        float r = ((cor >> 16) & 255) / 255f, g = ((cor >> 8) & 255) / 255f, b = (cor & 255) / 255f;
        float pulso = 0.85f + 0.15f * Mth.sin(t * 0.25f);
        for (int lado = -1; lado <= 1; lado += 2) {
            float x0 = lado < 0 ? -3 : 1, x1 = x0 + 2;
            // miolo quase branco
            quad(vc, m, x0, -4.1f, x1, -2.9f, -4.06f, Math.min(1, r + 0.6f), Math.min(1, g + 0.6f), Math.min(1, b + 0.6f), pulso);
            // halo na cor da entidade
            float h = 1.4f * pulso;
            quad(vc, m, x0 - h, -4.1f - h, x1 + h, -2.9f + h, -4.12f, r, g, b, 0.55f * pulso);
            // um fio de luz que escapa do olho para o lado
            quad(vc, m, lado < 0 ? x0 - 3.5f * pulso : x1, -3.8f, lado < 0 ? x0 : x1 + 3.5f * pulso, -3.2f, -4.14f, r, g, b, 0.35f * pulso);
        }
        ps.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, float r, float g, float b, float a) {
        float k = 1 / 16f;
        vc.vertex(m, x0 * k, y0 * k, z * k).color(r, g, b, a).uv(0.25f, 0.25f).endVertex();
        vc.vertex(m, x1 * k, y0 * k, z * k).color(r, g, b, a).uv(0.75f, 0.25f).endVertex();
        vc.vertex(m, x1 * k, y1 * k, z * k).color(r, g, b, a).uv(0.75f, 0.75f).endVertex();
        vc.vertex(m, x0 * k, y1 * k, z * k).color(r, g, b, a).uv(0.25f, 0.75f).endVertex();
    }

    private static float hash(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    /**
     * A energia vazando de uma parte do corpo: n risquinhos. Cada um nasce num ponto da pele (sorteado a cada ciclo),
     * sai para fora e para cima ondulando, cresce, afina e apaga. Desenhado em duas faixas cruzadas para ser visto de
     * qualquer lado. No modelo, "cima" é -Y.
     */
    private static void vazar(PoseStack ps, VertexConsumer vc, ModelPart parte, float x0, float y0, float z0, float x1, float y1, float z1,
                              int cor, float t, int semente, int n) {
        if (!parte.visible) return;
        ps.pushPose();
        parte.translateAndRotate(ps);
        Matrix4f m = ps.last().pose();
        float r = ((cor >> 16) & 255) / 255f, g = ((cor >> 8) & 255) / 255f, b = (cor & 255) / 255f;
        float folga = 0.6f;
        for (int i = 0; i < n; i++) {
            float vel = 0.022f + 0.018f * hash(semente, i, 1);
            float ciclo = t * vel + hash(semente, i, 2);
            int volta = Mth.floor(ciclo);
            float f = ciclo - volta;
            // onde nasce: uma das 4 laterais (ou o topo, na cabeça e nos ombros), num ponto sorteado
            float u = hash(semente, i, volta * 3 + 5), v = hash(semente, i, volta * 3 + 6);
            int face = (int) (hash(semente, i, volta * 3 + 7) * (semente <= 3 ? 5 : 4));
            float px, py = Mth.lerp(v, y0, y1), pz, nx = 0, ny = 0, nz = 0;
            switch (face) {
                case 0 -> { px = x0 - folga; pz = Mth.lerp(u, z0, z1); nx = -1; }
                case 1 -> { px = x1 + folga; pz = Mth.lerp(u, z0, z1); nx = 1; }
                case 2 -> { px = Mth.lerp(u, x0, x1); pz = z0 - folga; nz = -1; }
                case 3 -> { px = Mth.lerp(u, x0, x1); pz = z1 + folga; nz = 1; }
                default -> { px = Mth.lerp(u, x0, x1); pz = Mth.lerp(v, z0, z1); py = y0 - folga; ny = -1; }
            }
            // direção: um pouco para fora e bastante para cima
            float dx = nx * 0.55f, dy = ny * 0.55f - 1f, dz = nz * 0.55f;
            float dl = Mth.sqrt(dx * dx + dy * dy + dz * dz); dx /= dl; dy /= dl; dz /= dl;
            // dois lados perpendiculares à direção (para as faixas cruzadas e para a ondulação)
            float ax = nz == 0 ? 0 : 1, ay = 0, az = nz == 0 ? 1 : 0;
            if (ny != 0) { ax = 1; az = 0; }
            float bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;
            float base = 1.2f * f;                    // o risco se solta da pele
            float comp = 1.5f + 5.5f * f;             // e cresce
            float larg = 0.8f * (1 - f) + 0.25f;     // afinando
            float alfa = Math.min(1f, Mth.sin(Mth.PI * f) * 1.3f);
            float fase = hash(semente, i, 9) * Mth.TWO_PI;
            int seg = 5;
            float[] q = new float[(seg + 1) * 3];
            for (int k = 0; k <= seg; k++) {
                float s = k / (float) seg;
                float onda = Mth.sin(s * 5.5f - t * 0.35f + fase) * 0.9f * s;
                float d = base + comp * s;
                q[k * 3] = px + dx * d + ax * onda;
                q[k * 3 + 1] = py + dy * d + ay * onda;
                q[k * 3 + 2] = pz + dz * d + az * onda;
            }
            for (int k = 0; k < seg; k++) {
                float s0 = k / (float) seg, s1 = (k + 1) / (float) seg;
                float w0 = larg * (1 - 0.7f * s0), w1 = larg * (1 - 0.7f * s1);
                float a0 = alfa * (1 - 0.8f * s0), a1 = alfa * (1 - 0.8f * s1);
                fita(vc, m, q, k, ax, ay, az, w0, w1, r, g, b, a0, a1);
                fita(vc, m, q, k, bx, by, bz, w0, w1, r, g, b, a0, a1);
            }
        }
        ps.popPose();
    }

    private static void fita(VertexConsumer vc, Matrix4f m, float[] q, int k, float sx, float sy, float sz, float w0, float w1,
                             float r, float g, float b, float a0, float a1) {
        float kk = 1 / 16f;
        int i0 = k * 3, i1 = (k + 1) * 3;
        float cl = 0.12f;   // o miolo do risco mais claro
        vc.vertex(m, (q[i0] - sx * w0) * kk, (q[i0 + 1] - sy * w0) * kk, (q[i0 + 2] - sz * w0) * kk).color(r, g, b, a0).uv(0.1f, 0.5f).endVertex();
        vc.vertex(m, (q[i0] + sx * w0) * kk, (q[i0 + 1] + sy * w0) * kk, (q[i0 + 2] + sz * w0) * kk).color(Math.min(1, r + cl), Math.min(1, g + cl), Math.min(1, b + cl), a0).uv(0.9f, 0.5f).endVertex();
        vc.vertex(m, (q[i1] + sx * w1) * kk, (q[i1 + 1] + sy * w1) * kk, (q[i1 + 2] + sz * w1) * kk).color(Math.min(1, r + cl), Math.min(1, g + cl), Math.min(1, b + cl), a1).uv(0.9f, 0.5f).endVertex();
        vc.vertex(m, (q[i1] - sx * w1) * kk, (q[i1 + 1] - sy * w1) * kk, (q[i1 + 2] - sz * w1) * kk).color(r, g, b, a1).uv(0.1f, 0.5f).endVertex();
    }
}
