package com.lanterna.client.entidades;

import net.minecraft.world.phys.Vec3;
import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.6.1: o Arauto transformado na entidade. No lugar do corpo do jogador aparece o ser de energia dela (as mesmas
 * formas de luz da vitrine, CriaturasLuz), do tamanho de uma criatura grande, virado para onde o jogador olha.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FormaArautoCliente {
    /** Tamanho da forma (a vitrine usa 0,32; a forma do Arauto fica um pouco menor, uns 3 blocos). */
    public static float escala = 0.2f;
    private static final Map<Integer, Tropa> FORMAS = new HashMap<>();
    /** 1.8.1: o tamanho de cada forma (1 = normal, de 0,25x a 8x). */
    private static final Map<Integer, Float> TAMANHO = new HashMap<>();
    /** 1.6.3: a animação de cada forma (nadar/voar mais rápido quando o jogador anda, rugir, atacar). */
    private static final Map<Integer, Animador> ANIM = new HashMap<>();

    /** 1.9.0: quem está na forma verdadeira (com pele) em vez da forma de energia. */
    private static final java.util.Set<Integer> VERDADEIRA = new java.util.HashSet<>();

    public static boolean verdadeira(int id) { return VERDADEIRA.contains(id); }

    public static void receber(int id, int tropa, float tamanho, boolean verdadeira) {
        com.lanterna.arauto.CorpoDaForma.forma(Minecraft.getInstance().level, id, tropa < 0 ? 0 : tamanho);
        if (tropa < 0) { FORMAS.remove(id); ANIM.remove(id); TAMANHO.remove(id); VERDADEIRA.remove(id); return; }
        TAMANHO.put(id, tamanho);
        if (verdadeira != VERDADEIRA.contains(id)) {
            if (verdadeira) VERDADEIRA.add(id); else VERDADEIRA.remove(id);
            FORMAS.remove(id);   // trocou de forma: nasce rugindo de novo
        }
        boolean ja = FORMAS.get(id) == Tropa.values()[tropa];
        FORMAS.put(id, Tropa.values()[tropa]);
        if (ja) return;   // só mudou o tamanho
        // ao se transformar, a forma nasce rugindo
        var mc = Minecraft.getInstance();
        if (mc.level != null) ANIM.computeIfAbsent(id, k -> new Animador()).agir(Animador.RUGIR, mc.level.getGameTime());
    }

    /** 1.6.3: o servidor mandou a forma do jogador agir (1 = rugir, 2 = atacar). */
    public static void acao(int id, int tipo) {
        if (tipo >= 99) { com.lanterna.client.aura.AuraArautoLayer.receber(id, tipo - 100); return; }   // 2.1.0: aura do Arauto (Alt+G)
        var mc = Minecraft.getInstance();
        if (mc.level == null || !FORMAS.containsKey(id)) return;
        ANIM.computeIfAbsent(id, k -> new Animador()).agir(tipo, mc.level.getGameTime());
    }

    public static boolean transformado(int id) { return FORMAS.containsKey(id); }

    public static float tamanho(int id) { return TAMANHO.getOrDefault(id, 1f); }

    /** 1.9.8: o tamanho mostrado da forma (0 = não está transformado), para os efeitos de voo saírem do corpo da criatura. */
    public static float escalaVisual(int id) { return FORMAS.containsKey(id) ? SUAVE.getOrDefault(id, tamanho(id)) : 0f; }

    /** A cor da criatura em que o jogador está transformado (ou -1). */
    public static int corForma(int id) { Tropa t = FORMAS.get(id); return t == null ? -1 : t.cor; }

    /**
     * 1.9.2: de onde sai o laser do punho quando o jogador está transformado: da boca da criatura (na frente da cabeça,
     * na altura dela e do tamanho dela), e não da mão escondida dentro do corpo. Null = não está transformado.
     */
    @org.jetbrains.annotations.Nullable
    public static net.minecraft.world.phys.Vec3 boca(net.minecraft.world.entity.LivingEntity e, float pt) {
        if (!FORMAS.containsKey(e.getId())) return null;
        float tam = SUAVE.getOrDefault(e.getId(), tamanho(e.getId()));
        var olhar = e.getViewVector(pt);
        var base = e.getPosition(pt);
        return base.add(0, com.lanterna.arauto.CorpoDaForma.centro(tam) + 0.6 * tam, 0).add(olhar.scale(1.2 * tam));
    }

    /** 1.9.2: a criatura dá o bote (ruge e avança a cabeça) quando dispara o laser. */
    public static void bote(int id) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !FORMAS.containsKey(id)) return;
        Animador an = ANIM.computeIfAbsent(id, k -> new Animador());
        if (!an.agindo(mc.level.getGameTime())) an.agir(Animador.RUGIR, mc.level.getGameTime());
    }

    /** O tamanho mostrado (cresce e encolhe aos poucos quando muda). */
    private static final Map<Integer, Float> SUAVE = new HashMap<>();
    static float suave(int id) {
        float alvo = tamanho(id), atual = SUAVE.getOrDefault(id, alvo);
        atual += (alvo - atual) * 0.08f;
        if (Math.abs(alvo - atual) < 0.002f) atual = alvo;
        SUAVE.put(id, atual);
        return atual;
    }

    /**
     * 1.8.1: a câmera em terceira pessoa (F5) acompanha o tamanho da forma: gira em volta do meio do corpo dela e fica
     * mais longe quanto maior ela for (e mais perto quando ela é pequenininha). Null = câmera normal.
     */
    @org.jetbrains.annotations.Nullable
    public static net.minecraft.world.phys.Vec3 camera(net.minecraft.world.level.BlockGetter level, net.minecraft.world.entity.Entity e, boolean detached,
                                                      float pt, org.joml.Vector3f frente) {
        var mc = Minecraft.getInstance();
        if (!detached || e != mc.player || !FORMAS.containsKey(e.getId())) return null;
        float tam = SUAVE.getOrDefault(e.getId(), tamanho(e.getId()));
        boolean cosmica = cosmica(tam);
        var meio = new net.minecraft.world.phys.Vec3(net.minecraft.util.Mth.lerp(pt, e.xo, e.getX()),
                net.minecraft.util.Mth.lerp(pt, e.yo, e.getY()) + com.lanterna.arauto.CorpoDaForma.ALTURA * tam * 0.88, net.minecraft.util.Mth.lerp(pt, e.zo, e.getZ()));
        // a câmera se afasta um pouco menos do que a forma cresce: dá para sentir que ela ficou grande (ou pequena)
        double dist = Math.max(1.4, 4.6 * Math.pow(tam, 0.8)) * (com.lanterna.client.camera.CameraLanterna.distanciaBase / 3.2);
        // 1.9.9: na Forma Cósmica a câmera vai longe o bastante para caber a criatura inteira (do tamanho de planetas)
        if (cosmica) dist = 3.6 * tam * (com.lanterna.client.camera.CameraLanterna.distanciaBase / 3.2);
        var tras = new net.minecraft.world.phys.Vec3(-frente.x(), -frente.y(), -frente.z());
        return com.lanterna.client.camera.CameraLanterna.colisao(level, e, meio, meio.add(tras.scale(dist)));
    }

    /** 1.9.9: a Forma Cósmica: a criatura passa do tamanho que cabe na caixa física (é maior que planetas). */
    public static boolean cosmica(float tam) { return com.lanterna.arauto.CorpoDaForma.ALTURA * tam > 200; }

    @SubscribeEvent
    public static void corpo(RenderPlayerEvent.Pre e) {
        Tropa t = FORMAS.get(e.getEntity().getId());
        if (t == null) return;
        e.setCanceled(true);
        // a criatura cósmica é desenhada à parte (cosmicas), sem o corte de distância das entidades
        if (cosmica(SUAVE.getOrDefault(e.getEntity().getId(), tamanho(e.getEntity().getId())))) return;
        desenhar(e.getEntity(), t, e.getPoseStack(), e.getMultiBufferSource(), e.getPartialTick(), false);
    }

    /** 2.7.2: a criatura de alguém que está longe demais para o jogo carregar (só a posição chega do servidor). */
    private static void desenharSem(int id, Tropa t, float tam, float yaw, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, float agora) {
        Animador an = ANIM.computeIfAbsent(id, k -> new Animador());
        ps.pushPose();
        ps.translate(0, 1.4 * tam, 0);
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ps.scale(escala * tam, escala * tam, escala * tam);
        Pele3D.detalhe = 0.45f;
        Luz3D.detalheLuz = 0.45f;
        boolean verdadeira = VERDADEIRA.contains(id);
        try {
            if (verdadeira) {
                Pele3D.desenhar(t, ps, buf, an, agora, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
                ps.scale(1.06f, 1.06f, 1.06f);
            }
            Luz3D.sobrePele = verdadeira;
            CriaturasLuz.desenharLuz(t, ps, buf, an, agora);
        } finally {
            Luz3D.sobrePele = false;
            Luz3D.detalheLuz = 1f;
            Pele3D.detalhe = 1f;
        }
        ps.popPose();
    }

    /** O corpo da criatura, com a pose já nos pés do jogador. */
    private static void desenhar(net.minecraft.world.entity.player.Player ent, Tropa t, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, float pt, boolean brilhoTodo) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long t0 = MEDIR ? System.nanoTime() : 0;
        desenhar0(ent, t, ps, buf, pt, brilhoTodo, mc);
        if (MEDIR) { MEDIDA_NS += System.nanoTime() - t0; MEDIDA_N++; }
    }

    /** Só no teste automático: quanto tempo leva desenhar as formas. */
    public static final boolean MEDIR = Boolean.getBoolean("lanterna.autotest");
    public static long MEDIDA_NS, MEDIDA_N;

    private static void desenhar0(net.minecraft.world.entity.player.Player ent, Tropa t, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, float pt, boolean brilhoTodo, Minecraft mc) {
        float agora = mc.level.getGameTime() + pt;
        Animador an = ANIM.computeIfAbsent(ent.getId(), k -> new Animador());
        // o golpe do jogador vira o bote da criatura
        if (ent.swingTime == 1 && !an.agindo(agora)) an.agir(Animador.ATACAR, agora);
        // andando/voando rápido ela nada mais rápido e se inclina para a frente
        double vel = ent.position().subtract(ent.xo, ent.yo, ent.zo).length() * 20;
        an.nado += ((float) Math.min(1, vel / 10) - an.nado) * 0.08f;
        float tempo = agora;
        ps.pushPose();
        float yaw = net.minecraft.util.Mth.rotLerp(pt, ent.yBodyRotO, ent.yBodyRot);
        float olhaPlaneta = DevorarCliente.yaw(ent, pt);
        if (!Float.isNaN(olhaPlaneta)) yaw = olhaPlaneta;   // 2.10.0: devorando, a cabeça encara o planeta
        float tam = suave(ent.getId());
        double centro = cosmica(tam) ? com.lanterna.arauto.CorpoDaForma.centro(tam) : 1.4 * tam;
        ps.translate(0, centro + Math.sin(tempo * 0.08) * 0.1 * tam, 0);
        // a frente da forma é -z; o jogador olha para (-sen yaw, cos yaw)
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ps.scale(escala * tam, escala * tam, escala * tam);
        // 2.1.2: o detalhe acompanha o tamanho da criatura na tela (de longe, menos faixas; de perto, tudo)
        float det = 1f;
        var cam = mc.gameRenderer.getMainCamera();
        if (cam != null && mc.getWindow() != null) {
            double dist = Math.max(1, cam.getPosition().distanceTo(ent.getPosition(pt).add(0, centro, 0)));
            double fov = Math.toRadians(mc.options.fov().get());
            double px = com.lanterna.arauto.CorpoDaForma.ALTURA * tam / dist * mc.getWindow().getHeight() / (2 * Math.tan(fov / 2));
            det = (float) net.minecraft.util.Mth.clamp(px / 520.0, 0.4, 1.0);
        }
        Pele3D.detalhe = det;
        Luz3D.detalheLuz = det;
        boolean verdadeira = VERDADEIRA.contains(ent.getId());
        CriaturasLuz.soCabeca = DevorarCliente.soCabeca(ent.getId());
        if (CriaturasLuz.soCabeca) {
            // a cabeça fica no meio da fumaça (o corpo some): desce até onde estava o peito e cresce um pouco
            ps.translate(0, -5.5, 0);
            ps.scale(1.6f, 1.6f, 1.6f);
        }
        if (verdadeira) {
            // a forma verdadeira: a entidade de carne, com a energia em volta
            int luz = brilhoTodo ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT
                    : net.minecraft.client.renderer.LightTexture.pack(Math.max(10, mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, ent.blockPosition())), 15);
            Pele3D.desenhar(t, ps, buf, an, agora, luz);
            ps.scale(1.06f, 1.06f, 1.06f);
        }
        Luz3D.sobrePele = verdadeira;
        try {
            CriaturasLuz.desenharLuz(t, ps, buf, an, agora);
        } finally {
            Luz3D.sobrePele = false;
            CriaturasLuz.soCabeca = false;
            Luz3D.detalheLuz = 1f;
            Pele3D.detalhe = 1f;
        }
        ps.popPose();
    }

    /**
     * 1.9.9: as criaturas cósmicas (maiores que planetas). O jogo corta o que fica longe da câmera, então elas são
     * desenhadas como os planetas do céu: puxadas para perto da câmera e encolhidas na mesma proporção (o tamanho na
     * tela fica igual ao de verdade).
     */
    // ===================== 2.7.2: as formas de longe, no espaço =====================

    private record Pos(Vec3 de, Vec3 para, float yaw, long quando) {}
    private static final Map<Integer, Pos> LONGE = new HashMap<>();
    public static int DEBUG_LONGE;
    public static String debug() { return "formas=" + FORMAS.keySet() + " longe=" + LONGE.keySet() + " desenhou=" + DEBUG_LONGE; }

    /** O servidor manda onde estão os transformados no espaço (de qualquer distância). */
    public static void longe(int[] ids, float[] xyz) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long agora = mc.level.getGameTime();
        java.util.Set<Integer> vistos = new java.util.HashSet<>();
        for (int i = 0; i < ids.length; i++) {
            Vec3 p = new Vec3(xyz[i * 4], xyz[i * 4 + 1], xyz[i * 4 + 2]);
            Pos velho = LONGE.get(ids[i]);
            Vec3 de = velho == null ? p : posLonge(velho, agora);
            LONGE.put(ids[i], new Pos(de, p, xyz[i * 4 + 3], agora));
            vistos.add(ids[i]);
        }
        LONGE.keySet().retainAll(vistos);
    }

    private static Vec3 posLonge(Pos p, float agora) {
        float t = Math.min(1f, (agora - p.quando) / 10f);
        return p.de.lerp(p.para, t);
    }

    /** 2.7.2: as formas de longe no espaço (no mesmo momento das entidades vagando, que aparecem certo). */
    @SubscribeEvent
    public static void deLonge(net.minecraftforge.client.event.RenderLevelStageEvent e) {
        if (e.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || FORMAS.isEmpty() || LONGE.isEmpty()) return;
        var cam = e.getCamera().getPosition();
        float pt = e.getPartialTick();
        var buf = mc.renderBuffers().bufferSource();
        if (mc.level.dimension().equals(com.lanterna.space.SpaceBodies.SPACE)) {
            float agora = mc.level.getGameTime() + pt;
            for (var en : LONGE.entrySet()) {
                int id = en.getKey();
                Tropa t = FORMAS.get(id);
                if (t == null || (mc.player != null && id == mc.player.getId())) continue;
                var ent = mc.level.getEntity(id);
                float tam = SUAVE.getOrDefault(id, tamanho(id));
                boolean cosm = cosmica(tam);
                double centro = cosm ? com.lanterna.arauto.CorpoDaForma.centro(tam) : 1.4 * tam;
                Vec3 pe = ent != null ? ent.getPosition(pt) : posLonge(en.getValue(), agora);
                double raio = 1.6 * tam * escala * 6;
                double dist = pe.add(0, centro, 0).distanceTo(cam);
                float k = Longe.k(dist, raio);
                Longe.brilho(e.getPoseStack().last().pose(), e.getCamera(), pe.add(0, centro, 0).subtract(cam).scale(k), (float) raio * k, t.cor, agora);
                DEBUG_LONGE++;
                if (ent != null || cosm) continue;   // perto ele é desenhado normal (e a cósmica, logo abaixo)
                PoseStack ps = e.getPoseStack();
                ps.pushPose();
                ps.scale(k, k, k);
                ps.translate(pe.x - cam.x, pe.y - cam.y, pe.z - cam.z);
                desenharSem(id, t, tam, en.getValue().yaw, ps, buf, agora);
                ps.popPose();
            }
        }
        float fogIni = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        buf.endBatch();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(fogIni);
    }

    /**
     * 2.9.5: quem chega perto de uma forma cósmica (de outro jogador) ficava dentro do corpo dela. A criatura é empurrada
     * para trás, na linha de visão, até ficar inteira na frente da câmera.
     */
    private static Vec3 afastar(Vec3 pe, float tam, Vec3 cam, boolean propria) {
        if (propria) return pe;
        double alt = com.lanterna.arauto.CorpoDaForma.ALTURA * tam;
        Vec3 meio = pe.add(0, alt * 0.5, 0);
        Vec3 dir = meio.subtract(cam);
        double d = dir.length(), min = alt * 0.9;
        if (d >= min) return pe;
        if (d < 1) dir = new Vec3(0, 0, 1); else dir = dir.scale(1 / d);
        return pe.add(dir.scale(min - d));
    }

    @SubscribeEvent
    public static void cosmicas(net.minecraftforge.client.event.RenderLevelStageEvent e) {
        if (e.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || FORMAS.isEmpty()) return;
        var cam = e.getCamera().getPosition();
        float pt = e.getPartialTick();
        var buf = mc.renderBuffers().bufferSource();
        for (var p : mc.level.players()) {
            Tropa t = FORMAS.get(p.getId());
            if (t == null || !cosmica(SUAVE.getOrDefault(p.getId(), tamanho(p.getId())))) continue;
            if (p == mc.player && !e.getCamera().isDetached()) continue;
            if (PossessaoCliente.escondido(p.getId())) continue;
            float tam = SUAVE.getOrDefault(p.getId(), tamanho(p.getId()));
            var pe = afastar(p.getPosition(pt), tam, cam, p == mc.player);
            double raio = 1.6 * tam;
            double dist = pe.add(0, com.lanterna.arauto.CorpoDaForma.centro(tam), 0).distanceTo(cam);
            float k = (float) Math.min(1.0, 180.0 / (dist + raio));
            PoseStack ps = e.getPoseStack();
            ps.pushPose();
            ps.scale(k, k, k);
            ps.translate(pe.x - cam.x, pe.y - cam.y, pe.z - cam.z);
            desenhar(p, t, ps, buf, pt, true);
            ps.popPose();
        }
        // 2.9.5: a cósmica de quem está longe demais para o jogo carregar também aparece inteira
        if (mc.level.dimension().equals(com.lanterna.space.SpaceBodies.SPACE)) {
            float agora = mc.level.getGameTime() + pt;
            for (var en : LONGE.entrySet()) {
                int id = en.getKey();
                Tropa t = FORMAS.get(id);
                if (t == null || mc.level.getEntity(id) != null || (mc.player != null && id == mc.player.getId())) continue;
                float tam = SUAVE.getOrDefault(id, tamanho(id));
                if (!cosmica(tam)) continue;
                var pe = afastar(posLonge(en.getValue(), agora), tam, cam, false);
                double dist = pe.add(0, com.lanterna.arauto.CorpoDaForma.centro(tam), 0).distanceTo(cam);
                float k = (float) Math.min(1.0, 180.0 / (dist + 1.6 * tam));
                PoseStack ps = e.getPoseStack();
                ps.pushPose();
                ps.scale(k, k, k);
                ps.translate(pe.x - cam.x, pe.y - cam.y, pe.z - cam.z);
                desenharSem(id, t, tam, en.getValue().yaw, ps, buf, agora);
                ps.popPose();
            }
        }
        // 2.7.2: sem a névoa de distância (no espaço ela é preta e apagava as criaturas puxadas de longe)
        float fogIni = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        buf.endBatch();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(fogIni);
    }

    @SubscribeEvent
    public static void saiu(ClientPlayerNetworkEvent.LoggingOut e) { FORMAS.clear(); ANIM.clear(); TAMANHO.clear(); SUAVE.clear(); VERDADEIRA.clear(); ArautoHud.limpar(); com.lanterna.client.aura.AuraArautoLayer.limpar(); DevorarCliente.limpar(); LONGE.clear();
        com.lanterna.arauto.CorpoDaForma.CLIENTE.clear(); com.lanterna.arauto.CorpoDaForma.ESCONDIDO_CLIENTE.clear(); }

    private FormaArautoCliente() {}
}
