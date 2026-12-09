package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.Efeito;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.9.0: desenha os poderes das entidades (Efeito) como energia sólida: uma textura de veios de luz (feita aqui, em
 * pixels) que corre pela forma, numa camada brilhante por cima de uma camada mais densa. Cada efeito tem a sua
 * animação: abrir, crescer, romper o chão, prender, afundar e sumir.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT)
public final class EfeitosEnergia {
    private static final ResourceLocation TEX = LanternaMod.id("dynamic/energia_entidade");
    private static boolean pronta;

    private static final class Ativo {
        final Efeito e; final float inicio; final long semente;
        Ativo(Efeito e, float inicio, long semente) { this.e = e; this.inicio = inicio; this.semente = semente; }
    }

    private static final List<Ativo> ATIVOS = new ArrayList<>();

    public static void receber(Efeito e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (ATIVOS.size() > 120) ATIVOS.remove(0);
        ATIVOS.add(new Ativo(e, mc.level.getGameTime(), mc.level.random.nextLong()));
    }

    /** Quantos efeitos estão na tela (para o teste). */
    public static int ativos() { return ATIVOS.size(); }

    @SubscribeEvent
    public static void saiu(ClientPlayerNetworkEvent.LoggingOut e) { ATIVOS.clear(); }

    // ------------------------------------------------------------------ desenho

