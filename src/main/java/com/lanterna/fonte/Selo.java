package com.lanterna.fonte;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * 0.60.8: o selo da prisão. As correntes de cada Fonte têm uma força (0..100%) que enfraquece com o tempo (1% a cada
 * 2 minutos). O portador reforça com o LASER do anel daquela Tropa mirado nas correntes: cada meio segundo de laser
 * nelas dá +1% e, a cada 2%, 1 de Essência da Fonte (só enquanto o selo não estiver cheio).
 *
 * Com DOIS anéis equipados o laser faz o contrário: enfraquece as correntes. O anel avisa três vezes; na quarta, a
 * própria Bateria Central expulsa o portador, que fica 10 minutos sem poder entrar na Fonte.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Selo {
    static final long DECAI = 20 * 60 * 2, BANIDO = 20 * 60 * 10;

    /** A força guardada no mundo (por Tropa) e a hora da última conta. */
    public static final class Dados extends SavedData {
        final CompoundTag t = new CompoundTag();
        static Dados get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(n -> { Dados d = new Dados(); d.t.merge(n); return d; }, Dados::new, "lanterna_selos");
        }
        @Override public CompoundTag save(CompoundTag n) { n.merge(t); return n; }
    }

    /** A força atual (já descontado o tempo que passou). */
    public static float forca(MinecraftServer s, String tropa) {
        Dados d = Dados.get(s);
        long agora = s.overworld().getGameTime();
        if (!d.t.contains(tropa)) { d.t.putFloat(tropa, 100); d.t.putLong(tropa + "_t", agora); d.setDirty(); }
        float f = d.t.getFloat(tropa);
        long antes = d.t.getLong(tropa + "_t");
        float menos = (agora - antes) / (float) DECAI;
        if (menos >= 0.01f) {
            f = Math.max(0, f - menos);
            d.t.putFloat(tropa, f);
            d.t.putLong(tropa + "_t", agora);
            d.setDirty();
        }
        return f;
    }

    public static void somar(MinecraftServer s, String tropa, float v) {
        float f = Math.max(0, Math.min(100, forca(s, tropa) + v));
        Dados d = Dados.get(s);
        d.t.putFloat(tropa, f);
        d.setDirty();
    }

    public static boolean banido(ServerPlayer p) { return p.getPersistentData().getLong("lanterna_selo_banido") > p.serverLevel().getGameTime(); }

    public static int banidoMin(ServerPlayer p) { return (int) ((p.getPersistentData().getLong("lanterna_selo_banido") - p.serverLevel().getGameTime()) / 1200) + 1; }

    /** Chamado pelo laser (ConstructEntity.beamHit) a cada tick em que o feixe está ligado. */
    public static void laser(ServerPlayer p, Vec3 de, Vec3 ate) {
        String tropa = Fonte.fonteDe(p.level());
        if (tropa == null) return;
        Vec3 ponto = null;
        for (Vec3[] c : Prisao.correntes())
            for (int i = 0; i < c.length - 1 && ponto == null; i++) ponto = toca(de, ate, c[i], c[i + 1]);
        if (ponto == null) return;
        // 1.6.0: a entidade já saiu: as correntes estão no chão
        if (com.lanterna.arauto.ArautoDados.get(p.server).livre(tropa)) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.selo_quebrado"), true);
            return;
        }
        long agora = p.serverLevel().getGameTime();
        CompoundTag d = p.getPersistentData();
        if (agora - d.getLong("lanterna_selo_ultimo") < 10) return;   // a cada meio segundo
        d.putLong("lanterna_selo_ultimo", agora);
        ServerLevel l = p.serverLevel();
        Tropa t = Desafios.tropa(tropa);
        // 1.6.4: a ruptura do selo: o laser quebra as correntes
        if (com.lanterna.arauto.Ruptura.rompendo(p, tropa)) { com.lanterna.arauto.Ruptura.laser(p, tropa, ponto); return; }
        // 1.6.0: tomando o poder à força (missão 1): o laser de qualquer anel enfraquece o selo, sem castigo
        if (com.lanterna.arauto.ArautoMissoes.forcando(p, tropa)) {
            somar(p.server, tropa, -1);
            l.sendParticles(ParticleTypes.SMOKE, ponto.x, ponto.y, ponto.z, 12, 0.3, 0.3, 0.3, 0.02);
            l.playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8f, 0.6f);
            p.displayClientMessage(Component.translatable("arauto.lanterna.selo_cedendo", Math.round(forca(p.server, tropa)), com.lanterna.arauto.Arautos.SELO_FORCA).withStyle(ChatFormatting.DARK_PURPLE), true);
            enviar(p, tropa);
            return;
        }
        var anel = com.lanterna.lore.Factions.playerCorps(p);
        if (t == null || anel != t.corps()) {
            p.displayClientMessage(Component.translatable("selo.lanterna.outro_anel").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        boolean dois = com.lanterna.capability.ModCapabilities.get(p).map(r -> !r.segundoSlot().getStackInSlot(0).isEmpty()).orElse(false);
        if (dois) {
            somar(p.server, tropa, -2);
            l.sendParticles(ParticleTypes.SMOKE, ponto.x, ponto.y, ponto.z, 12, 0.3, 0.3, 0.3, 0.02);
            l.playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1f, 0.5f);
            // um aviso a cada "vez" (6 s sem mexer nas correntes começa uma vez nova)
            if (agora - d.getLong("lanterna_selo_vez") > 120) {
                int avisos = d.getInt("lanterna_selo_avisos") + 1;
                d.putInt("lanterna_selo_avisos", avisos);
                if (avisos <= 3) {
                    p.sendSystemMessage(Component.translatable("selo.lanterna.aviso", avisos).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                    l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5f, 0.6f);
                } else {
                    d.putInt("lanterna_selo_avisos", 0);
                    d.putLong("lanterna_selo_banido", agora + BANIDO);
                    p.sendSystemMessage(Component.translatable("selo.lanterna.expulso").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
                    Fonte.expulsar(p, com.lanterna.capability.ModCapabilities.get(p).orElse(null));
                    LanternaMod.LOGGER.info("Lanterna: {} enfraqueceu o selo da Fonte {} com dois anéis e foi expulso", p.getGameProfile().getName(), tropa);
                }
            }
            d.putLong("lanterna_selo_vez", agora);
            enviar(p, tropa);
            return;
        }
        float antes = forca(p.server, tropa);
        if (antes >= 100) {
            p.displayClientMessage(Component.translatable("selo.lanterna.cheio").withStyle(ChatFormatting.AQUA), true);
            return;
        }
        somar(p.server, tropa, 1);
        com.lanterna.arauto.Arautos.reforcou(p, tropa);
        Tarefas.contar(p, "selo", 1);
        l.sendParticles(ParticleTypes.END_ROD, ponto.x, ponto.y, ponto.z, 6, 0.3, 0.3, 0.3, 0.05);
        l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 0.8f + antes / 100f);
        int acum = d.getInt("lanterna_selo_acum") + 1;
        if (acum >= 2) {
            acum = 0;
            FonteDados.essencia(p, FonteDados.essencia(p) + 1);
        }
        d.putInt("lanterna_selo_acum", acum);
        p.displayClientMessage(Component.translatable("selo.lanterna.reforca", Math.round(forca(p.server, tropa)), FonteDados.essencia(p)).withStyle(s -> s.withColor(t.cor)), true);
        enviar(p, tropa);
    }

    /** O ponto de uma corrente que o feixe atravessa (ou null). */
    static Vec3 toca(Vec3 de, Vec3 ate, Vec3 a, Vec3 b) {
        Vec3 dir = ate.subtract(de);
        double len = dir.length();
        if (len < 0.1) return null;
        dir = dir.scale(1 / len);
        for (int k = 0; k <= 30; k++) {
            Vec3 q = a.add(b.subtract(a).scale(k / 30.0));
            double t = q.subtract(de).dot(dir);
            if (t < 0 || t > len + 1) continue;
            if (q.distanceTo(de.add(dir.scale(t))) < 1.3) return q;
        }
        return null;
    }

    // ===================== sincronia (as correntes no cliente brilham pela força) =====================

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 100 != 23) return;
        String tropa = Fonte.fonteDe(p.level());
        if (tropa != null) enviar(p, tropa);
    }

    public static void enviar(ServerPlayer p, String tropa) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Sync(tropa, forca(p.server, tropa), com.lanterna.arauto.ArautoDados.get(p.server).livre(tropa)));
    }

    /** 1.6.0: livre = a entidade já saiu (a prisão fica quebrada e apagada). */
    public record Sync(String tropa, float forca, boolean livre) {
        public static void encode(Sync m, FriendlyByteBuf b) { b.writeUtf(m.tropa); b.writeFloat(m.forca); b.writeBoolean(m.livre); }
        public static Sync decode(FriendlyByteBuf b) { return new Sync(b.readUtf(), b.readFloat(), b.readBoolean()); }
        public static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> { com.lanterna.client.entidades.PrisaoCliente.forcaSelo = m.forca; com.lanterna.client.entidades.PrisaoCliente.livre = m.livre; });
            ctx.get().setPacketHandled(true);
        }
    }

    private Selo() {}
}
