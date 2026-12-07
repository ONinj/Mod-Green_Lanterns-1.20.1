package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.60.6: a prisão de cada entidade, dentro da Fonte (como no epílogo da Noite Mais Densa): um caixão de pedra
 * gigante (modelo GeckoLib, ferramentas/modelo_prisao.py) amarrado por correntes de energia na cor da Tropa, que
 * cruzam por cima dele e descem até argolas no chão e pilares; na frente, o emblema com o símbolo da entidade.
 * Clique direito numa corrente (ou no caixão): a entidade fala (PrisaoScreen) e aparece como uma projeção de luz
 * acima do caixão, enquanto a tampa treme e as correntes se esticam.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PrisaoCliente {
    /** O caixão: centro da base. Escala 8 (o modelo tem 72 x 46 x 108 unidades: ~36 x 23 x 54 blocos). */
    public static final Vec3 CAIXAO = new Vec3(0.5, 100, -92);
    static final float ESCALA = 8f;
    static final double HX = 18.8, HZ = 27.8, TOPO = 124.2;

    // ===================== o modelo do caixão =====================

    static final class Ator implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        float tempo;
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {}
        @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
        @Override public double getTick(Object o) { return tempo; }
    }

    static final class Modelo extends GeoModel<Ator> {
        // 1.6.0: depois que a entidade sai, o caixão quebrado e apagado (ferramentas/modelo_prisao_quebrada.py)
        @Override public ResourceLocation getModelResource(Ator a) { return LanternaMod.id(livre ? "geo/entity/prisao_caixao_quebrado.geo.json" : "geo/entity/prisao_caixao.geo.json"); }
        @Override public ResourceLocation getTextureResource(Ator a) { return LanternaMod.id(livre ? "textures/entity/prisao_caixao_quebrado.png" : "textures/entity/prisao_caixao.png"); }
        @Override public ResourceLocation getAnimationResource(Ator a) { return LanternaMod.id("animations/entity/necron.animation.json"); }

        @Override
        public void setCustomAnimations(Ator a, long id, AnimationState<Ator> st) {
            // a tampa treme quando a entidade fala
            float tr = livre ? 0 : falando;
            getBone("tampa").ifPresent(b -> {
                b.setRotX((float) Math.sin(a.tempo * 2.1) * 0.006f * tr);
                b.setRotZ((float) Math.sin(a.tempo * 1.7 + 1) * 0.008f * tr);
                b.setPosY((float) Math.abs(Math.sin(a.tempo * 1.3)) * 0.4f * tr);
            });
        }
    }

    static final class Rend extends GeoObjectRenderer<Ator> {
        final Ator ator = new Ator();
        float cr = 1, cg = 1, cb = 1, brilho = 1;
        /** 0.60.8: a Tropa da Fonte (o brilho das rachaduras é a lava da cor dela) e a fase da lava (0..1). */
        String tropa = "verde";
        float fase;

        Rend() {
            super(new Modelo());
            addRenderLayer(new GeoRenderLayer<>(this) {
                @Override
                public void render(PoseStack ps, Ator an, BakedGeoModel model, RenderType type, MultiBufferSource bufs, VertexConsumer buffer, float pt, int luz, int ov) {
                    // 0.60.8: as rachaduras brilham como lava/energia correndo, na cor da própria Tropa: duas fases da lava
                    // que se alternam devagar (o calor parece andar pelas rachaduras)
                    if (livre) return;   // apagada: as rachaduras não brilham mais
                    ps.pushPose();
                    ps.translate(-0.5, -0.51, -0.5);
                    for (int k = 0; k < 2; k++) {
                        float a = Math.min(1f, brilho) * (k == 0 ? 1 - fase : fase);
                        if (a < 0.02f) continue;
                        RenderType lava = RenderType.entityTranslucentEmissive(LanternaMod.id("textures/entity/prisao_lava_" + tropa + (k == 0 ? "_a" : "_b") + ".png"));
                        getRenderer().reRender(model, ps, bufs, an, lava, bufs.getBuffer(lava), pt, LightTexture.FULL_BRIGHT, ov, 1f, 1f, 1f, a);
                    }
                    ps.popPose();
                }
            });
        }

        @Override
        public RenderType getRenderType(Ator an, ResourceLocation texture, @Nullable MultiBufferSource bufs, float pt) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }

    private static Rend rend;
    /** 0..1: o quanto a entidade está falando agora (suavizado). */
    static float falando;

    // ===================== as correntes =====================

    /** A força do selo (0..100), mandada pelo servidor: correntes fracas piscam e perdem o brilho. */
    public static float forcaSelo = 100;
    /** 1.6.0: a entidade já saiu desta prisão (mandado pelo servidor com a força do selo). */
    public static boolean livre;

    public static List<Vec3[]> correntes() { return com.lanterna.fonte.Prisao.correntes(); }

    /** Desenha a corrente elo por elo ao longo da linha. */
    static void corrente(Luz3D l, Vec3[] pts, float tempo, double estica) {
        double elo = 2.0;
        int conta = 0;
        for (int s = 0; s < pts.length - 1; s++) {
            Vec3 a = pts[s], z = pts[s + 1];
            Vec3 d = z.subtract(a);
            double comp = d.length();
            if (comp < 0.1) continue;
            Vec3 dir = d.scale(1 / comp);
            Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 u = dir.cross(up).normalize(), v = dir.cross(u).normalize();
            int n = (int) Math.max(1, Math.round(comp / elo));
            for (int i = 0; i < n; i++, conta++) {
                Vec3 c = a.add(dir.scale((i + 0.5) * comp / n));
                // a corrente vibra um pouco quando a entidade força
                c = c.add(v.scale(Math.sin(tempo * 0.9 + conta) * 0.08 * estica));
                Vec3 lado = (conta % 2 == 0 ? u : v).scale(0.55);
                Vec3 meio = dir.scale(1.05);
                Vec3 a1 = c.subtract(meio).add(lado), a2 = c.add(meio).add(lado), b1 = c.subtract(meio).subtract(lado), b2 = c.add(meio).subtract(lado);
                l.tubo(a1, a2, 0.17, 0.17);
                l.tubo(b1, b2, 0.17, 0.17);
                l.tubo(a1, b1, 0.17, 0.17);
                l.tubo(a2, b2, 0.17, 0.17);
            }
        }
    }

    // ===================== o desenho =====================

    /**
     * 0.60.8: o caixão de pedra é desenhado junto com os blocos sólidos (antes das entidades e dos constructos), para
     * não tapar o laser e os constructos na frente dele (eles são translúcidos e não marcam profundidade).
     */
    @SubscribeEvent
    public static void desenharCaixao(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Tropa t = tropaDaFonte();
        if (t == null) return;
        float tempo = mc.level.getGameTime() + e.getPartialTick();
        var cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        if (rend == null) rend = new Rend();
        rend.brilho = livre ? 0 : 0.75f + 0.25f * (float) Math.sin(tempo * 0.05) + 0.4f * falando;
        rend.tropa = t.nome;
        rend.fase = 0.5f + 0.5f * (float) Math.sin(tempo * 0.035);
        rend.ator.tempo = tempo;
        ps.pushPose();
        ps.translate(CAIXAO.x - cam.x, CAIXAO.y - cam.y, CAIXAO.z - cam.z);
        ps.scale(ESCALA, ESCALA, ESCALA);
        ps.translate(-0.5, -0.51, -0.5);
        rend.render(ps, rend.ator, buf, null, null, LightTexture.pack(10, 13));
        ps.popPose();
        buf.endBatch();
    }

    @SubscribeEvent
    public static void desenhar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Tropa t = tropaDaFonte();
        if (t == null || livre) return;   // 1.6.0: quebrada: as correntes de energia estão no chão (parte do modelo)
        float tempo = mc.level.getGameTime() + e.getPartialTick();
        boolean fala = mc.screen instanceof com.lanterna.client.fonte.PrisaoScreen;
        falando += ((fala ? 1 : 0) - falando) * 0.03f;
        var cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        // as correntes, o emblema e a projeção (luz)
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer vc = buf.getBuffer(com.lanterna.client.render.LanternaRenderTypes.BRILHO);
        Luz3D l = new Luz3D(ps, vc, t.cor, tempo);
        // a força do selo: abaixo de 60% as correntes piscam e perdem o brilho
        float fraco = Math.max(0, (60 - forcaSelo) / 60f);
        float pisca = fraco > 0 && Math.sin(tempo * 0.6) * Math.sin(tempo * 0.23) > 0.6 - fraco ? 0.35f : 1f;
        l.alfa = (0.85f + 0.15f * (float) Math.sin(tempo * 0.07) + 0.4f * falando) * (0.45f + 0.55f * forcaSelo / 100f) * pisca;
        for (Vec3[] c : correntes()) corrente(l, c, tempo, 0.4 + 2.5 * falando);
        emblema(l, t, tempo);
        if (falando > 0.02f) {
            ps.pushPose();
            Vec3 pr = CAIXAO.add(0, 31 + Math.sin(tempo * 0.05), 0);
            ps.translate(pr.x, pr.y, pr.z);
            ps.mulPose(Axis.YP.rotationDegrees(180));   // a frente (-z) olha para a ponte (+z)
            ps.scale(2.2f, 2.2f, 2.2f);
            Luz3D lp = new Luz3D(ps, vc, t.cor, tempo);
            lp.alfa = falando;
            CriaturasLuz.desenhar(t, lp, tempo);
            ps.popPose();
        }
        ps.popPose();
        buf.endBatch(com.lanterna.client.render.LanternaRenderTypes.BRILHO);
    }

    @Nullable
    static Tropa tropaDaFonte() {
        var mc = Minecraft.getInstance();
        String nome = com.lanterna.fonte.Fonte.fonteDe(mc.level);
        if (nome == null) return null;
        for (Tropa x : Tropa.values()) if (x.nome.equals(nome)) return x;
        return null;
    }

    // ===================== o emblema: o símbolo de cada entidade =====================

    /** 16 x 16: o símbolo de cada entidade (não o rosto: algo que lembre ela). */
    /** Íon: o rosto de um tubarão de frente, focinho pontudo, olhos dos lados e a bocarra aberta com os dentes. */
    static final String[] PEIXE = {
            ".......##.......", "......####......", ".....######.....", "....########....", "...##########...", "..#..######..#..",
            ".##..######..##.", "################", "#.##.##..##.##.#", "#..#..#..#..#..#", "#..............#", "#.#..#.##.#..#.#",
            ".#.##.####.##.#.", "..############..", "....########....", "......####......"};
    static final String[] BESOURO = {
            ".##..........##.", "#..#........#..#", "#.#..........#.#", ".#.#........#.#.", "...##......##...", "....##.##.##....",
            ".....######.....", "...#.##..##.#...", "..#.########.#..", "....#..##..#....", "...#.######.#...", "..#..######..#..",
            ".....######.....", "......####......", ".......##.......", "................"};
    static final String[] TOURO = {
            "#..............#", "##............##", ".##..........##.", "..###......###..", "...###....###...", "....########....",
            "...##########...", "...#.##..##.#...", "...##########...", "....########....", "....#.#..#.#....", ".....######.....",
            ".....#.##.#.....", "......#..#......", ".......##.......", "................"};
    static final String[] SERPENTE = {
            ".....######.....", "...##......##...", "..#..######..#..", ".#..#......#..#.", ".#.#..####..#.#.", "#..#.#....#.#..#",
            "#.#..#.##.#..#.#", "#.#..#.#..#..#.#", "#.#..#..###..#.#", "#..#.#......#..#", ".#.#..######.#..", ".#..#........#..",
            "..#..########...", "...##.......##..", ".....#######.##.", "............#..#"};
    static final String[] AVE = {
            "................", "#..............#", "##............##", ".##....##....##.", "..###.####.###..", "...##########...",
            "....########....", ".....######.....", "......####......", "......####......", ".....######.....", "....##.##.##....",
            "...##..##..##...", "..#....##....#..", "................", "................"};
    static final String[] OLHO = {
            "....########....", "..##........##..", ".#....####....#.", "#....#....#....#", "#...#..##..#...#", "#....#....#....#",
            ".#....####....#.", "..##........##..", "....########....", "...#.#.##.#.#...", "..#..#.##.#..#..", "..#.#..##..#.#..",
            ".#..#..##..#..#.", ".#.#...##...#.#.", "#..#..#..#..#..#", "#.#..#....#..#.#"};
    static final String[] CORACAO = {
            "................", "..####....####..", ".######..######.", "################", "###.##.##.##.###", "################",
            ".##############.", "..#.#.####.#.#..", "...##########...", "....#.####.#....", ".....######.....", "......####......",
            ".......##.......", "................", "................", "................"};

    static String[] simbolo(Tropa t) {
        return switch (t) {
            case VERDE -> PEIXE; case AMARELO -> BESOURO; case VERMELHO -> TOURO; case LARANJA -> SERPENTE;
            case AZUL -> AVE; case INDIGO -> OLHO; case VIOLETA -> CORACAO;
        };
    }

    static void emblema(Luz3D l, Tropa t, float tempo) {
        double z = CAIXAO.z + HZ + 0.9;
        Vec3 c = new Vec3(CAIXAO.x, CAIXAO.y + 12, z);
        // o anel do emblema
        int n = 40;
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            l.tubo(c.add(Math.cos(a0) * 7.2, Math.sin(a0) * 7.2, 0), c.add(Math.cos(a1) * 7.2, Math.sin(a1) * 7.2, 0), 0.32, 0.32);
        }
        // o símbolo, ponto por ponto (cada ponto acende um pouco depois do outro)
        String[] s = simbolo(t);
        double px = 0.62;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (s[y].charAt(x) != '#') continue;
            Vec3 q = c.add((x - 7.5) * px, (7.5 - y) * px, 0);
            float k = 0.8f + 0.2f * (float) Math.sin(tempo * 0.12 - (x + y) * 0.4);
            float antes = l.alfa;
            l.alfa = antes * k * 1.6f;
            l.tubo(q, q.add(0, 0, 0.5), 0.42, 0.42);
            l.bola(q.add(0, 0, 0.6), 0.36);
            l.alfa = antes;
        }
    }

    // ===================== o clique nas correntes =====================

    /** A mira está numa corrente da prisão (dentro da Fonte)? */
    public static boolean miraCorrente() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || tropaDaFonte() == null) return false;
        Vec3 olho = mc.player.getEyePosition(), dir = mc.player.getViewVector(1);
        // 1.6.0: na prisão quebrada, o clique em qualquer parte do caixão
        if (livre) return new net.minecraft.world.phys.AABB(CAIXAO.x - HX, CAIXAO.y, CAIXAO.z - HZ, CAIXAO.x + HX, TOPO, CAIXAO.z + HZ)
                .clip(olho, olho.add(dir.scale(40))).isPresent();
        for (Vec3[] c : correntes())
            for (int i = 0; i < c.length - 1; i++) if (distancia(olho, dir, 60, c[i], c[i + 1]) < 1.4) return true;
        return false;
    }

    /** O clique nas correntes vem antes do escudo do botão direito. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void clique(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem()) return;
        var mc = Minecraft.getInstance();
        if (mc.screen != null || !miraCorrente()) return;
        com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.fonte.Prisao.Pedido());
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    /** Menor distância entre o raio (olho, dir, alcance) e o segmento a–b. */
    static double distancia(Vec3 o, Vec3 d, double alcance, Vec3 a, Vec3 b) {
        double melhor = Double.MAX_VALUE;
        for (int k = 0; k <= 40; k++) {
            Vec3 q = a.add(b.subtract(a).scale(k / 40.0));
            double t = q.subtract(o).dot(d);
            if (t < 0 || t > alcance) continue;
            melhor = Math.min(melhor, q.distanceTo(o.add(d.scale(t))));
        }
        return melhor;
    }

    private PrisaoCliente() {}
}