    @SubscribeEvent
    public static void desenhar(RenderLevelStageEvent ev) {
        if (ATIVOS.isEmpty() || ev.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        textura();
        float agora = mc.level.getGameTime() + ev.getPartialTick();
        ATIVOS.removeIf(a -> agora - a.inicio > a.e.dur());
        if (ATIVOS.isEmpty()) return;
        Vec3 cam = ev.getCamera().getPosition();
        PoseStack ps = ev.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        VertexConsumer corpo = buf.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        for (Ativo a : ATIVOS) desenhar(mc, a, agora, ps, cam, corpo, 0.75f, 0f);
        buf.endBatch(RenderType.entityTranslucentEmissive(TEX));
        VertexConsumer brilho = buf.getBuffer(RenderType.eyes(TEX));
        for (Ativo a : ATIVOS) desenhar(mc, a, agora, ps, cam, brilho, 0.9f, 0.06f);
        buf.endBatch(RenderType.eyes(TEX));
    }

    /** alfa: força da camada; infla: quanto a camada de brilho fica maior que o corpo. */
    private static void desenhar(Minecraft mc, Ativo a, float agora, PoseStack ps, Vec3 cam, VertexConsumer vc, float alfa, float infla) {
        Efeito e = a.e;
        float t = (agora - a.inicio) / Math.max(1, e.dur());         // 0..1
        float r = ((e.cor() >> 16) & 255) / 255f, g = ((e.cor() >> 8) & 255) / 255f, b = (e.cor() & 255) / 255f;
        Vec3 o = new Vec3(e.x(), e.y(), e.z());
        ps.pushPose();
        ps.translate(o.x - cam.x, o.y - cam.y, o.z - cam.z);
        Matrix4f m = ps.last().pose();
        float rolar = agora * 0.02f;
        switch (e.tipo()) {
            case Efeito.ONDA, Efeito.IMPACTO -> {
                float tam = e.tam();
                float abre = 1f - (1f - t) * (1f - t) * (1f - t);
                float raio = 0.6f + tam * abre;
                float some = 1f - t * t;
                float altura = (e.tipo() == Efeito.IMPACTO ? 0.8f : 1.6f) * (1f - t) * Math.max(0.4f, tam / 6f);
                // a parede que corre pelo chão
                anel(vc, m, raio * (1 + infla), 0.05f, altura * (1 + infla * 3), r, g, b, alfa * some, rolar, 40);
                // o chão: uma faixa larga
                disco(vc, m, raio * 0.55f, raio * (1 + infla), 0.08f, r, g, b, alfa * some * 0.7f, rolar, 40);
                if (e.tipo() == Efeito.IMPACTO) {
                    float h = 2.6f * (1f - t);
                    anel(vc, m, 0.35f + 0.5f * t, -0.2f, h, r, g, b, alfa * some, rolar * 2, 12);
                }
            }
            case Efeito.GRITO -> {
                Vec3 d = new Vec3(e.dx(), e.dy(), e.dz());
                if (d.lengthSqr() < 1e-6) d = new Vec3(0, 0, 1);
                d = d.normalize();
                Vec3 ref = Math.abs(d.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                Vec3 s = d.cross(ref).normalize(), u = s.cross(d).normalize();
                // cinco anéis saem um atrás do outro e se abrem no cone
                for (int k = 0; k < 5; k++) {
                    float tk = t * 1.6f - k * 0.13f;
                    if (tk < 0 || tk > 1) continue;
                    float dist = e.tam() * tk;
                    float raio = 0.4f + dist * 0.55f;
                    float largura = 0.35f + 0.5f * tk;
                    anelEm(vc, m, d.scale(dist), d, s, u, raio * (1 + infla), largura, r, g, b, alfa * (1 - tk), rolar + k, 32);
                }
            }
            case Efeito.ESPINHOS -> {
                RandomSource rnd = RandomSource.create(a.semente);
                int n = 16;
                float sobe = t < 0.18f ? t / 0.18f : (t > 0.7f ? Math.max(0, (1 - t) / 0.3f) : 1f);
                sobe = 1f - (1f - sobe) * (1f - sobe);
                for (int anelN = 0; anelN < 2; anelN++) {
                    float raio = e.tam() * (anelN == 0 ? 0.55f : 1f);
                    for (int k = 0; k < n; k++) {
                        float ang = (k + anelN * 0.5f) * Mth.TWO_PI / n + rnd.nextFloat() * 0.2f;
                        float h = (2.2f + rnd.nextFloat() * 2.4f) * (anelN == 0 ? 0.75f : 1f) * Math.max(0.5f, e.tam() / 6f);
                        float lean = 0.25f + rnd.nextFloat() * 0.3f;
                        Vec3 base = new Vec3(Mth.cos(ang) * raio, 0, Mth.sin(ang) * raio);
                        Vec3 ponta = base.add(Mth.cos(ang) * lean * h, h * sobe, Mth.sin(ang) * lean * h);
                        espinho(vc, m, base.add(0, -0.6, 0), ponta, (0.35f + rnd.nextFloat() * 0.2f) * (1 + infla * 2), r, g, b, alfa, rolar);
                    }
                }
                disco(vc, m, 0.2f, e.tam() * 1.15f, 0.06f, r, g, b, alfa * 0.5f * (1 - t), rolar, 40);
            }
            case Efeito.CORRENTES -> {
                Entity de = e.de() >= 0 ? mc.level.getEntity(e.de()) : null, ate = e.ate() >= 0 ? mc.level.getEntity(e.ate()) : null;
                if (de != null && ate != null) {
                    float pt = mc.getFrameTime();
                    Vec3 p0 = de.getPosition(pt).add(0, de.getBbHeight() * 0.6, 0).subtract(o);
                    Vec3 p1 = ate.getPosition(pt).add(0, ate.getBbHeight() * 0.5, 0).subtract(o);
                    float abre = Math.min(1, t * 6);
                    float some = t > 0.85f ? (1 - t) / 0.15f : 1f;
                    for (int k = 0; k < 3; k++) tentaculo(vc, m, p0, p1, abre, k * Mth.TWO_PI / 3 + agora * 0.15f, (0.22f + infla) * e.tam(), r, g, b, alfa * some, rolar);
                    // o laço em volta do alvo
                    ps.pushPose();
                    ps.translate(p1.x, p1.y - ate.getBbHeight() * 0.5, p1.z);
                    anel(vc, ps.last().pose(), ate.getBbWidth() * 0.9f + 0.3f, 0, ate.getBbHeight() * abre, r, g, b, alfa * some * 0.8f, rolar * 3, 16);
                    ps.popPose();
                }
            }
            case Efeito.CHAMAS -> {
                // o jorro de sangue fervendo: gotas de plasma que saem da boca, se abrem no cone e caem com o peso
                Vec3 d = new Vec3(e.dx(), e.dy(), e.dz());
                if (d.lengthSqr() < 1e-6) d = new Vec3(0, 0, 1);
                d = d.normalize();
                Vec3 ref = Math.abs(d.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                Vec3 sx = d.cross(ref).normalize(), ux = sx.cross(d).normalize();
                RandomSource rnd = RandomSource.create(a.semente);
                int n = 80;
                for (int k = 0; k < n; k++) {
                    float atraso = rnd.nextFloat() * 0.35f;
                    float u = (t - atraso) / 0.65f;
                    float ang = rnd.nextFloat() * Mth.TWO_PI, abre = rnd.nextFloat() * 0.26f;
                    float vel = 0.75f + rnd.nextFloat() * 0.35f;
                    if (u <= 0 || u >= 1) continue;
                    float dist = e.tam() * u * vel;
                    Vec3 lado = sx.scale(Mth.cos(ang) * abre).add(ux.scale(Mth.sin(ang) * abre));
                    Vec3 dirk = d.add(lado).normalize();
                    Vec3 p = dirk.scale(dist).add(0, -0.9 * u * u * (1 + e.tam() / 14f), 0);
                    Vec3 tras = dirk.scale(dist - 0.9f).add(0, -0.9 * (u - 0.06) * (u - 0.06) * (1 + e.tam() / 14f), 0);
                    float tam = 0.3f + 1.1f * u;
                    float quente = 1f - u;   // perto da boca é quase branco
                    float rr = Mth.lerp(quente * 0.35f, r, 1f), gg = Mth.lerp(quente * 0.35f, g, 0.75f), bb = Mth.lerp(quente * 0.35f, b, 0.5f);
                    espinho(vc, m, tras, p, tam * (1 + infla * 2), rr, gg, bb, alfa * (1 - u * u), rolar + k);
                }
                // o clarão na boca
                anelEm(vc, m, d.scale(0.2), d, sx, ux, 0.35f + 0.1f * Mth.sin(agora * 1.3f), 0.3f, r, g, b, alfa * (1 - t), rolar * 3, 16);
            }
            case Efeito.RASTRO -> {
                Entity de = e.de() >= 0 ? mc.level.getEntity(e.de()) : null;
                Vec3 fim = de != null ? de.getPosition(mc.getFrameTime()).subtract(o) : new Vec3(e.dx(), 0, e.dz()).scale(14);
                Vec3 d = fim.lengthSqr() < 1e-4 ? new Vec3(e.dx(), e.dy(), e.dz()) : fim.normalize();
                if (d.lengthSqr() < 1e-6) d = new Vec3(0, 0, 1);
                Vec3 ref = Math.abs(d.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                Vec3 sx = d.cross(ref).normalize(), ux = sx.cross(d).normalize();
                double len = fim.length();
                float some = t > 0.6f ? (1 - t) / 0.4f : 1f;
                // anéis de choque deixados pelo caminho, que se abrem e somem
                for (double k = 0.5; k < len; k += 1.4) {
                    float idade = (float) (1 - k / Math.max(1, len));
                    anelEm(vc, m, d.scale(k).add(0, 1.0, 0), d, sx, ux, 0.7f + idade * 1.4f, 0.25f, r, g, b, alfa * some * (1 - idade * 0.7f), rolar + (float) k, 20);
                }
                // as listras de velocidade
                RandomSource rnd = RandomSource.create(a.semente);
                for (int k = 0; k < 10; k++) {
                    float ang = rnd.nextFloat() * Mth.TWO_PI, rd = 0.6f + rnd.nextFloat() * 0.8f;
                    Vec3 off = sx.scale(Mth.cos(ang) * rd).add(ux.scale(Mth.sin(ang) * rd)).add(0, 1.0, 0);
                    double ini = Math.max(0, len - 3 - rnd.nextFloat() * 5);
                    espinho(vc, m, d.scale(ini).add(off), d.scale(len).add(off), 0.08f, r, g, b, alfa * some * 0.8f, rolar);
                }
                // os chifres de energia na frente
                if (de != null && t < 0.75f) {
                    Vec3 frente = fim.add(d.scale(0.8)).add(0, de.getBbHeight() * 0.7, 0);
                    espinho(vc, m, frente.add(sx.scale(0.5)), frente.add(d.scale(1.6)).add(sx.scale(1.1)).add(0, 0.8, 0), 0.28f, r, g, b, alfa, rolar);
                    espinho(vc, m, frente.add(sx.scale(-0.5)), frente.add(d.scale(1.6)).add(sx.scale(-1.1)).add(0, 0.8, 0), 0.28f, r, g, b, alfa, rolar);
                }
            }
            case Efeito.ESPIRAL -> {
                // os anéis da serpente se fechando: uma hélice que gira e aperta, com escamas (espinhos curtos) pelo corpo
                float raio = e.tam() * (1f - 0.55f * t);
                float entra = Math.min(1, t * 8), some = t > 0.9f ? (1 - t) / 0.1f : 1f;
                int voltas = 3, pts = 72;
                Vec3 ant = null;
                for (int k = 0; k <= pts; k++) {
                    float f = (float) k / pts;
                    if (f > entra) break;
                    float ang = f * voltas * Mth.TWO_PI + agora * 0.12f;
                    float rr = raio * (1.08f - 0.16f * f);
                    Vec3 p = new Vec3(Mth.cos(ang) * rr, 0.25 + f * 2.6, Mth.sin(ang) * rr);
                    if (ant != null) {
                        float grosso = 0.42f * (1 - 0.5f * f);
                        espinho(vc, m, ant, p, grosso * (1 + infla * 2), r, g, b, alfa * some, rolar + k);
                        if (k % 3 == 0) espinho(vc, m, p, p.add(Mth.cos(ang) * 0.5, 0.25, Mth.sin(ang) * 0.5), 0.12f, r, g, b, alfa * some, rolar);
                    }
                    ant = p;
                }
                // a cabeça da serpente na ponta, de boca aberta para o meio
                if (ant != null && entra >= 1) {
                    Vec3 dentro = new Vec3(-ant.x, 0, -ant.z).normalize().scale(1.2);
                    espinho(vc, m, ant, ant.add(dentro).add(0, 0.5, 0), 0.5f, r, g, b, alfa * some, rolar);
                    espinho(vc, m, ant, ant.add(dentro).add(0, -0.3, 0), 0.4f, r, g, b, alfa * some, rolar);
                }
                disco(vc, m, raio * 0.2f, raio * 1.1f, 0.06f, r, g, b, alfa * some * 0.35f, rolar, 40);
            }
            case Efeito.LUZ -> {
                // a luz da esperança: uma coluna que desce do céu, asas de penas que se abrem e anéis subindo
                Entity de = e.de() >= 0 && e.tam() < 2 ? mc.level.getEntity(e.de()) : null;
                if (de != null) { Vec3 pe = de.getPosition(mc.getFrameTime()).subtract(o); ps.translate(pe.x, pe.y, pe.z); m = ps.last().pose(); }
                float tam = e.tam();
                float desce = Math.min(1, t * 5), abre = 1f - (1f - Math.min(1, t * 2.5f)) * (1f - Math.min(1, t * 2.5f));
                float some = t > 0.7f ? (1 - t) / 0.3f : 1f;
                float alto = 22 * Math.max(0.35f, Math.min(1, tam / 6));
                float col = Math.max(0.45f, tam * 0.16f);
                float base = alto * (1 - desce);
                anel(vc, m, col * (1 + infla), base, alto - base, r, g, b, alfa * some, rolar * 3, 16);
                anel(vc, m, col * 0.45f, base, alto - base, 0.85f + r * 0.15f, 0.9f + g * 0.1f, 1f, alfa * some, -rolar * 4, 10);
                disco(vc, m, col, Math.max(col + 0.3f, tam * abre), 0.07f, r, g, b, alfa * some * 0.55f, rolar, 40);
                if (desce >= 1) {
                    // as asas: penas longas que se abrem dos dois lados e batem devagar
                    float bate = Mth.sin(agora * 0.25f) * 0.35f;
                    float asa = Math.max(1.2f, tam * 0.35f) * abre;
                    for (int lado = -1; lado <= 1; lado += 2) for (int k = 0; k < 6; k++) {
                        float ang = (0.15f + k * 0.17f) * lado;
                        Vec3 raiz = new Vec3(0, 1.4 + k * 0.05, 0);
                        Vec3 ponta = raiz.add(Mth.sin(ang + rolar) * asa * (1 - k * 0.08), asa * (0.25f + bate + k * 0.1f) * 0.6, Mth.cos(ang + rolar) * asa * (1 - k * 0.08) * 0.35);
                        espinho(vc, m, raiz, ponta, 0.22f - k * 0.02f, r, g, b, alfa * some, rolar + k);
                    }
                    // anéis de luz subindo
                    for (int k = 0; k < 3; k++) {
                        float f = ((t * 3 + k / 3f) % 1f);
                        anel(vc, m, col * 1.6f * (1 - f * 0.6f), f * 4, 0.12f, r, g, b, alfa * some * (1 - f), rolar, 24);
                    }
                }
            }
            case Efeito.DOMO -> {
                // o escudo da esperança: uma cúpula de luz com faixas e costelas, que cresce, pulsa e se desfaz no fim
                float entra = Math.min(1, t * 10), some = t > 0.92f ? (1 - t) / 0.08f : 1f;
                float R = e.tam() * (1f - (1 - entra) * (1 - entra)) * (1 + 0.02f * Mth.sin(agora * 0.3f));
                int fat = 9, gom = 24;
                for (int i = 0; i < fat; i++) {
                    float p0 = i * Mth.HALF_PI / fat, p1 = (i + 1) * Mth.HALF_PI / fat;
                    float r0 = Mth.cos(p0) * R, r1 = Mth.cos(p1) * R, y0 = Mth.sin(p0) * R, y1 = Mth.sin(p1) * R;
                    for (int k = 0; k < gom; k++) {
                        float a0 = k * Mth.TWO_PI / gom, a1 = (k + 1) * Mth.TWO_PI / gom;
                        float brilho = 0.18f + 0.12f * Mth.sin(agora * 0.15f + i * 0.7f + k * 0.5f);
                        quad(vc, m, new Vec3(Mth.cos(a0) * r0, y0, Mth.sin(a0) * r0), new Vec3(Mth.cos(a1) * r0, y0, Mth.sin(a1) * r0),
                                new Vec3(Mth.cos(a1) * r1, y1, Mth.sin(a1) * r1), new Vec3(Mth.cos(a0) * r1, y1, Mth.sin(a0) * r1),
                                r, g, b, alfa * some * brilho, (float) k / gom * 4 + rolar, (float) (k + 1) / gom * 4 + rolar, (float) i / fat, (float) (i + 1) / fat);
                    }
                    if (i % 3 == 0) anel(vc, m, r0 * 1.005f, y0, 0.14f, r, g, b, alfa * some, rolar * 2, gom);
                }
                for (int k = 0; k < 8; k++) {
                    float a0 = k * Mth.TWO_PI / 8 + agora * 0.004f;
                    Vec3 ant = null;
                    for (int i = 0; i <= 8; i++) {
                        float ph = i * Mth.HALF_PI / 8;
                        Vec3 q = new Vec3(Mth.cos(a0) * Mth.cos(ph) * R, Mth.sin(ph) * R, Mth.sin(a0) * Mth.cos(ph) * R);
                        if (ant != null) espinho(vc, m, ant, q, 0.09f * (1 + infla * 2), r, g, b, alfa * some, rolar + k);
                        ant = q;
                    }
                }
                anel(vc, m, R, 0, 0.5f, r, g, b, alfa * some, rolar, gom);
                disco(vc, m, R * 0.85f, R, 0.06f, r, g, b, alfa * some * 0.4f, rolar, gom);
            }
            case Efeito.PORTAL -> {
                // o portal índigo: um anel em pé, virado para a direção do salto, que se abre girando com runas (espinhos)
                // apontando para o meio, um véu escuro no centro e um anel de fora que pulsa; no fim ele se fecha num ponto
                Vec3 d = new Vec3(e.dx(), e.dy(), e.dz());
                if (d.lengthSqr() < 1e-6) d = new Vec3(0, 0, 1);
                d = d.normalize();
                Vec3 ref = Math.abs(d.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                Vec3 sd = d.cross(ref).normalize(), up = sd.cross(d).normalize();
                float abre = t < 0.25f ? 1f - (1f - t / 0.25f) * (1f - t / 0.25f) : t > 0.75f ? (1f - t) / 0.25f : 1f;
                float R = e.tam() * abre;
                if (R > 0.02f) {
                    float gira = agora * 0.15f;
                    anelEm(vc, m, Vec3.ZERO, d, sd, up, R * (1 + infla), 0.28f * e.tam(), r, g, b, alfa, rolar * 3, 40);
                    anelEm(vc, m, Vec3.ZERO, d, sd, up, R * 1.25f * (1 + 0.05f * Mth.sin(agora * 0.4f)), 0.08f * e.tam(), r, g, b, alfa * 0.6f, -rolar * 2, 40);
                    // o véu: anéis cada vez menores, mais escuros no meio
                    for (int k = 1; k <= 4; k++) anelEm(vc, m, d.scale(-0.02 * k), d, sd, up, R * (1 - k * 0.2f), 0.2f * R, r * 0.4f, g * 0.3f, b * 0.8f, alfa * 0.5f, rolar * (k + 1), 32);
                    for (int k = 0; k < 8; k++) {
                        float ang = gira + k * Mth.TWO_PI / 8;
                        Vec3 radial = sd.scale(Mth.cos(ang)).add(up.scale(Mth.sin(ang)));
                        espinho(vc, m, radial.scale(R * 1.05), radial.scale(R * 0.62).add(d.scale(0.15)), 0.16f * e.tam(), r, g, b, alfa, rolar + k);
                    }
                }
            }
            case Efeito.CRISTAL -> {
                // a prisão de cristal: um prisma violeta de várias faces que cresce do chão em volta do preso, com pontas
                // em cima e embaixo e brilho correndo pelas arestas; no fim racha (as faces se abrem) e some
                Entity de = e.de() >= 0 ? mc.level.getEntity(e.de()) : null;
                if (de != null) { Vec3 pe = de.getPosition(mc.getFrameTime()).subtract(o); ps.translate(pe.x, pe.y, pe.z); m = ps.last().pose(); }
                float sobe = Math.min(1, t * 8), racha = t > 0.85f ? (t - 0.85f) / 0.15f : 0f;
                float R = e.tam() * 0.9f + 0.3f, H = (de != null ? de.getBbHeight() : e.tam() * 2) * 1.15f * sobe;
                int faces = 7;
                for (int k = 0; k < faces; k++) {
                    float a0 = k * Mth.TWO_PI / faces + 0.3f, a1 = (k + 1) * Mth.TWO_PI / faces + 0.3f;
                    Vec3 fora = new Vec3(Mth.cos((a0 + a1) / 2), 0, Mth.sin((a0 + a1) / 2)).scale(racha * 1.5);
                    Vec3 b0 = new Vec3(Mth.cos(a0) * R, 0, Mth.sin(a0) * R).add(fora), b1 = new Vec3(Mth.cos(a1) * R, 0, Mth.sin(a1) * R).add(fora);
                    float al = alfa * (1 - racha) * (0.35f + 0.15f * Mth.sin(agora * 0.2f + k));
                    quad(vc, m, b0, b1, b1.add(0, H, 0), b0.add(0, H, 0), r, g, b, al, k * 0.5f + rolar, k * 0.5f + 0.5f + rolar, 0, 1);
                    // a ponta de cima e a de baixo (pirâmides)
                    Vec3 topo = new Vec3(0, H + R * 0.9f, 0).add(fora), base = new Vec3(0, -R * 0.35f, 0).add(fora);
                    quad(vc, m, b0.add(0, H, 0), b1.add(0, H, 0), topo, topo, r, g, b, al * 1.2f, 0, 1, 0, 1);
                    quad(vc, m, b1, b0, base, base, r, g, b, al, 0, 1, 0, 1);
                    // as arestas brilhando
                    espinho(vc, m, b0, b0.add(0, H, 0), 0.06f + 0.04f * R, Math.min(1, r + 0.3f), Math.min(1, g + 0.3f), Math.min(1, b + 0.3f), alfa * (1 - racha), rolar + k);
                }
            }
            case Efeito.MARTELO -> {
                // o martelo da vontade: um martelo enorme de energia verde aparece no alto, cai girando para a frente e
                // bate no chão (aos 30% do tempo); depois do golpe ele racha em anéis e some
                Vec3 f = new Vec3(e.dx(), 0, e.dz());
                if (f.lengthSqr() < 1e-6) f = new Vec3(0, 0, 1);
                f = f.normalize();
                Vec3 lado = new Vec3(-f.z, 0, f.x);
                float R = e.tam();
                float queda = Math.min(1, t / 0.3f), q2 = queda * queda;
                float some = t > 0.3f ? 1f - (t - 0.3f) / 0.7f : 1f;
                // o cabo gira de "em pé atrás" até deitado no golpe
                float ang = (1 - q2) * 1.4f;
                Vec3 cabeca = new Vec3(0, R * 0.55 + (1 - q2) * R * 2.2, 0).add(f.scale(-(1 - q2) * R * 0.8));
                Vec3 dirCabo = f.scale(-Math.cos(ang)).add(0, Math.sin(ang), 0).normalize();
                Vec3 ponta = cabeca.add(dirCabo.scale(R * 1.6)).add(0, R * 0.3, 0);
                espinho(vc, m, cabeca, ponta, R * 0.12f, r, g, b, alfa * some, rolar);
                // a cabeça do martelo: um bloco feito de quatro faces e as tampas
                float hw = R * 0.45f, hh = R * 0.5f, hl = R * 0.9f;
                Vec3 up = dirCabo.cross(lado).normalize();
                if (up.y < 0) up = up.scale(-1);
                Vec3[] cs = new Vec3[8];
                for (int i = 0; i < 8; i++) cs[i] = cabeca.add(lado.scale(((i & 1) == 0 ? -1 : 1) * hl)).add(up.scale(((i & 2) == 0 ? -1 : 1) * hh)).add(dirCabo.scale(((i & 4) == 0 ? -1 : 1) * hw));
                int[][] fc = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
                for (int[] q : fc) quad(vc, m, cs[q[0]], cs[q[1]], cs[q[2]], cs[q[3]], r, g, b, alfa * some * 0.75f, rolar, rolar + 1, 0, 1);
                for (int[] q : fc) for (int i = 0; i < 4; i++) espinho(vc, m, cs[q[i]], cs[q[(i + 1) % 4]], 0.05f * R, Math.min(1, r + 0.4f), Math.min(1, g + 0.4f), Math.min(1, b + 0.4f), alfa * some, rolar);
                if (t > 0.3f) {
                    float tt = (t - 0.3f) / 0.7f;
                    anel(vc, m, R * (0.6f + tt * 1.2f), 0.05f, R * 0.4f * (1 - tt), r, g, b, alfa * (1 - tt), rolar, 40);
                    disco(vc, m, 0, R * (0.8f + tt), 0.07f, r, g, b, alfa * (1 - tt) * 0.5f, rolar, 40);
                }
            }
            case Efeito.MURALHA -> {
                // a muralha da vontade: uma parede de placas de energia (como tijolos) que sobe do chão, com as bordas
                // brilhando e ondas correndo de um lado ao outro; no fim ela desce de volta
                Vec3 f = new Vec3(e.dx(), 0, e.dz());
                if (f.lengthSqr() < 1e-6) f = new Vec3(0, 0, 1);
                f = f.normalize();
                Vec3 lado = new Vec3(-f.z, 0, f.x);
                float L = e.tam() / 2, H = e.de() / 10f;
                float sobe = Math.min(1, t * 10), desce = t > 0.9f ? (1 - t) / 0.1f : 1f;
                float h = H * sobe * desce;
                int colunas = Math.max(3, (int) (e.tam() / 1.5f)), linhas = Math.max(2, (int) (H / 1.5f));
                for (int i = 0; i < colunas; i++) for (int j = 0; j < linhas; j++) {
                    float y0 = h * j / linhas, y1 = h * (j + 1) / linhas;
                    float desloc = (j % 2) * 0.5f;
                    float x0 = -L + 2 * L * Math.max(0, Math.min(1, (i + desloc - 0.5f) / colunas)), x1 = -L + 2 * L * Math.max(0, Math.min(1, (i + desloc + 0.5f) / colunas));
                    if (x1 - x0 < 0.05f) continue;
                    float brilho = 0.3f + 0.25f * Mth.sin(agora * 0.25f - i * 0.6f + j * 0.4f);
                    Vec3 a0 = lado.scale(x0 + 0.04).add(0, y0 + 0.04, 0), a1 = lado.scale(x1 - 0.04).add(0, y0 + 0.04, 0);
                    quad(vc, m, a0, a1, a1.add(0, y1 - y0 - 0.08, 0), a0.add(0, y1 - y0 - 0.08, 0), r, g, b, alfa * brilho, i * 0.3f + rolar, i * 0.3f + 0.3f + rolar, 0, 1);
                }
                Vec3 e0 = lado.scale(-L), e1 = lado.scale(L);
                espinho(vc, m, e0, e1, 0.12f, r, g, b, alfa, rolar);
                espinho(vc, m, e0.add(0, h, 0), e1.add(0, h, 0), 0.12f, r, g, b, alfa, rolar);
                espinho(vc, m, e0, e0.add(0, h, 0), 0.12f, r, g, b, alfa, rolar);
                espinho(vc, m, e1, e1.add(0, h, 0), 0.12f, r, g, b, alfa, rolar);
            }
            case Efeito.FURIA -> {
                Entity ate = e.ate() >= 0 ? mc.level.getEntity(e.ate()) : null;
                if (ate != null && ate.isAlive()) {
                    Vec3 pe = ate.getPosition(mc.getFrameTime()).subtract(o);
                    float h = ate.getBbHeight(), w = Math.max(0.5f, ate.getBbWidth());
                    float entra = Math.min(1, t * 12), some = t > 0.9f ? (1 - t) / 0.1f : 1f;
                    RandomSource rnd = RandomSource.create(a.semente);
                    // labaredas de fúria subindo em volta do corpo
                    for (int k = 0; k < 10; k++) {
                        float ang = k * Mth.TWO_PI / 10 + rnd.nextFloat() * 0.3f + agora * 0.05f;
                        float fl = 0.5f + 0.5f * Mth.sin(agora * (0.5f + rnd.nextFloat() * 0.4f) + k);
                        float altura = h * (0.6f + 0.6f * fl) * entra;
                        Vec3 base = pe.add(Mth.cos(ang) * w * 0.7, 0, Mth.sin(ang) * w * 0.7);
                        espinho(vc, m, base, base.add(Mth.cos(ang) * 0.15, altura, Mth.sin(ang) * 0.15), 0.22f * w, r, g, b, alfa * some * (0.5f + 0.5f * fl), rolar + k);
                    }
                    ps.pushPose();
                    ps.translate(pe.x, pe.y, pe.z);
                    anel(vc, ps.last().pose(), w * 0.9f, 0, h * 0.25f * entra, r, g, b, alfa * some * 0.7f, rolar * 4, 16);
                    disco(vc, ps.last().pose(), 0, w * 1.1f, 0.05f, r, g, b, alfa * some * 0.4f, rolar, 16);
                    ps.popPose();
                }
            }
            default -> {}
        }
        ps.popPose();
    }

    // ------------------------------------------------------------------ formas

    private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b, float a, float u, float vv) {
        vc.vertex(m, x, y, z).color(r, g, b, Mth.clamp(a, 0, 1)).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0, 1, 0).endVertex();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b2, Vec3 c, Vec3 d, float r, float g, float b, float al, float u0, float u1, float v0, float v1) {
        v(vc, m, (float) a.x, (float) a.y, (float) a.z, r, g, b, al, u0, v0);
        v(vc, m, (float) b2.x, (float) b2.y, (float) b2.z, r, g, b, al, u1, v0);
        v(vc, m, (float) c.x, (float) c.y, (float) c.z, r, g, b, al, u1, v1);
        v(vc, m, (float) d.x, (float) d.y, (float) d.z, r, g, b, al, u0, v1);
        // as duas faces
        v(vc, m, (float) d.x, (float) d.y, (float) d.z, r, g, b, al, u0, v1);
        v(vc, m, (float) c.x, (float) c.y, (float) c.z, r, g, b, al, u1, v1);
        v(vc, m, (float) b2.x, (float) b2.y, (float) b2.z, r, g, b, al, u1, v0);
        v(vc, m, (float) a.x, (float) a.y, (float) a.z, r, g, b, al, u0, v0);
    }

    /** Uma parede em anel (cilindro aberto) de y0 a y0+h; a borda de cima se apaga. */
    private static void anel(VertexConsumer vc, Matrix4f m, float raio, float y0, float h, float r, float g, float b, float a, float rolar, int n) {
        if (h <= 0.01f || a <= 0.01f) return;
        for (int k = 0; k < n; k++) {
            float a0 = k * Mth.TWO_PI / n, a1 = (k + 1) * Mth.TWO_PI / n;
            Vec3 b0 = new Vec3(Mth.cos(a0) * raio, y0, Mth.sin(a0) * raio), b1 = new Vec3(Mth.cos(a1) * raio, y0, Mth.sin(a1) * raio);
            float u0 = (float) k / n * 4 + rolar, u1 = (float) (k + 1) / n * 4 + rolar;
            quad(vc, m, b0, b1, b1.add(0, h, 0), b0.add(0, h, 0), r, g, b, a, u0, u1, 0, Math.max(0.3f, h / 3));
        }
    }

    /** Uma faixa plana no chão (coroa) entre r0 e r1. */
    private static void disco(VertexConsumer vc, Matrix4f m, float r0, float r1, float y, float r, float g, float b, float a, float rolar, int n) {
        if (a <= 0.01f) return;
        for (int k = 0; k < n; k++) {
            float a0 = k * Mth.TWO_PI / n, a1 = (k + 1) * Mth.TWO_PI / n;
            quad(vc, m, new Vec3(Mth.cos(a0) * r0, y, Mth.sin(a0) * r0), new Vec3(Mth.cos(a1) * r0, y, Mth.sin(a1) * r0),
                    new Vec3(Mth.cos(a1) * r1, y, Mth.sin(a1) * r1), new Vec3(Mth.cos(a0) * r1, y, Mth.sin(a0) * r1),
                    r, g, b, a, (float) k / n * 4 + rolar, (float) (k + 1) / n * 4 + rolar, 0, (r1 - r0) / 3);
        }
    }

    /** Um anel em pé, no plano (s, u), com centro c, que avança ao longo de d (a borda de trás um pouco atrás). */
    private static void anelEm(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 d, Vec3 s, Vec3 u, float raio, float largura, float r, float g, float b, float a, float rolar, int n) {
        if (a <= 0.01f) return;
        for (int k = 0; k < n; k++) {
            float a0 = k * Mth.TWO_PI / n, a1 = (k + 1) * Mth.TWO_PI / n;
            Vec3 e0 = s.scale(Mth.cos(a0)).add(u.scale(Mth.sin(a0))), e1 = s.scale(Mth.cos(a1)).add(u.scale(Mth.sin(a1)));
            Vec3 f0 = c.add(e0.scale(raio)), f1 = c.add(e1.scale(raio));
            Vec3 t0 = c.subtract(d.scale(largura)).add(e0.scale(raio * 0.82f)), t1 = c.subtract(d.scale(largura)).add(e1.scale(raio * 0.82f));
            quad(vc, m, t0, t1, f1, f0, r, g, b, a, (float) k / n * 3 + rolar, (float) (k + 1) / n * 3 + rolar, 0, 0.5f);
        }
    }

    /** Uma garra de cristal: quatro faces de base até a ponta. */
    private static void espinho(VertexConsumer vc, Matrix4f m, Vec3 base, Vec3 ponta, float larg, float r, float g, float b, float a, float rolar) {
        Vec3 d = ponta.subtract(base);
        if (d.lengthSqr() < 0.01) return;
        Vec3 dn = d.normalize();
        Vec3 ref = Math.abs(dn.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 s = dn.cross(ref).normalize().scale(larg), u = dn.cross(s).normalize().scale(larg);
        Vec3[] c = {base.add(s), base.add(u), base.subtract(s), base.subtract(u)};
        Vec3 meio = base.add(d.scale(0.25)).add(s.scale(0.25));
        for (int k = 0; k < 4; k++) {
            Vec3 p0 = c[k], p1 = c[(k + 1) % 4];
            // um ombro no primeiro quarto dá forma de garra
            Vec3 m0 = p0.add(d.scale(0.25)).add(s.scale(0.15)), m1 = p1.add(d.scale(0.25)).add(s.scale(0.15));
            quad(vc, m, p0, p1, m1, m0, r, g, b, a, k * 0.25f + rolar, (k + 1) * 0.25f + rolar, 0, 0.3f);
            quad(vc, m, m0, m1, ponta, ponta, r, g, b, a, k * 0.25f + rolar, (k + 1) * 0.25f + rolar, 0.3f, 1.2f);
        }
    }

    /** Um tentáculo: uma fita torcida que ondula de p0 até p0 + (p1 - p0) * abre. */
    private static void tentaculo(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, float abre, float fase, float larg, float r, float g, float b, float a, float rolar) {
        Vec3 d = p1.subtract(p0);
        double comp = d.length();
        if (comp < 0.1) return;
        Vec3 dn = d.normalize();
        Vec3 ref = Math.abs(dn.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 s = dn.cross(ref).normalize(), u = dn.cross(s).normalize();
        int n = 24;
        Vec3 antA = null, antB = null;
        for (int k = 0; k <= n; k++) {
            float f = (float) k / n * abre;
            float onda = Mth.sin(f * 9 + fase) * 0.6f * Mth.sin(f * Mth.PI);
            float giro = fase + f * 6;
            Vec3 lado = s.scale(Mth.cos(giro)).add(u.scale(Mth.sin(giro)));
            Vec3 c = p0.add(d.scale(f)).add(lado.scale(onda));
            float w = larg * (1.2f - f * 0.7f);
            Vec3 perp = lado.cross(dn).normalize().scale(w);
            Vec3 A = c.add(perp), B = c.subtract(perp);
            if (antA != null) quad(vc, m, antA, antB, B, A, r, g, b, a, 0, 1, (k - 1) * 0.15f + rolar * 3, k * 0.15f + rolar * 3);
            antA = A; antB = B;
        }
    }

    // ------------------------------------------------------------------ a textura (veios de luz)

    private static void textura() {
        if (pronta) return;
        pronta = true;
        int N = 64, G = 6;
        RandomSource rnd = RandomSource.create(4242);
        float[][] px = new float[G][G], py = new float[G][G];
        for (int i = 0; i < G; i++) for (int j = 0; j < G; j++) { px[i][j] = rnd.nextFloat(); py[i][j] = rnd.nextFloat(); }
        NativeImage img = new NativeImage(N, N, false);
        float cel = (float) N / G;
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            // Worley que se repete nas bordas: perto da divisa entre células = veio claro
            float f1 = 9, f2 = 9;
            float gx = x / cel, gy = y / cel;
            int cx = (int) gx, cy = (int) gy;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int ix = cx + dx, iy = cy + dy;
                int wx = Math.floorMod(ix, G), wy = Math.floorMod(iy, G);
                float qx = ix + px[wx][wy], qy = iy + py[wx][wy];
                float dd = (float) Math.sqrt((qx - gx) * (qx - gx) + (qy - gy) * (qy - gy));
                if (dd < f1) { f2 = f1; f1 = dd; } else if (dd < f2) f2 = dd;
            }
            float veio = Mth.clamp(1f - (f2 - f1) * 4.5f, 0, 1);
            veio = veio * veio;
            float miolo = Mth.clamp(1f - f1 * 1.1f, 0, 1) * 0.35f;
            float br = Mth.clamp(0.55f + 0.45f * veio + miolo * 0.3f, 0, 1);
            float al = Mth.clamp(0.5f + 0.5f * veio + miolo, 0, 1);
            int c = (int) (br * 255);
            img.setPixelRGBA(x, y, ((int) (al * 255) << 24) | (c << 16) | (c << 8) | c);
        }
        Minecraft.getInstance().getTextureManager().register(TEX, new DynamicTexture(img));
    }

    private EfeitosEnergia() {}
}
