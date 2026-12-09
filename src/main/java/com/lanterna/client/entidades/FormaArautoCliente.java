package com.lanterna.client.entidades;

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
        return base.add(0, 2.0 * tam, 0).add(olhar.scale(1.2 * tam));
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
    private static float suave(int id) {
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
        var meio = new net.minecraft.world.phys.Vec3(net.minecraft.util.Mth.lerp(pt, e.xo, e.getX()),
                net.minecraft.util.Mth.lerp(pt, e.yo, e.getY()) + 1.5 * tam, net.minecraft.util.Mth.lerp(pt, e.zo, e.getZ()));
        // a câmera se afasta um pouco menos do que a forma cresce: dá para sentir que ela ficou grande (ou pequena)
        double dist = Math.max(1.4, 4.6 * Math.pow(tam, 0.8)) * (com.lanterna.client.camera.CameraLanterna.distanciaBase / 3.2);
        var tras = new net.minecraft.world.phys.Vec3(-frente.x(), -frente.y(), -frente.z());
        return com.lanterna.client.camera.CameraLanterna.colisao(level, e, meio, meio.add(tras.scale(dist)));
    }

    @SubscribeEvent
    public static void corpo(RenderPlayerEvent.Pre e) {
        Tropa t = FORMAS.get(e.getEntity().getId());
        if (t == null) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float agora = mc.level.getGameTime() + e.getPartialTick();
        var ent = e.getEntity();
        Animador an = ANIM.computeIfAbsent(ent.getId(), k -> new Animador());
        // o golpe do jogador vira o bote da criatura
        if (ent.swingTime == 1 && !an.agindo(agora)) an.agir(Animador.ATACAR, agora);
        // andando/voando rápido ela nada mais rápido e se inclina para a frente
        double vel = ent.position().subtract(ent.xo, ent.yo, ent.zo).length() * 20;
        an.nado += ((float) Math.min(1, vel / 10) - an.nado) * 0.08f;
        float tempo = agora;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        float yaw = net.minecraft.util.Mth.rotLerp(e.getPartialTick(), e.getEntity().yBodyRotO, e.getEntity().yBodyRot);
        float tam = suave(ent.getId());
        ps.translate(0, (1.4 + Math.sin(tempo * 0.08) * 0.1) * tam, 0);
        // a frente da forma é -z; o jogador olha para (-sen yaw, cos yaw)
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ps.scale(escala * tam, escala * tam, escala * tam);
        if (VERDADEIRA.contains(ent.getId())) {
            // a forma verdadeira: a entidade de carne, com a energia em volta
            var mc2 = Minecraft.getInstance();
            int luz = net.minecraft.client.renderer.LightTexture.pack(Math.max(10, mc2.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, ent.blockPosition())), 15);
            Pele3D.desenhar(t, ps, e.getMultiBufferSource(), an, agora, luz);
            ps.scale(1.06f, 1.06f, 1.06f);
        }
        CriaturasLuz.desenharLuz(t, ps, e.getMultiBufferSource(), an, agora);
        ps.popPose();
    }

    @SubscribeEvent
    public static void saiu(ClientPlayerNetworkEvent.LoggingOut e) { FORMAS.clear(); ANIM.clear(); TAMANHO.clear(); SUAVE.clear(); VERDADEIRA.clear(); ArautoHud.limpar();
        com.lanterna.arauto.CorpoDaForma.CLIENTE.clear(); com.lanterna.arauto.CorpoDaForma.ESCONDIDO_CLIENTE.clear(); }

    private FormaArautoCliente() {}
}
