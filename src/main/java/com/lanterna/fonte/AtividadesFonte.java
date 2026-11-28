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

import java.util.*;
import java.util.function.Supplier;

/**
 * 0.61.0: as atividades comuns das Fontes (para ganhar Essência jogando, não parado).
 *
 *  CORRIDA DE VOO: 13 anéis de luz pelo céu da Fonte (passando pela prisão, pela arena e pela ilha do chefe). O
 *  portador começa no Altar dos Desafios e voa por eles em ordem; o tempo vale medalha: ouro (até 55 s, 12 de
 *  Essência), prata (até 75 s, 7) ou bronze (4). O melhor tempo de cada um e o recorde da Fonte ficam guardados.
 *
 *  FRAGMENTOS DE EMOÇÃO: enquanto há alguém na Fonte, a cada minuto surge um cristal de luz (até 4 de uma vez) em
 *  algum lugar das ilhas, às vezes no alto. Encostar nele dá 2 de Essência.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtividadesFonte {
    // ===================== a corrida =====================

    public static final Vec3[] ANEIS = {
            new Vec3(0.5, 112, -22), new Vec3(0.5, 126, -66), new Vec3(36, 134, -92), new Vec3(0.5, 140, -128), new Vec3(-36, 128, -92),
            new Vec3(-44, 116, -42), new Vec3(-26, 114, -18), new Vec3(-46, 120, 16), new Vec3(-22, 122, 52), new Vec3(26, 126, 92),
            new Vec3(0.5, 118, 126), new Vec3(32, 112, 62), new Vec3(12, 106, 14)};
    static final int LIMITE = 20 * 150, OURO = 20 * 55, PRATA = 20 * 75;

    private record Corrida(String tropa, int prox, long inicio) {}

    private static final Map<UUID, Corrida> CORRIDAS = new HashMap<>();

    /** Recordes por Fonte (o melhor tempo e de quem é). */
    public static final class Recordes extends SavedData {
        final CompoundTag t = new CompoundTag();
        static Recordes get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(n -> { Recordes d = new Recordes(); d.t.merge(n); return d; }, Recordes::new, "lanterna_fonte_recordes");
        }
        @Override public CompoundTag save(CompoundTag n) { n.merge(t); return n; }
    }

    public static int recorde(MinecraftServer s, String tropa) { return Recordes.get(s).t.getInt(tropa + ":corrida"); }
    public static String recordista(MinecraftServer s, String tropa) { return Recordes.get(s).t.getString(tropa + ":corrida_quem"); }
    public static int melhor(ServerPlayer p, String tropa) { return p.getPersistentData().getInt("lanterna_corrida_" + tropa); }

    public static void comecarCorrida(ServerPlayer p, String tropa) {
        if (!tropa.equals(Fonte.fonteDe(p.level()))) return;
        if (CORRIDAS.containsKey(p.getUUID())) { p.displayClientMessage(Component.translatable("atividade.lanterna.ja"), true); return; }
        CORRIDAS.put(p.getUUID(), new Corrida(tropa, 0, p.serverLevel().getGameTime()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1f, 1.4f);
        p.sendSystemMessage(Component.translatable("corrida.lanterna.comeca", ANEIS.length).withStyle(ChatFormatting.AQUA));
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CorridaSync(true, 0, 0));
    }

    static void tickCorrida(ServerPlayer p) {
        Corrida c = CORRIDAS.get(p.getUUID());
        if (c == null) return;
        long agora = p.serverLevel().getGameTime();
        int t = (int) (agora - c.inicio);
        if (!c.tropa.equals(Fonte.fonteDe(p.level())) || t > LIMITE) {
            CORRIDAS.remove(p.getUUID());
            p.sendSystemMessage(Component.translatable("corrida.lanterna.falhou").withStyle(ChatFormatting.GRAY));
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CorridaSync(false, 0, 0));
            return;
        }
        Vec3 alvo = ANEIS[c.prox];
        if (p.position().add(0, 0.9, 0).distanceTo(alvo) < 4.2) {
            int prox = c.prox + 1;
            ServerLevel l = p.serverLevel();
            l.sendParticles(ParticleTypes.END_ROD, alvo.x, alvo.y, alvo.z, 30, 1.5, 1.5, 1.5, 0.05);
            l.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 0.8f + prox * 0.06f);
            if (prox >= ANEIS.length) { terminar(p, c, t); return; }
            CORRIDAS.put(p.getUUID(), new Corrida(c.tropa, prox, c.inicio));
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CorridaSync(true, prox, t));
        }
        if (agora % 10 == 0) p.displayClientMessage(Component.translatable("corrida.lanterna.hud", c.prox + 1, ANEIS.length, String.format("%d:%02d", t / 1200, (t / 20) % 60)).withStyle(ChatFormatting.AQUA), true);
    }

    static void terminar(ServerPlayer p, Corrida c, int t) {
        CORRIDAS.remove(p.getUUID());
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CorridaSync(false, 0, 0));
        String medalha = t <= OURO ? "ouro" : t <= PRATA ? "prata" : "bronze";
        int ganho = t <= OURO ? 12 : t <= PRATA ? 7 : 4;
        FonteDados.essencia(p, FonteDados.essencia(p) + ganho);
        Tarefas.contar(p, "corrida", 1);
        if (!medalha.equals("bronze")) Tarefas.contar(p, "corrida_prata", 1);
        String k = "lanterna_corrida_" + c.tropa;
        int antes = p.getPersistentData().getInt(k);
        boolean pessoal = antes == 0 || t < antes;
        if (pessoal) p.getPersistentData().putInt(k, t);
        Recordes r = Recordes.get(p.server);
        int rec = r.t.getInt(c.tropa + ":corrida");
        boolean daFonte = rec == 0 || t < rec;
        if (daFonte) { r.t.putInt(c.tropa + ":corrida", t); r.t.putString(c.tropa + ":corrida_quem", p.getGameProfile().getName()); r.setDirty(); }
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.translatable("corrida.lanterna.fim", Component.translatable("atividade.lanterna.medalha." + medalha),
                String.format("%.1f", t / 20f), ganho, FonteDados.essencia(p)).withStyle(ChatFormatting.GOLD));
        if (daFonte) p.sendSystemMessage(Component.translatable("corrida.lanterna.recorde").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        else if (pessoal) p.sendSystemMessage(Component.translatable("corrida.lanterna.pessoal").withStyle(ChatFormatting.AQUA));
    }

    // ===================== os fragmentos =====================

    private static final Map<String, List<Vec3>> FRAGMENTOS = new HashMap<>();

    static Vec3 lugar(ServerLevel l) {
        var r = l.getRandom();
        // ilhas: arena, ilha do chefe, prisão; e de vez em quando bem no alto
        Vec3[] centros = {new Vec3(-26, 101, 0), new Vec3(0.5, 101, 140), new Vec3(0.5, 101, -92), new Vec3(0.5, 101, 60), new Vec3(0.5, 101, -30)};
        double[] raios = {15, 22, 38, 3, 3};
        int i = r.nextInt(centros.length);
        double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * raios[i];
        double y = r.nextInt(4) == 0 ? 112 + r.nextInt(20) : 101.5 + r.nextDouble() * 3;
        Vec3 p = centros[i].add(Math.cos(a) * d, 0, Math.sin(a) * d);
        // dentro do caixão da prisão não
        if (Math.abs(p.x) < 20 && p.z > -120 && p.z < -64 && y < 126) y = 128;
        return new Vec3(p.x, y, p.z);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        for (ServerLevel l : s.getAllLevels()) {
            String tropa = Fonte.fonteDe(l);
            if (tropa == null || l.players().isEmpty()) continue;
            List<Vec3> fr = FRAGMENTOS.computeIfAbsent(tropa, k -> new ArrayList<>());
            boolean mudou = false;
            if (l.getGameTime() % 1200 == 300 && fr.size() < 4) { fr.add(lugar(l)); mudou = true; }
            for (ServerPlayer p : l.players()) {
                tickCorrida(p);
                for (Iterator<Vec3> it = fr.iterator(); it.hasNext(); ) {
                    Vec3 f = it.next();
                    if (p.position().add(0, 0.9, 0).distanceTo(f) < 2.0) {
                        it.remove();
                        mudou = true;
                        FonteDados.essencia(p, FonteDados.essencia(p) + 2);
                        Tarefas.contar(p, "fragmento", 1);
                        l.sendParticles(ParticleTypes.END_ROD, f.x, f.y, f.z, 25, 0.4, 0.4, 0.4, 0.08);
                        l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 1.4f);
                        p.displayClientMessage(Component.translatable("fragmento.lanterna.pegou", FonteDados.essencia(p)).withStyle(ChatFormatting.AQUA), true);
                    }
                }
            }
            if (mudou || l.getGameTime() % 200 == 77) {
                var msg = new FragmentosSync(new ArrayList<>(fr));
                for (ServerPlayer p : l.players()) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
            }
        }
    }

    // ===================== pacotes =====================

    public record CorridaSync(boolean ativa, int prox, int tempo) {
        public static void encode(CorridaSync m, FriendlyByteBuf b) { b.writeBoolean(m.ativa); b.writeVarInt(m.prox); b.writeVarInt(m.tempo); }
        public static CorridaSync decode(FriendlyByteBuf b) { return new CorridaSync(b.readBoolean(), b.readVarInt(), b.readVarInt()); }
        public static void handle(CorridaSync m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> { com.lanterna.client.fonte.AtividadesCliente.corridaAtiva = m.ativa; com.lanterna.client.fonte.AtividadesCliente.proxAnel = m.prox; });
            ctx.get().setPacketHandled(true);
        }
    }

    public record FragmentosSync(List<Vec3> pts) {
        public static void encode(FragmentosSync m, FriendlyByteBuf b) {
            b.writeVarInt(m.pts.size());
            for (Vec3 v : m.pts) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
        }
        public static FragmentosSync decode(FriendlyByteBuf b) {
            int n = b.readVarInt();
            List<Vec3> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(new Vec3(b.readDouble(), b.readDouble(), b.readDouble()));
            return new FragmentosSync(l);
        }
        public static void handle(FragmentosSync m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.fonte.AtividadesCliente.fragmentos = m.pts);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Cliente → servidor: escolheu uma atividade no altar ("corrida", "tropa"...). */
    public record Pedido(String qual) {
        public static void encode(Pedido m, FriendlyByteBuf b) { b.writeUtf(m.qual); }
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(b.readUtf()); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) {
                String tropa = Fonte.fonteDe(p.level());
                if (tropa != null && m.qual.equals("corrida")) comecarCorrida(p, tropa);
                if (tropa != null && m.qual.equals("tropa")) AtividadeTropa.comecar(p, tropa);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    private AtividadesFonte() {}
}
