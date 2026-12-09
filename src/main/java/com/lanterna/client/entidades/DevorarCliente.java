package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * 2.10.0: a cena do Parallax devorando um planeta, no cliente. Do Parallax fica só a cabeça (CriaturasLuz.soCabeca);
 * a fumaça negra (com faíscas âmbar) sai dele num rio até o planeta, envolve o planeta todo e o aperta até sumir.
 * Num planeta de guilda, pontinhos de luz (os Lanternas de lá) atiram raios pequeninos na fumaça, sem efeito.
 */
public final class DevorarCliente {
    private static final ResourceLocation FUMACA = LanternaMod.id("textures/space/fumaca_parallax.png");

    private record Estado(int quem, String planeta, long inicio, int total, boolean guilda) {}
    private static final Map<Integer, Estado> ATIVOS = new HashMap<>();

    public static void receber(int quem, String planeta, int total, boolean guilda, boolean comecou) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (comecou) ATIVOS.put(quem, new Estado(quem, planeta, mc.level.getGameTime(), total, guilda));
        else ATIVOS.remove(quem);
    }

    public static void limpar() { ATIVOS.clear(); }

    /** Este jogador está devorando: dele só aparece a cabeça. */
    public static boolean soCabeca(int quem) { return ATIVOS.containsKey(quem); }

    /** Para onde a cabeça olha enquanto devora (o planeta); NaN se não estiver devorando. */
    public static float yaw(Entity ent, float pt) {
        Estado e = ATIVOS.get(ent.getId());
        if (e == null) return Float.NaN;
        var b = com.lanterna.space.SpaceBodies.byId(e.planeta);
        if (b == null) return Float.NaN;
        Vec3 d = b.center().subtract(ent.getPosition(pt));
        return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
    }

    private static Estado de(String planeta) {
        for (Estado e : ATIVOS.values()) if (e.planeta.equals(planeta)) return e;
        return null;
    }

    private static float progresso(Estado e, float pt) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        return Mth.clamp((mc.level.getGameTime() - e.inicio + pt) / e.total, 0, 1);
    }

    /** Quanto o planeta já encolheu (1 = inteiro). */
    public static float escala(String planeta, float pt) {
        Estado e = de(planeta);
        if (e == null) return 1;
        float p = progresso(e, pt);
        float k = Mth.clamp((p - 0.35f) / 0.65f, 0, 1);
        k = k * k * (3 - 2 * k);
        return 1 - k * 0.97f;
    }

    /**
     * Desenhado no céu logo depois do planeta (mesma escala dos planetas: pos e raio já vêm encolhidos para caber no
     * alcance da câmera). raioOriginal é o raio de antes de encolher.
     */
    public static void desenhar(Matrix4f pose, String planeta, Vec3 pos, float raio, float raioOriginal, float time, float pt) {
        Estado e = de(planeta);
        if (e == null) return;
        var mc = Minecraft.getInstance();
        float p = progresso(e, pt);
        var cam = mc.gameRenderer.getMainCamera();
        Vector3f esq = new Vector3f(cam.getLeftVector()), cima = new Vector3f(cam.getUpVector());

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, FUMACA);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        // 1) o rio de fumaça: da cabeça até o planeta, chegando primeiro e depois engrossando
        Entity quem = mc.level.getEntity(e.quem);
        if (quem != null) {
            Vec3 c = cam.getPosition();
            float tam = FormaArautoCliente.suave(quem.getId());
            Vec3 cab = quem.getPosition(pt).add(0, Math.max(2, 2.8 * tam), 0).subtract(c);
            double dc = cab.length();
            Vec3 cabS = cab.scale(Math.min(1.0, 150.0 / Math.max(1, dc)));
            float chegou = Mth.clamp(p / 0.3f, 0, 1);
            int n = 70;
            for (int i = 0; i < n; i++) {
                float f = (i + (time * 0.04f) % 1f) / n;
                if (f > chegou) continue;
                Vec3 meio = cabS.lerp(pos, f);
                double onda = Math.sin(f * 18 - time * 0.2) * raioOriginal * 0.0;
                float lado = (float) (Math.sin(i * 2.3 + time * 0.07) * 0.35);
                Vec3 desv = new Vec3(esq.x() * lado + cima.x() * onda, esq.y() * lado + cima.y() * onda, esq.z() * lado + cima.z() * onda)
                        .scale(Mth.lerp(f, 1.5f, raio * 0.25f));
                float s = Mth.lerp(f, 3.5f, raio * 0.6f) * (0.75f + 0.3f * (float) Math.sin(i * 1.7));
                quad(b, pose, meio.add(desv), s, esq, cima, i * 0.9f + time * 0.01f, 0.85f);
            }
        }

        // 2) a casca de fumaça em volta do planeta (fecha conforme avança e aperta junto com ele)
        float cobre = Mth.clamp((p - 0.15f) / 0.35f, 0, 1);
        int fl = 90;
        for (int i = 0; i < fl; i++) {
            // pontos espalhados na esfera (espiral de Fibonacci), girando devagar
            double y = 1 - 2 * (i + 0.5) / fl, r = Math.sqrt(1 - y * y), a = i * 2.39996 + time * 0.004 * (i % 2 == 0 ? 1 : -1);
            Vec3 d = new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
            float pulso = 1.08f + 0.08f * (float) Math.sin(time * 0.05 + i);
            float alfa = Mth.clamp(cobre * 1.6f - (i / (float) fl) * 0.6f, 0, 1) * 0.92f;
            if (alfa <= 0.01f) continue;
            quad(b, pose, pos.add(d.scale(raio * pulso)), raio * 0.62f, esq, cima, i * 1.3f + time * 0.006f, alfa);
        }
        BufferUploader.drawWithShader(b.end());

        // 2b) o brilho âmbar das brasas dentro da fumaça (somado à luz, aparece contra o espaço escuro)
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < fl; i += 2) {
            double y = 1 - 2 * (i + 0.5) / fl, r = Math.sqrt(1 - y * y), a = i * 2.39996 + time * 0.004 * (i % 2 == 0 ? 1 : -1);
            Vec3 d = new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
            float alfa = Mth.clamp(cobre * 1.6f - (i / (float) fl) * 0.6f, 0, 1) * (0.35f + 0.25f * (float) Math.sin(time * 0.15 + i * 3));
            if (alfa <= 0.01f) continue;
            quadCor(b, pose, pos.add(d.scale(raio * 1.12)), raio * 0.5f, esq, cima, i * 0.7f - time * 0.01f, 1f, 0.62f, 0.15f, alfa);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.defaultBlendFunc();

        // 3) num planeta de guilda: os Lanternas de lá, pequeninos, atirando raios na fumaça (sem efeito)
        if (e.guilda && p < 0.85f) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < 14; i++) {
                double y = Math.sin(i * 1.9), r = Math.sqrt(1 - y * y), a = i * 2.1;
                Vec3 d = new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
                Vec3 sup = pos.add(d.scale(raio * 1.01));
                float ciclo = ((time * 0.07f + i * 0.37f) % 1f);
                Vec3 ponta = pos.add(d.scale(raio * (1.01 + 0.12 * ciclo)));
                linha(b, pose, sup, ponta, raio * 0.006f, esq, cima, 0.45f, 1f, 0.55f, 0.9f * (1 - ciclo));
                quad0(b, pose, sup, raio * 0.012f, esq, cima, 0.7f, 1f, 0.7f, 1f);
            }
            BufferUploader.drawWithShader(b.end());
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static void quad(BufferBuilder b, Matrix4f m, Vec3 c, float s, Vector3f esq, Vector3f cima, float giro, float alfa) {
        float cs = Mth.cos(giro) * s, sn = Mth.sin(giro) * s;
        // os dois eixos do quadrado, girados (cada nuvem gira de um jeito)
        float ux = esq.x() * cs + cima.x() * sn, uy = esq.y() * cs + cima.y() * sn, uz = esq.z() * cs + cima.z() * sn;
        float vx = -esq.x() * sn + cima.x() * cs, vy = -esq.y() * sn + cima.y() * cs, vz = -esq.z() * sn + cima.z() * cs;
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        b.vertex(m, x - ux - vx, y - uy - vy, z - uz - vz).uv(0, 1).color(1f, 1f, 1f, alfa).endVertex();
        b.vertex(m, x + ux - vx, y + uy - vy, z + uz - vz).uv(1, 1).color(1f, 1f, 1f, alfa).endVertex();
        b.vertex(m, x + ux + vx, y + uy + vy, z + uz + vz).uv(1, 0).color(1f, 1f, 1f, alfa).endVertex();
        b.vertex(m, x - ux + vx, y - uy + vy, z - uz + vz).uv(0, 0).color(1f, 1f, 1f, alfa).endVertex();
    }

    private static void quadCor(BufferBuilder b, Matrix4f m, Vec3 c, float s, Vector3f esq, Vector3f cima, float giro, float r, float g, float bl, float alfa) {
        float cs = Mth.cos(giro) * s, sn = Mth.sin(giro) * s;
        float ux = esq.x() * cs + cima.x() * sn, uy = esq.y() * cs + cima.y() * sn, uz = esq.z() * cs + cima.z() * sn;
        float vx = -esq.x() * sn + cima.x() * cs, vy = -esq.y() * sn + cima.y() * cs, vz = -esq.z() * sn + cima.z() * cs;
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        b.vertex(m, x - ux - vx, y - uy - vy, z - uz - vz).uv(0, 1).color(r, g, bl, alfa).endVertex();
        b.vertex(m, x + ux - vx, y + uy - vy, z + uz - vz).uv(1, 1).color(r, g, bl, alfa).endVertex();
        b.vertex(m, x + ux + vx, y + uy + vy, z + uz + vz).uv(1, 0).color(r, g, bl, alfa).endVertex();
        b.vertex(m, x - ux + vx, y - uy + vy, z - uz + vz).uv(0, 0).color(r, g, bl, alfa).endVertex();
    }

    private static void quad0(BufferBuilder b, Matrix4f m, Vec3 c, float s, Vector3f esq, Vector3f cima, float r, float g, float bl, float a) {
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        b.vertex(m, x - esq.x() * s - cima.x() * s, y - esq.y() * s - cima.y() * s, z - esq.z() * s - cima.z() * s).color(r, g, bl, a).endVertex();
        b.vertex(m, x + esq.x() * s - cima.x() * s, y + esq.y() * s - cima.y() * s, z + esq.z() * s - cima.z() * s).color(r, g, bl, a).endVertex();
        b.vertex(m, x + esq.x() * s + cima.x() * s, y + esq.y() * s + cima.y() * s, z + esq.z() * s + cima.z() * s).color(r, g, bl, a).endVertex();
        b.vertex(m, x - esq.x() * s + cima.x() * s, y - esq.y() * s + cima.y() * s, z - esq.z() * s + cima.z() * s).color(r, g, bl, a).endVertex();
    }

    private static void linha(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 c, float w, Vector3f esq, Vector3f cima, float r, float g, float bl, float al) {
        // um traço fino virado para a câmera
        Vec3 dir = c.subtract(a);
        Vector3f lado = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z).cross(new Vector3f(esq).cross(cima));
        if (lado.lengthSquared() < 1e-8) return;
        lado.normalize(w);
        b.vertex(m, (float) a.x - lado.x(), (float) a.y - lado.y(), (float) a.z - lado.z()).color(r, g, bl, al).endVertex();
        b.vertex(m, (float) a.x + lado.x(), (float) a.y + lado.y(), (float) a.z + lado.z()).color(r, g, bl, al).endVertex();
        b.vertex(m, (float) c.x + lado.x(), (float) c.y + lado.y(), (float) c.z + lado.z()).color(r, g, bl, al).endVertex();
        b.vertex(m, (float) c.x - lado.x(), (float) c.y - lado.y(), (float) c.z - lado.z()).color(r, g, bl, al).endVertex();
    }
}
