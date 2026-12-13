package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.especies.Especie;
import com.lanterna.especies.LanternaEntity;
import com.lanterna.guilda.Conquistas;
import com.lanterna.lendarios.Lendarios;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 2.7.0: o mundo depois do "Dominar Tudo".
 *
 * Quando o Parallax escolhe dominar, as Baterias Centrais das seis Tropas que ele drenou ficam QUEBRADAS:
 *  · a Bateria do planeta aparece partida (sem o bojo de cima, o vidro do meio estourado, apagada);
 *  · o portal da dimensão da Bateria não deixa ninguém entrar;
 *  · nenhum Lanterna daquela Tropa nasce mais (nem nas cidades, nem nas patrulhas) — só os remanescentes
 *    escondidos nos planetas com guilda (TropasNpc) e os que as missões chamam.
 * Uma Bateria quebrada pode ser reconstruída (2.8.0). Fica salvo no mundo (marca "bateria:quebrada:<tropa>").
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Dominio {
    public static final String QUEBRADA = "bateria:quebrada:";
    /** As seis Tropas que o Parallax drena (a dele, a Amarela, fica de pé). */
    public static final String[] TROPAS = {"red", "orange", "green", "blue", "indigo", "violet"};

    /** No cliente: as Tropas (id em inglês) com a Bateria quebrada, para o modelo. */
    public static final Set<String> CLIENTE = new HashSet<>();

    public static boolean quebrada(MinecraftServer s, String tropa) { return s != null && LoreWorldData.get(s).siteBuilt(QUEBRADA + tropa); }

    public static boolean quebrada(MinecraftServer s, BuiltinCorps c) { return c != null && quebrada(s, c.id().getPath()); }

    public static List<String> quebradas(MinecraftServer s) {
        List<String> l = new ArrayList<>();
        for (String t : TROPAS) if (quebrada(s, t)) l.add(t);
        return l;
    }

    /** O Parallax escolheu dominar: as Baterias drenadas se partem. */
    public static void aoDominar(MinecraftServer s) {
        for (String t : TROPAS) quebrar(s, t, false);
        for (ServerPlayer q : s.getPlayerList().getPlayers())
            q.sendSystemMessage(Component.translatable("dominio.lanterna.quebraram").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        sync(s, null);
    }

    public static void quebrar(MinecraftServer s, String tropa, boolean avisar) {
        LoreWorldData.get(s).markSite(QUEBRADA + tropa);
        // os Lanternas daquela Tropa que estão nos mundos somem (a luz deles se apagou)
        for (var l : s.getAllLevels())
            for (var e : l.getEntities().getAll())
                if (e instanceof LanternaEntity le && apaga(le) && le.tropa() != null && le.tropa().id().getPath().equals(tropa)) le.discard();
        if (avisar) sync(s, null);
        LanternaMod.LOGGER.info("Lanterna: Bateria Central {} quebrada", tropa);
    }

    /** 2.8.0: reconstruída. */
    public static void consertar(MinecraftServer s, String tropa) {
        LoreWorldData.get(s).resetSite(QUEBRADA + tropa);
        sync(s, null);
    }

    /** Este Lanterna deve sumir se a Tropa dele caiu? (os das missões, das guildas e os lendários ficam) */
    private static boolean apaga(LanternaEntity e) {
        if (e.papel() != Especie.Papel.LANTERNA) return false;
        for (String t : e.getTags()) if (t.startsWith("lanterna_")) return false;
        var d = e.getPersistentData();
        return !d.contains(Conquistas.TAG_GUILDA) && !d.contains(Lendarios.TAG);
    }

    @SubscribeEvent
    public static void aoEntrar(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof LanternaEntity le)) return;
        var s = e.getLevel().getServer();
        BuiltinCorps c = le.tropa();
        if (c == null || !quebrada(s, c) || !apaga(le)) return;
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void aoLogar(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p.server, p);
    }

    /** No cliente: quem é o Parallax do servidor (para a skin do eco). */
    public static String[] DONO_CLIENTE = {"", "", "", ""};

    static void sync(MinecraftServer s, ServerPlayer so) {
        var d = EcoParallax.dono(s);
        Pacote m = new Pacote(quebradas(s), d == null ? "" : d.id.toString(), d == null ? "" : d.nome, d == null ? "" : d.skin, d == null ? "" : d.assinatura,
                EcoParallax.nomeParallax(s));
        if (so != null) ModNetwork.sendTo(so, m);
        else if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), m);
    }

    public record Pacote(List<String> tropas, String dono, String nome, String skin, String assinatura, String parallax) {
        public static void encode(Pacote m, FriendlyByteBuf b) {
            b.writeVarInt(m.tropas.size());
            for (String t : m.tropas) b.writeUtf(t, 16);
            b.writeUtf(m.dono); b.writeUtf(m.nome); b.writeUtf(m.skin, 32767); b.writeUtf(m.assinatura, 32767); b.writeUtf(m.parallax);
        }

        public static Pacote decode(FriendlyByteBuf b) {
            int n = b.readVarInt();
            List<String> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(b.readUtf(16));
            return new Pacote(l, b.readUtf(), b.readUtf(), b.readUtf(32767), b.readUtf(32767), b.readUtf());
        }

        public static void handle(Pacote m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> { CLIENTE.clear(); CLIENTE.addAll(m.tropas); DONO_CLIENTE = new String[]{m.dono, m.nome, m.skin, m.assinatura};
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.lanterna.client.NomeParallax.definir(m.parallax)); });
            ctx.get().setPacketHandled(true);
        }
    }

    /** O Parallax que escolheu dominar (pode invadir sozinho, sem guilda). */
    public static boolean parallaxDominante(ServerPlayer p) {
        return "dominar".equals(NoiteFinal.final_(p)) && com.lanterna.arauto.PoderesArauto.arautoDe(p, "amarelo");
    }

    private Dominio() {}
}
