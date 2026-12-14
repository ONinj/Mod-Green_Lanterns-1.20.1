package com.lanterna.guilda;

import com.lanterna.LanternaMod;
import com.lanterna.network.ModNetwork;
import com.lanterna.space.SpaceBodies;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import java.util.*;
import java.util.function.Supplier;

/**
 * 2.10.0: o menu da guilda (Alt+U ou /guild menu): os membros (online há quanto tempo e em que planeta, ou visto pela
 * última vez há quanto tempo), o baú compartilhado e o ranking de poder das guildas do servidor (/guild ranking).
 *
 * Poder: cada planeta conquistado vale 50 mil; cada Conversor de Luz 15 mil, Gerador Emocional 40 mil e Mineradora
 * 30 mil nos planetas da guilda; cada tropa (de defesa nos planetas ou de ataque guardada) 2 mil.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuildaMenu {
    public static final long PLANETA = 50_000, CONVERSOR = 15_000, GERADOR = 40_000, MINERADORA = 30_000, TROPA = 2_000;
    private static final Map<UUID, Long> ENTROU = new HashMap<>();

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        ENTROU.put(e.getEntity().getUUID(), System.currentTimeMillis());
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        ENTROU.remove(e.getEntity().getUUID());
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Guildas gs = Guildas.get(p.server);
        Guilda g = gs.daJogador(p.getUUID());
        if (g != null) { g.visto.put(p.getUUID(), System.currentTimeMillis()); gs.setDirty(); }
    }

    public static long poder(MinecraftServer s, Guildas gs, Guilda g) {
        long total = g.ataque * TROPA;
        for (Conquista c : gs.planetasDe(g.id)) {
            int[] m = Maquinas.doPlaneta(s, c.planeta);
            total += PLANETA + m[0] * CONVERSOR + m[1] * GERADOR + m[2] * MINERADORA + (long) c.defesa * TROPA;
        }
        return total;
    }

    private static Component ondeEsta(ServerPlayer p) {
        if (com.lanterna.space.Hiperespaco.ativo(p)) return Component.translatable("guilda.lanterna.menu.indefinido");
        if (p.level().dimension().equals(SpaceBodies.SPACE)) return Component.translatable("guilda.lanterna.menu.espaco");
        SpaceBodies.Body b = SpaceBodies.bodyAt(p.level().dimension(), p.getX(), p.getZ());
        return b != null ? b.displayName() : Component.translatable("guilda.lanterna.menu.indefinido");
    }

    /** Monta e manda o menu (aba: 0 membros, 1 ranking). */
    public static void abrir(ServerPlayer p, int aba) {
        MinecraftServer s = p.server;
        Guildas gs = Guildas.get(s);
        Guilda g = gs.daJogador(p.getUUID());
        long agora = System.currentTimeMillis();
        List<Pacote.Membro> membros = new ArrayList<>();
        if (g != null) for (var e : g.membros.entrySet()) {
            ServerPlayer q = s.getPlayerList().getPlayer(e.getKey());
            if (q != null) membros.add(new Pacote.Membro(e.getValue(), e.getKey().equals(g.dono), true,
                    agora - ENTROU.getOrDefault(q.getUUID(), agora), Component.Serializer.toJson(ondeEsta(q))));
            else membros.add(new Pacote.Membro(e.getValue(), e.getKey().equals(g.dono), false,
                    g.visto.containsKey(e.getKey()) ? agora - g.visto.get(e.getKey()) : -1, ""));
        }
        membros.sort(Comparator.comparing((Pacote.Membro m) -> !m.online()).thenComparing(Pacote.Membro::tempo));
        List<Pacote.Linha> ranking = new ArrayList<>();
        for (Guilda x : gs.guildas.values()) {
            if (x.npc) continue;
            int on = 0;
            for (UUID u : x.membros.keySet()) if (s.getPlayerList().getPlayer(u) != null) on++;
            ranking.add(new Pacote.Linha(x.nome, x.cor(), poder(s, gs, x), x.membros.size(), on, gs.planetasDe(x.id).size(), g != null && x.id.equals(g.id)));
        }
        ranking.sort(Comparator.comparingLong(Pacote.Linha::pontos).reversed());
        ModNetwork.sendTo(p, new Pacote(aba, g == null ? "" : g.nome, g == null ? 0x8A98A4 : g.cor(), g == null ? 0 : poder(s, gs, g),
                g == null ? 0 : gs.planetasDe(g.id).size(), g == null ? 0 : g.ataque, g == null ? 0 : gs.maxAtaque(g),
                g == null ? "" : Component.Serializer.toJson(GuildaBonus.texto(GuildaBonus.fator(s, p))), membros, ranking));
    }

    public static void abrirBau(ServerPlayer p) {
        Guildas gs = Guildas.get(p.server);
        Guilda g = gs.daJogador(p.getUUID());
        if (g == null) {
            p.displayClientMessage(Component.translatable("guilda.lanterna.precisa_guilda"), true);
            return;
        }
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Bau(id, inv, g, gs), Component.translatable("guilda.lanterna.menu.bau_titulo", Guilda.exibir(g.nome))));
    }

    /** O baú compartilhado: um baú de 6 fileiras ligado à guilda; todos os membros veem o mesmo. */
    static final class Bau extends ChestMenu {
        private final Guildas gs;
        private final Guilda g;

        Bau(int id, Inventory inv, Guilda g, Guildas gs) {
            super(MenuType.GENERIC_9x6, id, inv, g.bau, 6);
            this.g = g;
            this.gs = gs;
        }

        @Override
        public boolean stillValid(Player p) { return g.membros.containsKey(p.getUUID()); }

        @Override
        public void broadcastChanges() {
            super.broadcastChanges();
            gs.setDirty();
        }
    }

    // ===================== Pacotes =====================

    /** Cliente -> servidor: 0 = membros, 1 = ranking, 2 = abrir o baú. */
    public record Pedido(int o) {
        public static void encode(Pedido m, FriendlyByteBuf b) { b.writeVarInt(m.o); }
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(b.readVarInt()); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) return;
                if (m.o == 2) abrirBau(p); else abrir(p, m.o);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record Pacote(int aba, String nome, int cor, long pontos, int planetas, int ataque, int maxAtaque, String bonusJson, List<Membro> membros, List<Linha> ranking) {
        public record Membro(String nome, boolean dono, boolean online, long tempo, String ondeJson) {}
        public record Linha(String nome, int cor, long pontos, int membros, int online, int planetas, boolean minha) {}

        public static void encode(Pacote m, FriendlyByteBuf b) {
            b.writeVarInt(m.aba); b.writeUtf(m.nome); b.writeInt(m.cor); b.writeVarLong(m.pontos); b.writeVarInt(m.planetas);
            b.writeVarInt(m.ataque); b.writeVarInt(m.maxAtaque); b.writeUtf(m.bonusJson, 4096);
            b.writeVarInt(m.membros.size());
            for (Membro x : m.membros) { b.writeUtf(x.nome); b.writeBoolean(x.dono); b.writeBoolean(x.online); b.writeLong(x.tempo); b.writeUtf(x.ondeJson, 4096); }
            b.writeVarInt(m.ranking.size());
            for (Linha x : m.ranking) { b.writeUtf(x.nome); b.writeInt(x.cor); b.writeVarLong(x.pontos); b.writeVarInt(x.membros); b.writeVarInt(x.online); b.writeVarInt(x.planetas); b.writeBoolean(x.minha); }
        }

        public static Pacote decode(FriendlyByteBuf b) {
            int aba = b.readVarInt(); String nome = b.readUtf(); int cor = b.readInt(); long pts = b.readVarLong(); int pl = b.readVarInt();
            int at = b.readVarInt(), mx = b.readVarInt(); String bj = b.readUtf(4096);
            int n = b.readVarInt();
            List<Membro> ms = new ArrayList<>();
            for (int i = 0; i < n; i++) ms.add(new Membro(b.readUtf(), b.readBoolean(), b.readBoolean(), b.readLong(), b.readUtf(4096)));
            int k = b.readVarInt();
            List<Linha> rk = new ArrayList<>();
            for (int i = 0; i < k; i++) rk.add(new Linha(b.readUtf(), b.readInt(), b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean()));
            return new Pacote(aba, nome, cor, pts, pl, at, mx, bj, ms, rk);
        }

        public static void handle(Pacote m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.guilda.GuildaMenuScreen.abrir(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    private GuildaMenu() {}
}
