package com.lanterna.space;

import com.lanterna.LanternaMod;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 0.61.7: a hiperpropulsão no espaço, como um salto para o hiperespaço. Ao entrar, o portador sai do espaço comum:
 * fica parado (invisível e sem levar dano) no ponto de partida enquanto o jogo conta a distância que ele "percorre"
 * em linha reta, na velocidade do anel. Ele vê o túnel de estrelas passando; quem está de fora vê um rastro de luz
 * gigante saindo do ponto de partida e crescendo na direção do salto. Nada no caminho importa: planetas, sóis e
 * gravidade são atravessados. Quando ele solta o W, o jogo calcula onde chegou e o põe lá — mas só no espaço vazio:
 * se a ponta estiver dentro de um planeta, de um sol ou de um buraco negro, a saída espera até passar dele.
 * Na borda do mundo, o salto para sozinho.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Hiperespaco {
    /** Velocidade máxima aceita (blocos por tick), a do Anel Branco. */
    static final double MAX = 230;

    static final class Salto {
        final Vec3 inicio, dir; final double vel; final long t0; final int cor;
        /** com o piloto automático: para sozinho depois desta distância (0 = só quando soltar). */
        double limite;
        boolean querSair, avisado;
        /** 1.0.3: salto de nave (a nave e quem está nela vão juntos); null = salto do anel. */
        UUID nave;
        Salto(Vec3 inicio, Vec3 dir, double vel, long t0, int cor) { this.inicio = inicio; this.dir = dir; this.vel = vel; this.t0 = t0; this.cor = cor; }
        Vec3 ponta(long agora) { return inicio.add(dir.scale(vel * (agora - t0))); }
    }

    private static final Map<UUID, Salto> SALTOS = new HashMap<>();

    public static boolean ativo(ServerPlayer p) { return SALTOS.containsKey(p.getUUID()); }

    /** Velocidade do salto das naves (blocos por tick). */
    static final double NAVE_VEL = 115;

    /** A nave está no hiperespaço agora? */
    public static boolean naveEmSalto(net.minecraft.world.entity.Entity n) {
        for (Salto s : SALTOS.values()) if (n.getUUID().equals(s.nave)) return true;
        return false;
    }

    /**
     * 1.0.3: o piloto, pelo mapa, manda a nave saltar até perto de um destino (como o piloto automático do anel):
     * a nave fica guardada no ponto de partida, quem está nela vê o túnel, e quem está de fora vê o rastro.
     */
    public static void entrarNave(ServerPlayer p, String destino) {
        if (!(p.getVehicle() instanceof com.lanterna.naves.NaveEntity n) || n.getControllingPassenger() != p) {
            p.displayClientMessage(Component.translatable("hiper.lanterna.nave_piloto"), true);
            return;
        }
        if (ativo(p) || naveEmSalto(n) || !p.level().dimension().equals(SpaceBodies.SPACE)) return;
        SpaceBodies.Body b = SpaceBodies.byId(destino);
        if (b == null) return;
        Vec3 dir = b.center().subtract(n.position());
        double falta = dir.length() - b.radius() - 500;
        if (falta < 1500) {
            p.displayClientMessage(Component.translatable("hiper.lanterna.nave_perto"), true);
            return;
        }
        dir = dir.normalize();
        int cor = com.lanterna.capability.ModCapabilities.get(p).map(r -> r.hasRing() ? r.color() : 0x80C0FF).orElse(0x80C0FF);
        Salto s = new Salto(n.position(), dir, NAVE_VEL, p.level().getGameTime(), cor);
        s.limite = falta;
        s.nave = n.getUUID();
        SALTOS.put(p.getUUID(), s);
        n.setInvisible(true);
        n.setDeltaMovement(Vec3.ZERO);
        for (var q : n.getPassengers()) {
            q.setInvisible(true);
            if (q instanceof ServerPlayer sp)
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Inicio(dir.x, dir.y, dir.z, NAVE_VEL, falta, n.getId()));
        }
        p.level().playSound(null, n.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 3f, 0.5f);
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> p.level().dimension()),
                new Rastro(p.getId(), s.inicio, s.dir, s.vel, s.t0, cor, -1));
        LanternaMod.LOGGER.info("Lanterna: a nave de {} saltou para o hiperespaço rumo a {} ({} blocos)", p.getGameProfile().getName(), destino, (long) falta);
    }

    /** A nave de um salto (no mundo do jogador), ou null. */
    private static com.lanterna.naves.NaveEntity naveDe(ServerPlayer p, Salto s) {
        return s.nave != null && p.serverLevel().getEntity(s.nave) instanceof com.lanterna.naves.NaveEntity n ? n : null;
    }

    /** Dentro de algum corpo celeste (planeta, lua, sol, buraco negro), com uma folga. */
    static SpaceBodies.Body dentroDe(Vec3 pos) {
        for (SpaceBodies.Body b : SpaceBodies.near(pos, 1))
            if (pos.distanceTo(b.center()) < b.radius() * 1.08 + 12) return b;
        return null;
    }

    static void entrar(ServerPlayer p, Vec3 dir, double vel, double limite) {
        if (ativo(p) || !p.level().dimension().equals(SpaceBodies.SPACE) || dir.lengthSqr() < 1e-6) {
            LanternaMod.LOGGER.info("Lanterna: hiperespaço recusado (ativo={}, dim={}, dir={})", ativo(p), p.level().dimension().location(), dir);
            return;
        }
        int cor = com.lanterna.capability.ModCapabilities.get(p).map(r -> r.hasRing() ? r.color() : 0xFFFFFF).orElse(0xFFFFFF);
        Salto s = new Salto(p.position(), dir.normalize(), Math.max(10, Math.min(MAX, vel)), p.level().getGameTime(), cor);
        s.limite = Math.max(0, limite);
        SALTOS.put(p.getUUID(), s);
        p.setInvisible(true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 2f, 0.6f);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Estado(true, 0, null));
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> p.level().dimension()),
                new Rastro(p.getId(), s.inicio, s.dir, s.vel, s.t0, cor, -1));
        LanternaMod.LOGGER.info("Lanterna: {} entrou no hiperespaço a {} blocos/s", p.getGameProfile().getName(), (int) (s.vel * 20));
    }

    /** Tenta sair (só no espaço vazio). */
    static void sair(ServerPlayer p, Salto s, Vec3 onde, String motivo) {
        ServerLevel l = p.serverLevel();
        var borda = l.getWorldBorder();
        double x = Math.max(borda.getMinX() + 32, Math.min(borda.getMaxX() - 32, onde.x));
        double z = Math.max(borda.getMinZ() + 32, Math.min(borda.getMaxZ() - 32, onde.z));
        double y = Math.max(-480, Math.min(1480, onde.y));
        Vec3 fim = new Vec3(x, y, z);
        SALTOS.remove(p.getUUID());
        p.setInvisible(false);
        com.lanterna.naves.NaveEntity n = naveDe(p, s);
        if (s.nave != null) {
            // a nave chega com todo mundo dentro
            if (n != null) {
                n.setInvisible(false);
                n.teleportTo(fim.x, fim.y, fim.z);
                n.setDeltaMovement(Vec3.ZERO);
                for (var q : n.getPassengers()) {
                    q.setInvisible(false);
                    q.fallDistance = 0;
                    if (q instanceof ServerPlayer sp && sp != p) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Estado(false, fim.distanceTo(s.inicio), null));
                }
                // quem pilota controla a posição da nave no cliente: avisa a posição nova
                if (n.getControllingPassenger() instanceof ServerPlayer piloto)
                    piloto.connection.send(new net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket(n));
            }
        } else {
            p.teleportTo(l, fim.x, fim.y, fim.z, p.getYRot(), p.getXRot());
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        l.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2f, 0.7f);
        double dist = fim.distanceTo(s.inicio);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Estado(false, dist, null));
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> l.dimension()), new Rastro(p.getId(), s.inicio, s.dir, s.vel, s.t0, s.cor, dist));
        p.displayClientMessage(Component.translatable("hiper.lanterna.chegou", String.format("%,d", (long) dist)).withStyle(ChatFormatting.AQUA), true);
        LanternaMod.LOGGER.info("Lanterna: {} saiu do hiperespaço depois de {} blocos ({})", p.getGameProfile().getName(), (long) dist, motivo);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || SALTOS.isEmpty()) return;
        for (UUID id : new java.util.ArrayList<>(SALTOS.keySet())) {
            Salto s = SALTOS.get(id);
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(id);
            if (p == null) { SALTOS.remove(id); continue; }
            if (!p.level().dimension().equals(SpaceBodies.SPACE)) { SALTOS.remove(id); p.setInvisible(false); continue; }
            long agora = p.level().getGameTime();
            Vec3 ponta = s.ponta(agora);
            // piloto automático: chegou perto do destino, sai ali (se não estiver dentro de nada)
            if (s.limite > 0 && s.vel * (agora - s.t0) >= s.limite) {
                Vec3 alvo = s.inicio.add(s.dir.scale(s.limite));
                if (dentroDe(alvo) == null) { sair(p, s, alvo, "piloto"); continue; }
                s.querSair = true;
            }
            if (s.nave != null) {
                // salto de nave: a nave (e quem está nela) fica guardada no ponto de partida
                com.lanterna.naves.NaveEntity n = naveDe(p, s);
                if (n == null || p.getVehicle() != n) { sair(p, s, s.inicio, "saiu da nave"); continue; }
                n.setDeltaMovement(Vec3.ZERO);
            } else {
                // o corpo fica guardado no ponto de partida
                if (p.position().distanceToSqr(s.inicio) > 4) p.teleportTo(p.serverLevel(), s.inicio.x, s.inicio.y, s.inicio.z, p.getYRot(), p.getXRot());
            }
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            var borda = p.serverLevel().getWorldBorder();
            boolean foraDoMundo = ponta.x < borda.getMinX() + 32 || ponta.x > borda.getMaxX() - 32 || ponta.z < borda.getMinZ() + 32
                    || ponta.z > borda.getMaxZ() - 32 || ponta.y < -480 || ponta.y > 1480;
            SpaceBodies.Body dentro = dentroDe(ponta);
            if (s.querSair || foraDoMundo) {
                if (dentro == null) sair(p, s, ponta, foraDoMundo ? "borda" : "pedido");
                else if (!s.avisado) {
                    s.avisado = true;
                    ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Estado(true, ponta.distanceTo(s.inicio), dentro.id()));
                }
            }
        }
    }

    @SubscribeEvent
    public static void semDano(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && ativo(p)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void saiuDoJogo(PlayerEvent.PlayerLoggedOutEvent e) {
        Salto s = SALTOS.remove(e.getEntity().getUUID());
        if (s != null) {
            e.getEntity().setInvisible(false);
            com.lanterna.naves.NaveEntity n = e.getEntity() instanceof ServerPlayer p ? naveDe(p, s) : null;
            if (n != null) {
                n.setInvisible(false);
                for (var q : n.getPassengers()) q.setInvisible(false);
            }
        }
    }

    // ===================== pacotes =====================

    /** Cliente pede para entrar (com a direção e a velocidade do anel) ou sair. */
    public record Pedido(boolean entrar, double dx, double dy, double dz, double vel, double limite) {
        public static void encode(Pedido m, FriendlyByteBuf b) { b.writeBoolean(m.entrar); b.writeDouble(m.dx); b.writeDouble(m.dy); b.writeDouble(m.dz); b.writeDouble(m.vel); b.writeDouble(m.limite); }
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(b.readBoolean(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble()); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) { ctx.get().setPacketHandled(true); return; }
                if (m.entrar) Hiperespaco.entrar(p, new Vec3(m.dx, m.dy, m.dz), m.vel, m.limite);
                else { Salto s = SALTOS.get(p.getUUID()); if (s != null) { s.querSair = true; } }
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** 1.0.3: cliente pede, pelo mapa, o salto da nave que está pilotando. */
    public record PedidoNave(String destino) {
        public static void encode(PedidoNave m, FriendlyByteBuf b) { b.writeUtf(m.destino, 64); }
        public static PedidoNave decode(FriendlyByteBuf b) { return new PedidoNave(b.readUtf(64)); }
        public static void handle(PedidoNave m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) Hiperespaco.entrarNave(p, m.destino);
            ctx.get().setPacketHandled(true);
        }
    }

    /** 1.0.3: para quem está na nave que saltou: abre o túnel (o salto foi o servidor que começou). */
    public record Inicio(double dx, double dy, double dz, double vel, double limite, int nave) {
        public static void encode(Inicio m, FriendlyByteBuf b) { b.writeDouble(m.dx); b.writeDouble(m.dy); b.writeDouble(m.dz); b.writeDouble(m.vel); b.writeDouble(m.limite); b.writeVarInt(m.nave); }
        public static Inicio decode(FriendlyByteBuf b) { return new Inicio(b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()); }
        public static void handle(Inicio m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.flight.HiperespacoCliente.entrarNave(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Para o próprio portador: em salto ou não, a distância e, se a saída está esperando, dentro de quê. */
    public record Estado(boolean ativo, double dist, String preso) {
        public static void encode(Estado m, FriendlyByteBuf b) { b.writeBoolean(m.ativo); b.writeDouble(m.dist); b.writeUtf(m.preso == null ? "" : m.preso); }
        public static Estado decode(FriendlyByteBuf b) { boolean a = b.readBoolean(); double d = b.readDouble(); String s = b.readUtf(); return new Estado(a, d, s.isEmpty() ? null : s); }
        public static void handle(Estado m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.flight.HiperespacoCliente.estado(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Para todos na dimensão: o rastro (fim = -1 enquanto o salto continua; senão, o comprimento final). */
    public record Rastro(int jogador, Vec3 inicio, Vec3 dir, double vel, long t0, int cor, double fim) {
        public static void encode(Rastro m, FriendlyByteBuf b) {
            b.writeVarInt(m.jogador); b.writeDouble(m.inicio.x); b.writeDouble(m.inicio.y); b.writeDouble(m.inicio.z);
            b.writeDouble(m.dir.x); b.writeDouble(m.dir.y); b.writeDouble(m.dir.z); b.writeDouble(m.vel); b.writeLong(m.t0); b.writeInt(m.cor); b.writeDouble(m.fim);
        }
        public static Rastro decode(FriendlyByteBuf b) {
            return new Rastro(b.readVarInt(), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
                    b.readDouble(), b.readLong(), b.readInt(), b.readDouble());
        }
        public static void handle(Rastro m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.flight.HiperespacoCliente.rastro(m));
            ctx.get().setPacketHandled(true);
        }
    }

    private Hiperespaco() {}
}
