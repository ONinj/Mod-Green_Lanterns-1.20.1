package com.lanterna.space;

import com.lanterna.LanternaMod;
import com.lanterna.lore.PlanetLore;
import com.lanterna.necron.LinhaCorrompida;
import com.lanterna.necron.Queda;
import com.lanterna.power.EquipmentHelper;
import com.lanterna.item.PowerRingItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 1.1 (saga do Parallax): os setores do universo.
 *
 * O espaço é dividido numa grade de setores de 100 mil blocos (a Terra fica no meio do Setor 2814; cada planeta de
 * Tropa fica sozinho no seu setor). Quando quem usa um anel entra num setor novo, o anel avisa na tela:
 *  - o número do setor (a Terra fica no Setor 2814);
 *  - de quem é: da Tropa do jogador, de outra Tropa (o setor onde fica um planeta de Tropa), não
 *    conquistado, morto (o de Ryut, o de uma Tropa que caiu na saga do Necron e alguns perdidos pelo universo);
 *  - ou o Setor Proibido: o único, no centro do universo (1.8.0: depois de todos os planetas, ~600 mil blocos), onde fica o portal da
 *    Dimensão das Entidades.
 * O aviso só aparece depois de 1 s parado no setor (na hiperpropulsão os setores passam rápido demais).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Setores {
    public static final int TAMANHO = 100_000;
    /**
     * 1.8.0: o raio da poeira cósmica do Setor Proibido (uma galáxia redonda de uns 20 mil blocos, com o portão da
     * Dimensão das Entidades no meio).
     */
    public static final double RAIO_PROIBIDO = 10_000;
    /**
     * O centro do universo: o Setor Proibido. 1.8.0: fica longe de todos os planetas da saga. Pega o quadrado que
     * cobre todos os planetas (Terra, Tropas, lendários...), a ponta dele mais longe da Terra, e a poeira começa 200
     * blocos depois dessa ponta (o portão fica no meio da poeira, uns 600 mil blocos da Terra).
     */
    public static final Vec3 CENTRO = calcularCentro();

    private static Vec3 calcularCentro() {
        double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z0 = Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
        for (SpaceBodies.Body b : SpaceBodies.TODOS) {
            x0 = Math.min(x0, b.center().x - b.radius()); x1 = Math.max(x1, b.center().x + b.radius());
            z0 = Math.min(z0, b.center().z - b.radius()); z1 = Math.max(z1, b.center().z + b.radius());
        }
        Vec3 terra = SpaceBodies.EARTH.center(), ponta = null;
        for (double x : new double[]{x0, x1}) for (double z : new double[]{z0, z1}) {
            Vec3 c = new Vec3(x, 0, z);
            if (ponta == null || c.distanceToSqr(terra.x, 0, terra.z) > ponta.distanceToSqr(terra.x, 0, terra.z)) ponta = c;
        }
        // para fora do quadrado, na diagonal
        double sx = Math.signum(ponta.x - (x0 + x1) / 2), sz = Math.signum(ponta.z - (z0 + z1) / 2);
        double d = (200 + RAIO_PROIBIDO) / Math.sqrt(2);
        return new Vec3(Math.round(ponta.x + sx * d), 0, Math.round(ponta.z + sz * d));
    }
    private static final int NUMERO_TERRA = 2814, LADO = 121;   // números únicos num quadrado de 121x121 setores

    public enum Tipo { TROPA, NAO_CONQUISTADO, MORTO, PROIBIDO }

    /** Um setor: número, tipo e (se for de Tropa ou morto por uma Tropa) a Tropa. */
    public record Setor(int sx, int sz, int numero, Tipo tipo, String tropa) {
        long chave() { return ((long) sx << 32) ^ (sz & 0xffffffffL); }
    }

    /** Os planetas que dão território (o da Terra é da Tropa Verde, como nos quadrinhos). */
    private record Base(String corpo, String tropa, PlanetLore lore) {}
    private static final Base[] BASES = {
            new Base("earth", "green", null),
            new Base("oa", "green", PlanetLore.OA),
            new Base("mogo", "green", PlanetLore.OA),
            new Base("korugar", "yellow", PlanetLore.KORUGAR),
            new Base("hanks", "yellow", PlanetLore.KORUGAR),
            new Base("ysmault", "red", PlanetLore.YSMAULT),
            new Base("odym", "blue", PlanetLore.ODYM),
            new Base("zamaron", "violet", PlanetLore.ZAMARON),
            new Base("nok", "indigo", PlanetLore.NOK),
            new Base("okaara", "orange", PlanetLore.OKAARA),
            new Base("ryut", "black", PlanetLore.RYUT),
    };

    public static int coord(double v) { return (int) Math.floor((v + TAMANHO / 2.0) / TAMANHO); }   // a Terra fica no meio do setor dela

    public static int numero(int sx, int sz) {
        int n = Math.floorMod(sx + 60, LADO) * LADO + Math.floorMod(sz + 60, LADO);
        int terra = 60 * LADO + 60;
        return Math.floorMod(n - terra + NUMERO_TERRA - 1, LADO * LADO) + 1;
    }

    public static Setor em(MinecraftServer s, double x, double z) {
        int sx = coord(x), sz = coord(z);
        int num = numero(sx, sz);
        if (sx == coord(CENTRO.x) && sz == coord(CENTRO.z)) return new Setor(sx, sz, num, Tipo.PROIBIDO, "");
        // de quem é: o planeta de Tropa que fica neste setor
        Base dona = null;
        double melhor = Double.MAX_VALUE;
        double cx = sx * (double) TAMANHO, cz = sz * (double) TAMANHO;
        for (Base b : BASES) {
            SpaceBodies.Body corpo = corpo(b.corpo);
            if (corpo == null) continue;
            Vec3 c = corpo.center();
            if (coord(c.x) != sx || coord(c.z) != sz) continue;
            double d = Math.hypot(c.x - cx, c.z - cz);
            if (d < melhor) { melhor = d; dona = b; }
        }
        if (dona != null) {
            if (morta(s, dona)) return new Setor(sx, sz, num, Tipo.MORTO, dona.tropa);
            return new Setor(sx, sz, num, Tipo.TROPA, dona.tropa);
        }
        // pelo universo, alguns setores estão mortos há muito tempo (um em cada seis, longe das Tropas)
        if (Math.floorMod(hash(sx, sz), 6) == 0) return new Setor(sx, sz, num, Tipo.MORTO, "");
        return new Setor(sx, sz, num, Tipo.NAO_CONQUISTADO, "");
    }

    /** A Tropa desse território caiu (Ryut sempre está morto; as que caíram na saga do Necron). */
    private static boolean morta(MinecraftServer s, Base b) {
        if ("black".equals(b.tropa)) return true;
        if (b.lore == null) return false;
        if (s == null) return false;
        return Queda.caida(s, b.lore) || LinhaCorrompida.venceu(s);
    }

    private static SpaceBodies.Body corpo(String id) {
        for (SpaceBodies.Body b : SpaceBodies.BODIES) if (b.id().equals(id)) return b;
        return null;
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return h ^ (h >>> 15);
    }

    // ===================== o aviso do anel =====================

    private static final Map<UUID, Long> ULTIMO = new ConcurrentHashMap<>(), VISTO = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        if (!p.level().dimension().equals(SpaceBodies.SPACE)) { VISTO.remove(p.getUUID()); ULTIMO.remove(p.getUUID()); return; }
        ItemStack anel = EquipmentHelper.ring(p);
        if (anel.isEmpty()) return;
        Setor st = em(p.server, p.getX(), p.getZ());
        long k = st.chave();
        Long antes = ULTIMO.put(p.getUUID(), k);
        // só avisa depois de 1 s no mesmo setor, e só uma vez por setor
        if (antes == null || antes != k) return;
        Long visto = VISTO.get(p.getUUID());
        if (visto != null && visto == k) return;
        VISTO.put(p.getUUID(), k);
        avisar(p, st, PowerRingItem.getCorps(anel).getPath());
    }

    private static void avisar(ServerPlayer p, Setor st, String minhaTropa) {
        Component titulo, sub;
        int cor;
        switch (st.tipo) {
            case PROIBIDO -> {
                titulo = Component.translatable("setor.lanterna.proibido").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
                sub = Component.translatable("setor.lanterna.proibido_sub", st.numero).withStyle(ChatFormatting.RED);
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
                p.connection.send(new ClientboundSetTitleTextPacket(titulo));
                p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
                return;
            }
            case TROPA -> {
                cor = com.lanterna.corps.BuiltinCorps.colorOf(LanternaMod.id(st.tropa));
                Component nome = Component.translatable("corps.lanterna." + st.tropa);
                sub = st.tropa.equals(minhaTropa) ? Component.translatable("setor.lanterna.sua_tropa", nome)
                        : Component.translatable("setor.lanterna.outra_tropa", nome);
            }
            case MORTO -> {
                cor = 0x8A8A9A;
                sub = st.tropa.isEmpty() || "black".equals(st.tropa) ? Component.translatable("setor.lanterna.morto")
                        : Component.translatable("setor.lanterna.morto_tropa", Component.translatable("corps.lanterna." + st.tropa));
            }
            default -> {
                cor = 0xCFCFCF;
                sub = Component.translatable("setor.lanterna.nao_conquistado");
            }
        }
        final int c = cor;
        titulo = Component.translatable("setor.lanterna.titulo", st.numero).withStyle(s -> s.withColor(c));
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        p.connection.send(new ClientboundSetSubtitleTextPacket(titulo.copy().append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(sub.copy().withStyle(s -> s.withColor(c)))));
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        ULTIMO.remove(e.getEntity().getUUID());
        VISTO.remove(e.getEntity().getUUID());
    }

    private Setores() {}
}
