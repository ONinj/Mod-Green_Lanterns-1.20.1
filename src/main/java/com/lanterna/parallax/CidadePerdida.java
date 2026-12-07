package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.fonte.FonteDados;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.necron.Cenas;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.1: saga do Parallax, linha do herói, Capítulo 2: A Cidade Perdida (Porto Celeste, a cidade de Dario Vale).
 *
 *  parallax_4  Um Chamado da Terra    ir a Porto Celeste; o Dario recebe o jogador na praça
 *  parallax_5  A Tempestade do Medo   cena: uma tempestade amarela cai do céu e a cidade é destruída em segundos
 *  parallax_6  Ninguém                procurar sobreviventes nos quatro prédios grandes (o anel lê cada ruína em 4 s)
 *  parallax_7  A Cidade de Luz        ir até o Dario: ele ergue a cidade inteira em construtos; o anel dele pisca amarelo;
 *                                     ele parte para Oa, para exigir dos Guardiões o poder de trazer tudo de volta
 *
 * A cidade é uma só para o mundo inteiro: quem chega depois encontra as ruínas (a cena mostra o que aconteceu) e, depois
 * que o Dario partiu, a cidade de luz sem ele.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CidadePerdida {
    private static final int LEITURA = 80, RAIO_BUSCA = 6;
    /** Quando cada coisa começou para o jogador (ticks do mundo). */
    private static final Map<UUID, Long> INICIO = new HashMap<>();
    private static final Map<UUID, int[]> LEITURAS = new HashMap<>();
    private static final DustParticleOptions CINZA = new DustParticleOptions(new Vector3f(0.75f, 0.75f, 0.8f), 2.2f);

    /** O lugar de busca i (1..4): dentro dos quatro prédios grandes. */
    @Nullable
    public static BlockPos busca(int i) {
        BlockPos c = PortoCeleste.centro;
        if (c == null) return null;
        int[] p = PortoCeleste.PREDIOS[i - 1];
        return new BlockPos(c.getX() + p[0], 0, c.getZ() + p[1]);
    }

    @Nullable
    public static BlockPos praca() {
        BlockPos c = PortoCeleste.centro;
        return c == null ? null : new BlockPos(c.getX(), 0, c.getZ());
    }

    private static double dist(ServerPlayer p, BlockPos b) { return Math.hypot(p.getX() - b.getX() - 0.5, p.getZ() - b.getZ() - 0.5); }

    private static long agora(ServerPlayer p) { return p.server.overworld().getGameTime(); }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        // quem terminou o Capítulo 1 antes de o 2 existir (1.2.0) recebe o começo dele
        if (p.tickCount % 100 == 60 && d.isDone("parallax_3") && !d.isActive("parallax_4") && !d.isDone("parallax_4")) MissionManager.start(p, "parallax_4");
        boolean ativo = d.isActive("parallax_4") || d.isActive("parallax_5") || d.isActive("parallax_6") || d.isActive("parallax_7");
        if (!ativo) return;
        if (p.tickCount % 40 == 0) PortoCeleste.garantir(p.server);
        if (p.level().dimension() != Level.OVERWORLD || PortoCeleste.centro == null) return;
        if (d.isActive("parallax_4")) chegada(p);
        else if (d.isActive("parallax_5")) tempestade(p);
        else if (d.isActive("parallax_6")) buscar(p);
        else if (d.isActive("parallax_7")) cidadeDeLuz(p);
    }

    // ===================== Um Chamado da Terra =====================

    private static void chegada(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:porto") >= 1 || !PortoCeleste.estado(p.server, PortoCeleste.CONSTRUIDA)) return;
        BlockPos c = PortoCeleste.centro;
        if (dist(p, c) > 45) { INICIO.remove(p.getUUID()); return; }
        if (!PortoCeleste.estado(p.server, PortoCeleste.DESTRUIDA) && PortoCeleste.dario(p.serverLevel()) == null && PortoCeleste.darioCarregando(p.serverLevel())) return;
        boolean comDario = !PortoCeleste.estado(p.server, PortoCeleste.DESTRUIDA) && PortoCeleste.dario(p.serverLevel()) != null;
        if (!comDario) { FonteDados.chamado(p, "parallax:porto", 1); MissionManager.evaluate(p, MissionManager.data(p)); return; }
        long t0 = INICIO.computeIfAbsent(p.getUUID(), k -> agora(p));
        long t = agora(p) - t0;
        // o Dario fala, uma frase a cada 3 segundos
        for (int i = 0; i < 3; i++) if (t == 10 + i * 60L) fala(p, "parallax.lanterna.dario_oi_" + (i + 1));
        if (t >= 200) {
            INICIO.remove(p.getUUID());
            FonteDados.chamado(p, "parallax:porto", 1);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    static void fala(ServerPlayer p, String chave) {
        p.sendSystemMessage(Component.literal("Dario Vale: ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                .append(Component.translatable(chave).withStyle(s -> s.withBold(false).withColor(0xB8F5C0))));
        p.playNotifySound(SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5f, 0.8f);
    }

    // ===================== A Tempestade do Medo =====================

    private static void tempestade(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:ataque") >= 1) return;
        BlockPos c = PortoCeleste.centro;
        Long t0 = INICIO.get(p.getUUID());
        if (t0 == null) {
            if (dist(p, c) > 100 || Cenas.emCena(p)) return;
            INICIO.put(p.getUUID(), agora(p));
            Cenas.mostrar(p, "porto_ataque", Vec3.atBottomCenterOf(c), Vec3.atBottomCenterOf(c.offset(PortoCeleste.FX, 0, PortoCeleste.FZ)));
            return;
        }
        long t = agora(p) - t0;
        if (t == 90) PortoCeleste.destruir(p.server);
        if (t >= Cenas.duracao("porto_ataque")) {
            INICIO.remove(p.getUUID());
            FonteDados.chamado(p, "parallax:ataque", 1);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.depois_ataque").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    // ===================== Ninguém =====================

    private static void buscar(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        int[] lido = LEITURAS.computeIfAbsent(p.getUUID(), k -> new int[5]);
        for (int i = 1; i <= 4; i++) {
            if (FonteDados.chamado(p, "parallax:busca_" + i) >= 1) continue;
            BlockPos b = busca(i);
            if (b == null) return;
            double d = dist(p, b);
            if (p.tickCount % 15 == 0 && d < 300) {
                int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ());
                for (int k = 0; k < 12; k++) l.sendParticles(p, CINZA, true, b.getX() + 0.5, y + 1 + k * 2, b.getZ() + 0.5, 1, 0.1, 0.3, 0.1, 0);
            }
            if (d < RAIO_BUSCA) {
                lido[i]++;
                if (lido[i] % 10 == 0) p.displayClientMessage(Component.translatable("parallax.lanterna.procurando", lido[i] * 100 / LEITURA).withStyle(ChatFormatting.GRAY), true);
                if (lido[i] >= LEITURA) {
                    FonteDados.chamado(p, "parallax:busca_" + i, 1);
                    p.sendSystemMessage(Component.translatable("parallax.lanterna.busca_" + i).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    if (i == 4) fala(p, "parallax.lanterna.dario_ninguem");
                    l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
                    MissionManager.evaluate(p, MissionManager.data(p));
                }
            } else lido[i] = Math.max(0, lido[i] - 1);
            return;   // um lugar por vez
        }
    }

    // ===================== A Cidade de Luz =====================

    private static void cidadeDeLuz(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:luz") >= 1) return;
        BlockPos c = PortoCeleste.centro;
        Long t0 = INICIO.get(p.getUUID());
        if (t0 == null) {
            if (dist(p, c) > 14 || Cenas.emCena(p)) return;
            INICIO.put(p.getUUID(), agora(p));
            var dario = PortoCeleste.dario(p.serverLevel());
            Vec3 dv = dario != null ? dario.position() : Vec3.atBottomCenterOf(c.offset(0, 0, 4));
            Cenas.mostrar(p, "porto_luz", dv, Vec3.atBottomCenterOf(c));
            return;
        }
        long t = agora(p) - t0;
        if (t == 80) PortoCeleste.erguer(p.server);
        if (t >= Cenas.duracao("porto_luz")) {
            INICIO.remove(p.getUUID());
            FonteDados.chamado(p, "parallax:luz", 1);
            PortoCeleste.partir(p.serverLevel());
            fim(p);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    private static void fim(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 25));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("parallax.lanterna.cap2_titulo").withStyle(ChatFormatting.GREEN)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("parallax.lanterna.cap2_sub").withStyle(ChatFormatting.YELLOW)));
        p.sendSystemMessage(Component.translatable("parallax.lanterna.cap2_fim").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
    }

    /** Teste: zera o capítulo do jogador. */
    public static void zerar(ServerPlayer p) {
        INICIO.remove(p.getUUID());
        LEITURAS.remove(p.getUUID());
        for (String k : new String[]{"parallax:porto", "parallax:ataque", "parallax:busca_1", "parallax:busca_2", "parallax:busca_3", "parallax:busca_4", "parallax:luz"})
            FonteDados.chamado(p, k, 0);
    }

    private CidadePerdida() {}
}
