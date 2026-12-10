package com.lanterna.space;

import com.lanterna.LanternaMod;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
    /** 1.3.1: o salto do piloto automático (com distância marcada) vai até 15 mil blocos/s. */
    static final double MAX_AUTO = 750;

    static final class Salto {
        final Vec3 inicio, dir; final double vel; final long t0; final int cor;
        /** com o piloto automático: para sozinho depois desta distância (0 = só quando soltar). */
        double limite;
        boolean querSair, avisado;
        /** 1.0.3: salto de nave (a nave e quem está nela vão juntos); null = salto do anel. */
        UUID nave;
        /** Os jogadores que estão na nave (e veem o túnel). */
        final java.util.Set<UUID> dentro = new java.util.HashSet<>();
        /** 1.3.1: quem entrou no hiperespaço de outro jogador (pelo rastro ou seguindo pelo mapa): o líder e o lugar na fila. */
        UUID lider; int fila;
        Salto(Vec3 inicio, Vec3 dir, double vel, long t0, int cor) { this.inicio = inicio; this.dir = dir; this.vel = vel; this.t0 = t0; this.cor = cor; }
        Vec3 ponta(long agora) { return inicio.add(dir.scale(vel * (agora - t0))); }
    }

    private static final Map<UUID, Salto> SALTOS = new HashMap<>();

    public static boolean ativo(ServerPlayer p) { return SALTOS.containsKey(p.getUUID()); }

    // ===================== o salto da nave (1.0.3) =====================

    /** Velocidade do salto das naves (blocos por tick). */
    static final double NAVE_VEL = 500;
    /** Os saltos das naves: a chave é a nave (quem está nela vai junto). */
    private static final Map<UUID, Salto> NAVES = new HashMap<>();

    /** A nave está no hiperespaço agora? */
    public static boolean naveEmSalto(net.minecraft.world.entity.Entity n) { return NAVES.containsKey(n.getUUID()); }

    /** O jogador está numa nave que está no hiperespaço? */
    public static boolean naNaveEmSalto(net.minecraft.world.entity.Entity p) { return p.getVehicle() != null && naveEmSalto(p.getVehicle()); }

    /**
     * 1.0.3: o piloto, pelo mapa, manda a nave saltar até perto de um destino (como o piloto automático do anel).
     * O salto é da nave: ela fica guardada no ponto de partida (invisível para os outros, que veem o rastro), e todo
     * mundo que está nela vê o túnel. No fim, a nave aparece perto do destino com todos dentro.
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
        NAVES.put(n.getUUID(), s);
        n.setInvisible(true);
        n.setDeltaMovement(Vec3.ZERO);
        for (var q : n.getPassengers()) {
            q.setInvisible(true);
            if (q instanceof ServerPlayer sp) {
                s.dentro.add(sp.getUUID());
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Inicio(dir.x, dir.y, dir.z, NAVE_VEL, falta, n.getId()));
            }
        }
        p.level().playSound(null, n.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 3f, 0.5f);
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> p.level().dimension()),
                new Rastro(n.getId(), s.inicio, s.dir, s.vel, s.t0, cor, -1));
        LanternaMod.LOGGER.info("Lanterna: a nave de {} saltou para o hiperespaço rumo a {} ({} blocos)", p.getGameProfile().getName(), destino, (long) falta);
    }

    /** A cada tick: as naves no salto ficam paradas no ponto de partida; quem desceu da nave sai do túnel. */
    private static void tickNaves(net.minecraft.server.MinecraftServer server) {
        if (NAVES.isEmpty()) return;
        ServerLevel l = server.getLevel(SpaceBodies.SPACE);
        for (UUID id : new java.util.ArrayList<>(NAVES.keySet())) {
            Salto s = NAVES.get(id);
            if (l == null || !(l.getEntity(id) instanceof com.lanterna.naves.NaveEntity n)) {
                // a nave sumiu (destruída, descarregada): quem estava nela volta ao normal onde está
                NAVES.remove(id);
                for (UUID u : s.dentro) {
                    ServerPlayer q = server.getPlayerList().getPlayer(u);
                    if (q != null) { q.setInvisible(false); ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> q), new Estado(false, 0, null)); }
                }
                continue;
            }
            n.setDeltaMovement(Vec3.ZERO);
            if (!n.position().equals(s.inicio) && n.position().distanceToSqr(s.inicio) > 4) n.setPos(s.inicio.x, s.inicio.y, s.inicio.z);
            // quem desceu da nave no meio do salto fica no ponto de partida e sai do túnel
            for (java.util.Iterator<UUID> it = s.dentro.iterator(); it.hasNext(); ) {
                UUID u = it.next();
                ServerPlayer q = server.getPlayerList().getPlayer(u);
                if (q == null || q.getVehicle() != n) {
                    it.remove();
                    if (q != null) { q.setInvisible(false); ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> q), new Estado(false, 0, null)); }
                }
            }
            long agora = l.getGameTime();
            Vec3 ponta = s.ponta(agora);
            if (s.limite > 0 && s.vel * (agora - s.t0) >= s.limite) {
                Vec3 alvo = s.inicio.add(s.dir.scale(s.limite));
                if (dentroDe(alvo) == null) { sairNave(l, n, s, alvo, "piloto"); continue; }
                s.querSair = true;
            }
            var borda = l.getWorldBorder();
            boolean foraDoMundo = ponta.x < borda.getMinX() + 32 || ponta.x > borda.getMaxX() - 32 || ponta.z < borda.getMinZ() + 32
                    || ponta.z > borda.getMaxZ() - 32 || ponta.y < -480 || ponta.y > 1480;
            SpaceBodies.Body dentro = dentroDe(ponta);
            if (s.querSair || foraDoMundo) {
                if (dentro == null) sairNave(l, n, s, ponta, foraDoMundo ? "borda" : "pedido");
                else if (!s.avisado) {
                    s.avisado = true;
                    for (UUID u : s.dentro) {
                        ServerPlayer q = server.getPlayerList().getPlayer(u);
                        if (q != null) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> q), new Estado(true, ponta.distanceTo(s.inicio), dentro.id()));
                    }
                }
            }
        }
    }

    /** A nave sai do hiperespaço (só no espaço vazio) com todo mundo dentro. */
    private static void sairNave(ServerLevel l, com.lanterna.naves.NaveEntity n, Salto s, Vec3 onde, String motivo) {
        var borda = l.getWorldBorder();
        Vec3 fim = new Vec3(Math.max(borda.getMinX() + 32, Math.min(borda.getMaxX() - 32, onde.x)), Math.max(-480, Math.min(1480, onde.y)),
                Math.max(borda.getMinZ() + 32, Math.min(borda.getMaxZ() - 32, onde.z)));
        NAVES.remove(n.getUUID());
        n.setInvisible(false);
        n.teleportTo(fim.x, fim.y, fim.z);
        n.setDeltaMovement(Vec3.ZERO);
        double dist = fim.distanceTo(s.inicio);
        for (var q : n.getPassengers()) {
            q.setInvisible(false);
            q.fallDistance = 0;
            q.setDeltaMovement(Vec3.ZERO);
        }
        // quem pilota controla a posição da nave no cliente: avisa a posição nova antes do fim do túnel
        if (n.getControllingPassenger() instanceof ServerPlayer piloto)
            piloto.connection.send(new net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket(n));
        for (UUID u : s.dentro) {
            ServerPlayer q = l.getServer().getPlayerList().getPlayer(u);
            if (q == null) continue;
            q.setInvisible(false);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> q), new Estado(false, dist, null));
            q.displayClientMessage(Component.translatable("hiper.lanterna.chegou", String.format("%,d", (long) dist)).withStyle(ChatFormatting.AQUA), true);
        }
        l.playSound(null, BlockPos.containing(fim), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 3f, 0.6f);
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> l.dimension()), new Rastro(n.getId(), s.inicio, s.dir, s.vel, s.t0, s.cor, dist));
        LanternaMod.LOGGER.info("Lanterna: uma nave saiu do hiperespaço depois de {} blocos ({})", (long) dist, motivo);
    }

    /** Dentro de algum corpo celeste (planeta, lua, sol, buraco negro), com uma folga. */
    static SpaceBodies.Body dentroDe(Vec3 pos) {
        for (SpaceBodies.Body b : SpaceBodies.near(pos, 1))
            if (pos.distanceTo(b.center()) < b.radius() * 1.08 + 12) return b;
        return null;
    }

    /** O teto do salto do piloto automático: 500 (Tropas), 650 (Tropa Negra), 750 (Anel Branco) blocos por tick. */
    static double maxAuto(ServerPlayer p) {
        var c = com.lanterna.capability.ModCapabilities.get(p).map(r -> r.hasRing() ? r.corps() : null).orElse(null);
        if (com.lanterna.corps.BuiltinCorps.WHITE.id().equals(c)) return MAX_AUTO;
        if (com.lanterna.corps.BuiltinCorps.BLACK.id().equals(c)) return 650;
        return 500;
    }

    static void entrar(ServerPlayer p, Vec3 dir, double vel, double limite) {
        if (ativo(p) || !p.level().dimension().equals(SpaceBodies.SPACE) || dir.lengthSqr() < 1e-6) {
            LanternaMod.LOGGER.info("Lanterna: hiperespaço recusado (ativo={}, dim={}, dir={})", ativo(p), p.level().dimension().location(), dir);
            return;
        }
        int cor = com.lanterna.capability.ModCapabilities.get(p).map(r -> r.hasRing() ? r.color() : 0xFFFFFF).orElse(0xFFFFFF);
        double teto = limite > 0 ? maxAuto(p) : MAX;
        // 1.8.0: o Arauto no piloto automático indo para o Setor Proibido chega em ~35 s (até 100 mil blocos por segundo)
        if (com.lanterna.proibido.SetorProibido.saltoProibido(p.position(), dir, limite) && com.lanterna.arauto.Arautos.eArauto(p))
            teto = Math.max(teto, Math.min(5000, limite / (com.lanterna.proibido.SetorProibido.SALTO_TICKS - 100)));
        Salto s = new Salto(p.position(), dir.normalize(), Math.max(10, Math.min(teto, vel)), p.level().getGameTime(), cor);
        s.limite = Math.max(0, limite);
        SALTOS.put(p.getUUID(), s);
        p.setInvisible(true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 2f, 0.6f);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Estado(true, 0, null));
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> p.level().dimension()),
                new Rastro(p.getId(), s.inicio, s.dir, s.vel, s.t0, cor, -1));
        LanternaMod.LOGGER.info("Lanterna: {} entrou no hiperespaço a {} blocos/s", p.getGameProfile().getName(), (int) (s.vel * 20));
        // 1.3.1: quem está seguindo este jogador pelo mapa entra junto, de onde estiver no espaço
        for (var e : new java.util.ArrayList<>(SEGUINDO.entrySet())) {
            if (!e.getValue().equals(p.getUUID())) continue;
            ServerPlayer q = p.server.getPlayerList().getPlayer(e.getKey());
            if (q != null) juntar(q, p, s);
        }
    }

    // ===================== 1.3.1: voar junto no hiperespaço de outro jogador =====================

    /** Quem segue quem (pelo mapa): seguidor -> líder. */
    static final Map<UUID, UUID> SEGUINDO = new HashMap<>();
    /** 2.7.6: quando cada um saiu do hiperespaço (por 10 s não entra de novo só por encostar num rastro). */
    static final Map<UUID, Long> SAIU = new HashMap<>();

    /** q entra no hiperespaço de quem está em salto (lider); sai junto, um pouco atrás dele. */
    static boolean juntar(ServerPlayer q, ServerPlayer lider, Salto ls) {
        if (q == lider || ativo(q) || ls.lider != null || ls.nave != null || q.isSpectator() || q.getVehicle() != null || naNaveEmSalto(q)
                || !q.level().dimension().equals(SpaceBodies.SPACE) || !lider.level().dimension().equals(SpaceBodies.SPACE)
                || com.lanterna.portal.PortalEstelar.viajando(q.getUUID())) return false;
        boolean anel = com.lanterna.capability.ModCapabilities.get(q).map(r -> r.hasRing()).orElse(false);
        if (!anel) return false;
        long agora = q.level().getGameTime();
        int fila = 1;
        for (Salto o : SALTOS.values()) if (lider.getUUID().equals(o.lider)) fila++;
        int cor = com.lanterna.capability.ModCapabilities.get(q).map(r -> r.color()).orElse(ls.cor);
        Salto fs = new Salto(q.position(), ls.dir, ls.vel, agora, cor);
        fs.lider = lider.getUUID();
        fs.fila = fila;
        SALTOS.put(q.getUUID(), fs);
        q.setInvisible(true);
        q.setDeltaMovement(Vec3.ZERO);
        double falta = ls.limite > 0 ? Math.max(1, ls.limite - ls.vel * (agora - ls.t0)) : 0;
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> q), new Inicio(ls.dir.x, ls.dir.y, ls.dir.z, ls.vel, falta, -2));
        q.level().playSound(null, q.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 2f, 0.7f);
        q.displayClientMessage(Component.translatable("hiper.lanterna.junto", lider.getDisplayName()).withStyle(ChatFormatting.AQUA), true);
        lider.displayClientMessage(Component.translatable("hiper.lanterna.entrou_junto", q.getDisplayName()).withStyle(ChatFormatting.AQUA), true);
        LanternaMod.LOGGER.info("Lanterna: {} entrou no hiperespaço de {}", q.getGameProfile().getName(), lider.getGameProfile().getName());
        return true;
    }

    /** Quem encosta no rastro de um salto (até 5 blocos da linha) entra junto. */
    private static void tocarRastros(net.minecraft.server.MinecraftServer server) {
        ServerLevel l = server.getLevel(SpaceBodies.SPACE);
        if (l == null) return;
        for (var e : new java.util.ArrayList<>(SALTOS.entrySet())) {
            Salto s = e.getValue();
            if (s.lider != null) continue;
            ServerPlayer lider = server.getPlayerList().getPlayer(e.getKey());
            if (lider == null) continue;
            Vec3 a = s.inicio, b = s.ponta(l.getGameTime());
            for (ServerPlayer q : l.players()) {
                if (q == lider || ativo(q) || l.getGameTime() - SAIU.getOrDefault(q.getUUID(), -10000L) < 200) continue;
                Vec3 ab = b.subtract(a), aq = q.position().add(0, 0.9, 0).subtract(a);
                double t = Math.max(0, Math.min(1, aq.dot(ab) / Math.max(1e-6, ab.lengthSqr())));
                if (a.add(ab.scale(t)).distanceToSqr(q.position().add(0, 0.9, 0)) < 25) juntar(q, lider, s);
            }
        }
    }

    /**
     * 1.8.4: quem voa no mesmo hiperespaço se vê: cada um recebe a lista dos outros do grupo (o líder e quem entrou
     * junto) e o lugar de cada um na fila; o cliente desenha os outros ao lado, dentro do túnel.
     */
    private static void avisarJuntos(net.minecraft.server.MinecraftServer server) {
        Map<UUID, java.util.List<UUID>> grupos = new HashMap<>();
        for (var e : SALTOS.entrySet()) if (e.getValue().lider != null && SALTOS.containsKey(e.getValue().lider))
            grupos.computeIfAbsent(e.getValue().lider, k -> new java.util.ArrayList<>(java.util.List.of(k))).add(e.getKey());
        for (var g : grupos.values()) {
            int n = g.size();
            UUID[] ids = g.toArray(new UUID[0]);
            String[] nomes = new String[n];
            int[] filas = new int[n], cores = new int[n], ents = new int[n];
            for (int i = 0; i < n; i++) {
                ServerPlayer q = server.getPlayerList().getPlayer(ids[i]);
                Salto s = SALTOS.get(ids[i]);
                nomes[i] = q == null ? "" : q.getGameProfile().getName();
                filas[i] = s == null || s.lider == null ? 0 : s.fila;
                cores[i] = s == null ? 0xFFFFFF : s.cor;
                ents[i] = q == null ? -1 : q.getId();
            }
            for (UUID u : g) {
                ServerPlayer q = server.getPlayerList().getPlayer(u);
                if (q != null) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> q), new Juntos(ids, nomes, filas, cores, ents));
            }
        }
    }

    /** Onde quem voa junto sai: atrás do líder, em fila, um pouco para os lados. */
    private static Vec3 atras(Vec3 fimLider, Vec3 dir, int fila) {
        Vec3 lado = dir.cross(new Vec3(0, 1, 0));
        if (lado.lengthSqr() < 1e-6) lado = new Vec3(1, 0, 0);
        lado = lado.normalize();
        return fimLider.subtract(dir.scale(4 + 3 * fila)).add(lado.scale((fila % 2 == 0 ? 1 : -1) * 2.5));
    }

    /** O líder saiu (ou caiu fora): todos que voavam junto saem atrás dele. */
    private static void sairSeguidores(net.minecraft.server.MinecraftServer server, UUID lider, Vec3 fimLider, Vec3 dir) {
        for (var e : new java.util.ArrayList<>(SALTOS.entrySet())) {
            Salto fs = e.getValue();
            if (!lider.equals(fs.lider)) continue;
            ServerPlayer q = server.getPlayerList().getPlayer(e.getKey());
            if (q == null) { SALTOS.remove(e.getKey()); continue; }
            sair(q, fs, atras(fimLider, dir, fs.fila), "seguindo");
        }
    }

    /**
     * 1.3.1: encerra o salto na hora, onde o corpo está (trocou de mundo pela Porta Estelar, morreu, comando de socorro).
     * Antes o servidor esquecia o salto sem avisar o cliente, e o túnel ficava aberto para sempre.
     */
    public static void cancelar(ServerPlayer p, String motivo) {
        Salto s = SALTOS.remove(p.getUUID());
        p.setInvisible(false);
        if (s != null) {
            long agora = p.serverLevel().getGameTime();
            double dist = Math.min(s.vel * (agora - s.t0), s.limite > 0 ? s.limite : Double.MAX_VALUE);
            if (s.lider == null) {
                ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> SpaceBodies.SPACE), new Rastro(p.getId(), s.inicio, s.dir, s.vel, s.t0, s.cor, dist));
                sairSeguidores(p.server, p.getUUID(), s.inicio.add(s.dir.scale(dist)), s.dir);
            }
            LanternaMod.LOGGER.info("Lanterna: o salto de {} foi encerrado ({})", p.getGameProfile().getName(), motivo);
        }
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Estado(false, 0, "!reset"));
    }

    /** Pelo mapa: seguir um jogador (nome vazio = parar de seguir). */
    public static void seguir(ServerPlayer q, String nome) {
        if (nome == null || nome.isEmpty()) {
            if (SEGUINDO.remove(q.getUUID()) != null) q.displayClientMessage(Component.translatable("hiper.lanterna.seguir_parou"), true);
            return;
        }
        ServerPlayer l = q.server.getPlayerList().getPlayerByName(nome);
        if (l == null || l == q) { q.displayClientMessage(Component.translatable("hiper.lanterna.seguir_nao"), true); return; }
        SEGUINDO.put(q.getUUID(), l.getUUID());
        q.displayClientMessage(Component.translatable("hiper.lanterna.seguir_ok", l.getDisplayName()).withStyle(ChatFormatting.AQUA), true);
        l.displayClientMessage(Component.translatable("hiper.lanterna.seguido", q.getDisplayName()).withStyle(ChatFormatting.AQUA), true);
        Salto ls = SALTOS.get(l.getUUID());
        if (ls != null) juntar(q, l, ls);
    }

    /** Tenta sair (só no espaço vazio). */
    static void sair(ServerPlayer p, Salto s, Vec3 onde, String motivo) {
        ServerLevel l = p.serverLevel();
        var borda = l.getWorldBorder();
        double x = Math.max(borda.getMinX() + 32, Math.min(borda.getMaxX() - 32, onde.x));
        double z = Math.max(borda.getMinZ() + 32, Math.min(borda.getMaxZ() - 32, onde.z));
        double y = Math.max(-480, Math.min(1480, onde.y));
        Vec3 fim = new Vec3(x, y, z);
        // 2.7.6: saindo enquanto outro do grupo continua no túnel, sai para o lado, fora do tubo de energia dele
        // (antes saía em cima da linha do outro e o rastro puxava de volta para dentro)
        boolean outroContinua = s.lider != null && SALTOS.containsKey(s.lider);
        if (!outroContinua) for (Salto o : SALTOS.values()) if (o != s && p.getUUID().equals(o.lider)) outroContinua = true;
        if (outroContinua) {
            Vec3 lado = s.dir.cross(new Vec3(0, 1, 0));
            if (lado.lengthSqr() < 1e-6) lado = new Vec3(1, 0, 0);
            fim = fim.add(lado.normalize().scale(16));
        }
        SAIU.put(p.getUUID(), l.getGameTime());
        SALTOS.remove(p.getUUID());
        p.setInvisible(false);
        p.teleportTo(l, fim.x, fim.y, fim.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        l.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2f, 0.7f);
        double dist = fim.distanceTo(s.inicio);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Estado(false, dist, null));
        if (s.lider == null) ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> l.dimension()), new Rastro(p.getId(), s.inicio, s.dir, s.vel, s.t0, s.cor, dist));
        p.displayClientMessage(Component.translatable("hiper.lanterna.chegou", String.format("%,d", (long) dist)).withStyle(ChatFormatting.AQUA), true);
        LanternaMod.LOGGER.info("Lanterna: {} saiu do hiperespaço depois de {} blocos ({})", p.getGameProfile().getName(), (long) dist, motivo);
        if (s.lider == null) sairSeguidores(p.server, p.getUUID(), fim, s.dir);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        tickNaves(e.getServer());
        if (SALTOS.isEmpty()) return;
        if (e.getServer().getTickCount() % 2 == 0) tocarRastros(e.getServer());
        if (e.getServer().getTickCount() % 20 == 7) avisarJuntos(e.getServer());
        for (UUID id : new java.util.ArrayList<>(SALTOS.keySet())) {
            Salto s = SALTOS.get(id);
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(id);
            if (s == null) continue;
            if (p == null) { SALTOS.remove(id); continue; }
            if (!p.level().dimension().equals(SpaceBodies.SPACE)) { cancelar(p, "trocou de mundo"); continue; }
            long agora = p.level().getGameTime();
            if (s.lider != null) {
                // voando junto: o corpo fica guardado; com S, sai ali mesmo (atrás da ponta do líder, se for espaço vazio)
                if (p.position().distanceToSqr(s.inicio) > 4) p.teleportTo(p.serverLevel(), s.inicio.x, s.inicio.y, s.inicio.z, p.getYRot(), p.getXRot());
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance = 0;
                Salto ls = SALTOS.get(s.lider);
                if (ls == null) { cancelar(p, "o líder sumiu"); continue; }
                if (s.querSair) {
                    Vec3 onde = atras(ls.ponta(agora), ls.dir, s.fila);
                    if (dentroDe(onde) == null) sair(p, s, onde, "pedido");
                }
                continue;
            }
            Vec3 ponta = s.ponta(agora);
            // piloto automático: chegou perto do destino, sai ali (se não estiver dentro de nada)
            if (s.limite > 0 && s.vel * (agora - s.t0) >= s.limite) {
                Vec3 alvo = s.inicio.add(s.dir.scale(s.limite));
                if (dentroDe(alvo) == null) { sair(p, s, alvo, "piloto"); continue; }
                s.querSair = true;
            }
            // o corpo fica guardado no ponto de partida
            if (p.position().distanceToSqr(s.inicio) > 4) p.teleportTo(p.serverLevel(), s.inicio.x, s.inicio.y, s.inicio.z, p.getYRot(), p.getXRot());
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
        if (e.getEntity() instanceof ServerPlayer p && (ativo(p) || naNaveEmSalto(p))) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void trocouDeMundo(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && SALTOS.containsKey(p.getUUID())) cancelar(p, "trocou de mundo");
    }

    @SubscribeEvent
    public static void saiuDoJogo(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID u = e.getEntity().getUUID();
        SEGUINDO.remove(u);
        SEGUINDO.values().removeIf(u::equals);
        if (SALTOS.containsKey(u) && e.getEntity() instanceof ServerPlayer p) {
            Salto s = SALTOS.get(u);
            if (s.lider == null) sairSeguidores(p.server, u, s.ponta(p.level().getGameTime()), s.dir);
        }
        Salto s = SALTOS.remove(u);
        if (s != null) e.getEntity().setInvisible(false);
        for (Salto sn : NAVES.values()) sn.dentro.remove(e.getEntity().getUUID());
        if (naNaveEmSalto(e.getEntity())) e.getEntity().setInvisible(false);
    }

    // ===================== pacotes =====================

    /** 1.8.4: servidor → quem voa junto: todos do grupo (uuid, nome, lugar na fila, cor do anel). */
    public record Juntos(UUID[] ids, String[] nomes, int[] filas, int[] cores, int[] ents) {
        public static void encode(Juntos m, FriendlyByteBuf b) {
            b.writeVarInt(m.ids.length);
            for (int i = 0; i < m.ids.length; i++) { b.writeUUID(m.ids[i]); b.writeUtf(m.nomes[i], 32); b.writeVarInt(m.filas[i]); b.writeInt(m.cores[i]); b.writeVarInt(m.ents[i]); }
        }
        public static Juntos decode(FriendlyByteBuf b) {
            int n = Math.min(32, b.readVarInt());
            UUID[] ids = new UUID[n]; String[] nm = new String[n]; int[] f = new int[n], c = new int[n], en = new int[n];
            for (int i = 0; i < n; i++) { ids[i] = b.readUUID(); nm[i] = b.readUtf(32); f[i] = b.readVarInt(); c[i] = b.readInt(); en[i] = b.readVarInt(); }
            return new Juntos(ids, nm, f, c, en);
        }
        public static void handle(Juntos m, Supplier<NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.lanterna.client.flight.JuntosNoTunel.receber(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Cliente pede para entrar (com a direção e a velocidade do anel) ou sair. */
    public record Pedido(boolean entrar, double dx, double dy, double dz, double vel, double limite) {
        public static void encode(Pedido m, FriendlyByteBuf b) { b.writeBoolean(m.entrar); b.writeDouble(m.dx); b.writeDouble(m.dy); b.writeDouble(m.dz); b.writeDouble(m.vel); b.writeDouble(m.limite); }
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(b.readBoolean(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble()); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) { ctx.get().setPacketHandled(true); return; }
                if (m.entrar) Hiperespaco.entrar(p, new Vec3(m.dx, m.dy, m.dz), m.vel, m.limite);
                else {
                    Salto s = SALTOS.get(p.getUUID());
                    // 1.0.3: na nave, quem manda sair é o piloto (S), e sai a nave inteira
                    if (s == null && p.getVehicle() instanceof com.lanterna.naves.NaveEntity n && n.getControllingPassenger() == p) s = NAVES.get(n.getUUID());
                    if (s != null) s.querSair = true;
                }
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

    /** 1.3.1: pelo mapa, seguir um jogador (vazio = parar). */
    public record Seguir(String nome) {
        public static void encode(Seguir m, FriendlyByteBuf b) { b.writeUtf(m.nome, 32); }
        public static Seguir decode(FriendlyByteBuf b) { return new Seguir(b.readUtf(32)); }
        public static void handle(Seguir m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) Hiperespaco.seguir(p, m.nome);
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
