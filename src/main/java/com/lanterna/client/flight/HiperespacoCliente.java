package com.lanterna.client.flight;

import com.lanterna.LanternaMod;
import com.lanterna.client.ClientRingData;
import com.lanterna.client.construct.EnergyShapes;
import com.lanterna.client.hud.Hud;
import com.lanterna.client.render.LanternaRenderTypes;
import com.lanterna.network.ModNetwork;
import com.lanterna.space.Hiperespaco;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * 0.61.7: o hiperespaço visto de dentro (1.0.3: um túnel de verdade no mundo, um buraco de minhoca em volta do jogador) e de fora
 * (o rastro de luz gigante, de ponta a ponta). Quem controla a entrada é o ClientFlight (Ctrl+W no máximo, no espaço);
 * a saída é soltar o W.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HiperespacoCliente {
    public static boolean ativo;
    private static double limiteAtual;
    private static long desde;
    private static double vel;
    private static String preso;
    private static int pedidoSair;
    /** A direção do salto (o eixo do túnel). */
    private static Vec3 eixo = new Vec3(0, 0, 1);
    /** 1.0.3: no salto de nave, o id da nave (-1 = salto do anel). */
    private static int naveId = -1;
    /** Onde o salto começou (o corpo fica guardado ali) e até quando o túnel continua aberto depois do fim do salto da nave. */
    private static Vec3 partida = Vec3.ZERO;
    private static long fechandoAte = -1;
    private static int pedidoSairNave;
    /** 1.3.1: voando junto no hiperespaço de outro jogador (S sai). */
    public static boolean carona;
    /** 1.3.1: quem este jogador segue pelo mapa ("" = ninguém). */
    public static String seguindo = "";

    /** Rumo do túnel (graus, como o yaw do Minecraft). */
    public static float yawEixo() { return (float) Math.toDegrees(Math.atan2(-eixo.x, eixo.z)); }
    /** Inclinação do túnel (graus, como o pitch do Minecraft). */
    public static float pitchEixo() { return (float) -Math.toDegrees(Math.asin(Mth.clamp(eixo.y, -1, 1))); }
    /** No túnel do anel (o corpo voa deitado, apontado para o fim do túnel). */
    public static boolean noTunelDoAnel() { return ativo && naveId < 0; }
    /** Para o teste automático. */
    public static double ultimaDistancia;
    /** A distância percorrida até agora (para o teste). */
    public static double distanciaAgora() { var mc = Minecraft.getInstance(); return mc.level == null ? 0 : vel * (mc.level.getGameTime() - desde); }

    // ===================== entrada e saída =====================

    /** Chamado pelo ClientFlight quando a carga da hiperpropulsão completa no espaço. */
    static void entrar(Vec3 dir, double velocidade, double limite) {
        if (ativo) return;
        limiteAtual = limite;
        ativo = true;
        naveId = -1;
        carona = false;
        eixo = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        // olhando para o fim do túnel
        var mc0 = Minecraft.getInstance();
        if (mc0.player != null) {
            mc0.player.setYRot(yawEixo());
            mc0.player.setXRot(pitchEixo());
        }
        vel = velocidade;
        preso = null;
        pedidoSair = 0;
        var mc = Minecraft.getInstance();
        desde = mc.level == null ? 0 : mc.level.getGameTime();
        ModNetwork.sendToServer(new Hiperespaco.Pedido(true, dir.x, dir.y, dir.z, velocidade, limite));
        HyperEffects.flash(1f);
        if (mc.player != null) mc.player.playSound(SoundEvents.BEACON_POWER_SELECT, 1f, 0.5f);
    }

    /** 1.0.3: a nave em que você está saltou (quem começou foi o servidor, pelo mapa do piloto). */
    public static void entrarNave(Hiperespaco.Inicio m) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        eixo = new Vec3(m.dx(), m.dy(), m.dz()).normalize();
        vel = m.vel();
        limiteAtual = m.limite();
        // 1.3.1: nave = -2 é voar junto no hiperespaço de outro jogador (túnel do anel)
        carona = m.nave() == -2;
        naveId = carona ? -1 : m.nave();
        if (carona && mc.player != null) { mc.player.setYRot(yawEixo()); mc.player.setXRot(pitchEixo()); }
        fechandoAte = -1;
        partida = mc.player != null ? mc.player.position() : Vec3.ZERO;
        preso = null;
        pedidoSair = 0;
        desde = mc.level.getGameTime();
        ativo = true;
        com.lanterna.naves.NaveEntity.RUMO_SALTO = n -> ativo && n.getId() == naveId ? yawEixo() : null;
        HyperEffects.flash(1f);
        if (mc.player != null) mc.player.playSound(SoundEvents.BEACON_POWER_SELECT, 1f, 0.4f);
    }

    /** A cada tick do voo enquanto está no hiperespaço: quer continuar (segurando W)? */
    static void tick(boolean querContinuar) {
        if (!ativo) return;
        if (naveId >= 0) return;   // na nave quem decide é o piloto automático da nave
        if (carona) querContinuar = !Minecraft.getInstance().options.keyDown.isDown();
        if (!querContinuar && --pedidoSair <= 0) {
            ModNetwork.sendToServer(new Hiperespaco.Pedido(false, 0, 0, 0, 0, 0));
            pedidoSair = 20;
        }
    }

    /** O servidor deixa o corpo (e a nave) invisível para os outros, que só veem o rastro; você continua se vendo no F5. */
    @SubscribeEvent
    public static void visivel(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { fechandoAte = -1; return; }
        if (fechandoAte >= 0 && (mc.level.getGameTime() > fechandoAte || mc.player.position().distanceToSqr(partida) > 300 * 300)) fechandoAte = -1;
        if (!ativo) return;
        // 1.3.1: o túnel do anel só existe no espaço: trocou de mundo (Porta Estelar, morte...) fecha na hora
        if (naveId < 0 && !mc.level.dimension().equals(com.lanterna.space.SpaceBodies.SPACE)) { resetar(); return; }
        // na nave: o piloto aperta S para sair do hiperespaço (a nave inteira sai, no espaço vazio)
        if (naveId >= 0 && mc.screen == null && mc.options.keyDown.isDown() && mc.player.getVehicle() instanceof com.lanterna.naves.NaveEntity n
                && n.getControllingPassenger() == mc.player && --pedidoSairNave <= 0) {
            ModNetwork.sendToServer(new Hiperespaco.Pedido(false, 0, 0, 0, 0, 0));
            pedidoSairNave = 20;
        }
        if (mc.player.isInvisible()) mc.player.setInvisible(false);
        var v = mc.player.getVehicle();
        if (v != null) {
            if (v.isInvisible()) v.setInvisible(false);
            for (var q : v.getPassengers()) if (q.isInvisible()) q.setInvisible(false);
        }
    }

    /** No túnel do anel, o corpo aponta sempre para o fim do túnel (o jogo tenta virar o corpo para onde a cabeça olha). */
    @SubscribeEvent
    public static void corpo(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
        if (!noTunelDoAnel() || e.getEntity() != Minecraft.getInstance().player) return;
        e.getEntity().yBodyRot = yawEixo();
        e.getEntity().yBodyRotO = yawEixo();
    }

    /** 1.3.1: fecha o túnel na hora e desliga o piloto automático (o servidor encerrou o salto, ou trocou de mundo). */
    public static void resetar() {
        boolean estava = ativo;
        JuntosNoTunel.limpar();
        ativo = false;
        carona = false;
        naveId = -1;
        fechandoAte = -1;
        preso = null;
        ClientFlight.saiuDoHiperespaco();
        Autopilot.stop(null);
        if (estava) HyperEffects.flash(0.6f);
    }

    public static void estado(Hiperespaco.Estado m) {
        var mc = Minecraft.getInstance();
        if (!m.ativo() && "!reset".equals(m.preso())) { resetar(); return; }
        if (m.ativo()) {
            preso = m.preso();
            if (preso != null && mc.player != null)
                mc.player.displayClientMessage(Component.translatable("hiper.lanterna.preso"), true);
            return;
        }
        if (ativo) {
            JuntosNoTunel.limpar();
            ativo = false;
            carona = false;
            // 1.0.3: na nave, o túnel fica aberto até a nave aparecer no destino (sem ver o ponto de partida no meio)
            if (naveId >= 0 && mc.level != null) fechandoAte = mc.level.getGameTime() + 60;
            naveId = -1;
            ultimaDistancia = m.dist();
            HyperEffects.flash(0.8f);
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.BEACON_DEACTIVATE, 1f, 1.3f);
                ClientFlight.saiuDoHiperespaco();
            }
        }
    }

    // ===================== o rastro (visto de fora) =====================

    private record RastroInfo(Vec3 inicio, Vec3 dir, double vel, long t0, int cor, double fim, long fimEm) {}
    private static final Map<Integer, RastroInfo> RASTROS = new HashMap<>();

    public static void rastro(Hiperespaco.Rastro m) {
        var mc = Minecraft.getInstance();
        long agora = mc.level == null ? 0 : mc.level.getGameTime();
        RASTROS.put(m.jogador(), new RastroInfo(m.inicio(), m.dir(), m.vel(), m.t0(), m.cor(), m.fim(), m.fim() < 0 ? -1 : agora));
    }

    @SubscribeEvent
    public static void desenharRastros(RenderLevelStageEvent e) {
        if (RASTROS.isEmpty() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().equals(com.lanterna.space.SpaceBodies.SPACE)) { RASTROS.clear(); return; }
        long agora = mc.level.getGameTime();
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        var pose = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(LanternaRenderTypes.BRILHO);
        RASTROS.values().removeIf(r -> r.fimEm >= 0 && agora - r.fimEm > 160);
        for (var en : RASTROS.entrySet()) {
            RastroInfo r = en.getValue();
            if (ativo && mc.player != null && (en.getKey() == mc.player.getId() || r.inicio.distanceToSqr(mc.player.position()) < 64 * 64)) continue;   // quem está no salto vê o túnel
            double comp = r.fim >= 0 ? r.fim : r.vel * (agora + pt - r.t0);
            float some = r.fimEm < 0 ? 1f : 1f - Mth.clamp((agora + pt - r.fimEm) / 160f, 0, 1);
            // 1.9.8: quem saltou transformado deixa um rastro do tamanho da criatura, saindo do peito dela
            float fs = com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(en.getKey());
            if (fs > 0) continue;   // 2.1.1: transformado, sem rastro no hiperespaço
            float kr = fs > 0 ? Math.min(40f, Math.max(1f, com.lanterna.arauto.CorpoDaForma.LARGURA * fs * 0.75f)) : 1f;
            double alt = fs > 0 ? com.lanterna.arauto.CorpoDaForma.centro(fs) : 0.9;
            Vec3 a = r.inicio.add(0, alt, 0).subtract(cam), b = r.inicio.add(0, alt, 0).add(r.dir.scale(comp)).subtract(cam);
            float pulso = 0.85f + 0.15f * Mth.sin((agora + pt) * 0.5f);
            // núcleo claro, luz da Tropa em volta e um halo largo
            EnergyShapes.tube(pose, vc, a, b, 0.5f * kr, 0.5f * kr, EnergyShapes.clarear(r.cor, 0.7f), 0.9f * some * pulso, 6);
            EnergyShapes.tube(pose, vc, a, b, 1.6f * kr, 1.6f * kr, r.cor, 0.45f * some, 8);
            EnergyShapes.tube(pose, vc, a, b, 4.5f * kr, 4.5f * kr, r.cor, 0.14f * some, 8);
        }
        buf.endBatch(LanternaRenderTypes.BRILHO);
    }

    // ===================== o túnel (de verdade, no mundo) =====================

    /**
     * 1.0.3: o túnel é físico: um buraco de minhoca em volta do jogador, no mundo, alinhado com a direção do salto.
     * Em primeira pessoa você está dentro dele; no F5 dá para ver o próprio personagem voando dentro do túnel.
     * Só quem está no salto vê o túnel; os outros veem o rastro gigante.
     */
    private static final int RISCOS = 220;
    private static final float[] ANG = new float[RISCOS], FASE = new float[RISCOS], CORK = new float[RISCOS], COMP = new float[RISCOS];
    static {
        var r = new java.util.Random(42);
        for (int i = 0; i < RISCOS; i++) { ANG[i] = r.nextFloat() * Mth.TWO_PI; FASE[i] = r.nextFloat(); CORK[i] = r.nextFloat(); COMP[i] = 5 + r.nextFloat() * 12; }
    }
    /** As estrelas do hiperespaço: ângulo, raio (fração), fase, velocidade, cor (branco/azulado) e se é pontinho. */
    private static final int ESTRELAS = 700;
    private static final float[] EA = new float[ESTRELAS], ER = new float[ESTRELAS], EF = new float[ESTRELAS], EV = new float[ESTRELAS], EC = new float[ESTRELAS];
    private static final boolean[] EP = new boolean[ESTRELAS];
    static {
        var r = new java.util.Random(7);
        for (int i = 0; i < ESTRELAS; i++) {
            EA[i] = r.nextFloat() * Mth.TWO_PI; ER[i] = 0.25f + 0.7f * (float) Math.sqrt(r.nextFloat()); EF[i] = r.nextFloat();
            EV[i] = 1.4f + r.nextFloat() * 1.2f; EC[i] = 0.75f + 0.25f * r.nextFloat(); EP[i] = r.nextFloat() < 0.4f;
        }
    }

    /** Raio do túnel, quanto ele vai para trás e para a frente (blocos), e a velocidade com que as paredes passam. */
    private static final float RAIO = 10f, ATRAS = 120f, FRENTE = 260f, PASSA = 4.5f;

    @SubscribeEvent
    public static void tunel(RenderLevelStageEvent e) {
        // logo depois do céu: assim a nave, o vidro da cabine e o próprio jogador ficam por cima do túnel
        if (!(ativo || fechandoAte >= 0) || e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = e.getPartialTick();
        float t = mc.level.getGameTime() - desde + pt;
        float entrada = Mth.clamp(t / 14f, 0, 1);
        float raioBase = RAIO;
        if (mc.player != null && mc.player.getVehicle() instanceof com.lanterna.naves.NaveEntity nv) raioBase = Math.max(RAIO, (float) nv.alcance() + 16f);
        // 1.9.8: transformado, o túnel abre largo o bastante para a criatura inteira caber dentro
        float fsr = com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(mc.player == null ? -1 : mc.player.getId());
        if (fsr > 0) raioBase = Math.max(raioBase, Math.min(160f, com.lanterna.arauto.CorpoDaForma.ALTURA * fsr * 1.6f + 8f));
        float raio = Mth.lerp(entrada * entrada * (3 - 2 * entrada), Math.max(40f, raioBase * 2.5f), raioBase);
        int cor = ClientRingData.hasRing ? ClientRingData.color : 0x80C0FF;
        if (fsr > 0) cor = com.lanterna.client.entidades.FormaArautoCliente.corForma(mc.player.getId());
        float cr = ((cor >> 16) & 255) / 255f, cg = ((cor >> 8) & 255) / 255f, cb = (cor & 255) / 255f;
        Vec3 cam = e.getCamera().getPosition();
        var p = mc.player;
        float fsp = com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(p.getId());
        Vec3 c = new Vec3(Mth.lerp(pt, p.xo, p.getX()), Mth.lerp(pt, p.yo, p.getY()) + (fsp > 0 ? com.lanterna.arauto.CorpoDaForma.centro(fsp) : 0.9), Mth.lerp(pt, p.zo, p.getZ())).subtract(cam);
        Vec3 D = eixo;
        Vec3 ref = Math.abs(D.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 S = D.cross(ref).normalize(), U = S.cross(D).normalize();
        Matrix4f m = e.getPoseStack().last().pose();
        var buf = mc.renderBuffers().bufferSource();
        // 1) a parede: preta e fechada nas duas pontas (o espaço lá fora some de verdade), com um brilho da Tropa bem fraco
        var vc = buf.getBuffer(LanternaRenderTypes.TUNEL);
        int N = 40;
        float passo = 12f;
        for (float z = -ATRAS; z < FRENTE; z += passo) {
            float z1 = Math.min(FRENTE, z + passo);
            for (int k = 0; k < N; k++) {
                float a0 = k * Mth.TWO_PI / N, a1 = (k + 1) * Mth.TWO_PI / N;
                float br = (0.018f + 0.014f * Mth.sin(a0 * 3 + t * 0.07f + z * 0.03f)) * entrada;
                tp(vc, m, c, D, S, U, raio, a0, z, cr * br, cg * br, cb * br + 0.006f);
                tp(vc, m, c, D, S, U, raio, a1, z, cr * br, cg * br, cb * br + 0.006f);
                tp(vc, m, c, D, S, U, raio, a1, z1, cr * br, cg * br, cb * br + 0.006f);
                tp(vc, m, c, D, S, U, raio, a0, z1, cr * br, cg * br, cb * br + 0.006f);
            }
        }
        // as tampas: atrás e lá no fundo (a luz do fim fica na frente da tampa)
        for (float zt : new float[]{-ATRAS, FRENTE}) for (int k = 0; k < N; k++) {
            float a0 = k * Mth.TWO_PI / N, a1 = (k + 1) * Mth.TWO_PI / N;
            tp(vc, m, c, D, S, U, 0, a0, zt, 0, 0, 0.004f);
            tp(vc, m, c, D, S, U, 0, a1, zt, 0, 0, 0.004f);
            tp(vc, m, c, D, S, U, raio, a1, zt, 0, 0, 0.004f);
            tp(vc, m, c, D, S, U, raio, a0, zt, 0, 0, 0.004f);
        }
        buf.endBatch(LanternaRenderTypes.TUNEL);
        var gl = buf.getBuffer(LanternaRenderTypes.GLOW);
        // 2) a luz no fim do túnel
        float zf = FRENTE - 4;
        for (int k = 0; k < N; k++) {
            float a0 = k * Mth.TWO_PI / N, a1 = (k + 1) * Mth.TWO_PI / N;
            pv(gl, m, c, D, S, U, 0, a0, zf, 0.95f, 0.97f, 1f, entrada);
            pv(gl, m, c, D, S, U, 0, a1, zf, 0.95f, 0.97f, 1f, entrada);
            pv(gl, m, c, D, S, U, raio * 0.9f, a1, zf, cr, cg, cb, 0);
            pv(gl, m, c, D, S, U, raio * 0.9f, a0, zf, cr, cg, cb, 0);
        }
        // 2b) as estrelas do hiperespaço (como nos filmes): riscos brancos finos e pontinhos passando por todo lado,
        // esticando quanto mais perto de você
        float L = FRENTE + ATRAS;
        for (int i = 0; i < ESTRELAS; i++) {
            float z = FRENTE - ((t * PASSA * EV[i] + EF[i] * L) % L);
            float perto = 1f - Mth.clamp(Math.abs(z) / 120f, 0, 1);
            float comp = (EP[i] ? 0.25f : 1.2f + 9f * perto * perto) * (0.3f + 0.7f * entrada);
            float rr = raio * ER[i];
            float br = Mth.clamp(1.15f - Math.max(0, z) / FRENTE, 0, 1) * entrada * (EP[i] ? 0.8f : 1f);
            float lw = (EP[i] ? 0.012f : 0.006f) / Math.max(0.3f, ER[i]);
            br *= Mth.clamp((Math.abs(z) - 2f) / 10f, 0.2f, 1f);
            float w = EC[i];
            pv(gl, m, c, D, S, U, rr, EA[i] - lw, z, w, w, 1f, 0);
            pv(gl, m, c, D, S, U, rr, EA[i] + lw, z, w, w, 1f, 0);
            pv(gl, m, c, D, S, U, rr, EA[i] + lw, z + comp, w, w, 1f, br);
            pv(gl, m, c, D, S, U, rr, EA[i] - lw, z + comp, w, w, 1f, br);
        }
        // 3) os riscos de luz correndo pelas paredes, em espiral (o redemoinho do buraco de minhoca)
        float giro = t * 0.035f;
        for (int i = 0; i < RISCOS; i++) {
            float z = FRENTE - ((t * PASSA + FASE[i] * L) % L);
            float z1 = z + COMP[i] * (0.5f + 1.5f * entrada);
            float a = ANG[i] + giro + z * 0.012f, a1 = ANG[i] + giro + z1 * 0.012f;
            float rr = raio * (0.97f - 0.04f * CORK[i]);
            float br = Mth.clamp(1.1f - Math.max(0, z) / FRENTE, 0, 1) * entrada
                    * Mth.clamp((Math.abs(z) - 3f) / 12f, 0.15f, 1f);   // perto de você ficam mais fracos (não tapam a vista)
            float sr = CORK[i] < 0.45f ? cr : 0.85f, sg = CORK[i] < 0.45f ? cg : 0.9f, sb = CORK[i] < 0.45f ? cb : 1f;
            float lw = 0.012f + 0.012f * CORK[i];
            pv(gl, m, c, D, S, U, rr, a - lw, z, sr, sg, sb, 0);
            pv(gl, m, c, D, S, U, rr, a + lw, z, sr, sg, sb, 0);
            pv(gl, m, c, D, S, U, rr, a1 + lw, z1, sr, sg, sb, br);
            pv(gl, m, c, D, S, U, rr, a1 - lw, z1, sr, sg, sb, br);
        }
        // 4) anéis de luz da Tropa passando (dão a noção da velocidade)
        for (int k = 0; k < 10; k++) {
            float z = FRENTE - ((t * PASSA + k * L / 10f) % L);
            float al = 0.35f * entrada * Mth.clamp(1.1f - Math.max(0, z) / FRENTE, 0, 1);
            for (int s2 = 0; s2 < N; s2++) {
                float a0 = s2 * Mth.TWO_PI / N, a1 = (s2 + 1) * Mth.TWO_PI / N;
                pv(gl, m, c, D, S, U, raio * 0.99f, a0, z - 0.8f, cr, cg, cb, 0);
                pv(gl, m, c, D, S, U, raio * 0.99f, a1, z - 0.8f, cr, cg, cb, 0);
                pv(gl, m, c, D, S, U, raio * 0.99f, a1, z, cr, cg, cb, al);
                pv(gl, m, c, D, S, U, raio * 0.99f, a0, z, cr, cg, cb, al);
                pv(gl, m, c, D, S, U, raio * 0.99f, a0, z, cr, cg, cb, al);
                pv(gl, m, c, D, S, U, raio * 0.99f, a1, z, cr, cg, cb, al);
                pv(gl, m, c, D, S, U, raio * 0.99f, a1, z + 0.8f, cr, cg, cb, 0);
                pv(gl, m, c, D, S, U, raio * 0.99f, a0, z + 0.8f, cr, cg, cb, 0);
            }
        }
        buf.endBatch(LanternaRenderTypes.GLOW);
    }

    /** Um ponto da parede opaca (sem transparência). */
    private static void tp(com.mojang.blaze3d.vertex.VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 D, Vec3 S, Vec3 U, float r, float a, float z,
                           float cr, float cg, float cb) {
        pv(vc, m, c, D, S, U, r, a, z, cr, cg, cb, 1f);
    }

    /** Um ponto na parede do túnel: raio r, ângulo a, z ao longo do eixo (relativo ao jogador). */
    private static void pv(com.mojang.blaze3d.vertex.VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 D, Vec3 S, Vec3 U, float r, float a, float z,
                           float cr, float cg, float cb, float al) {
        float ca = Mth.cos(a) * r, sa = Mth.sin(a) * r;
        vc.vertex(m, (float) (c.x + D.x * z + S.x * ca + U.x * sa), (float) (c.y + D.y * z + S.y * ca + U.y * sa), (float) (c.z + D.z * z + S.z * ca + U.z * sa))
                .color(cr, cg, cb, al).endVertex();
    }

    /** O painel do salto: distância e como sair. */
    @SubscribeEvent
    public static void painel(RenderGuiEvent.Post e) {
        if (!ativo) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float t = mc.level.getGameTime() - desde + e.getPartialTick();
        // o painel: distância e como sair
        double dist = vel * t;
        if (limiteAtual > 0) dist = Math.min(dist, limiteAtual);
        Component l1 = Component.translatable("hiper.lanterna.hud", String.format("%,d", (long) dist), String.format("%,d", (long) (vel * 20)));
        Component l2 = Component.translatable(preso != null ? "hiper.lanterna.preso" : carona ? "hiper.lanterna.como_carona" : "hiper.lanterna.como_piloto");
        Hud.textCenter(g, Hud.bold(l1), w / 2, h - 46, 0xFFFFFFFF);
        Hud.textCenter(g, Hud.body(l2), w / 2, h - 34, preso != null ? 0xFFFFB060 : 0xFFB8C8D8);
    }

    private HiperespacoCliente() {}
}
