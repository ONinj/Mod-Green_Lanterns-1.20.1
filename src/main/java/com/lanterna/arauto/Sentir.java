package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.network.ModNetwork;
import com.lanterna.space.SpaceBodies;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 1.8.2: Sentir (Alt+F, só para Arautos): por 1 minuto o Arauto sente onde estão as sete entidades e os outros Arautos,
 * e eles aparecem no mapa estelar (J), andando ao vivo. Espera de 3 minutos depois que acaba.
 * <ul>
 *  <li>Entidade presa: na Fonte, debaixo do planeta da Tropa dela.</li>
 *  <li>Entidade com um Arauto: onde o Arauto está.</li>
 *  <li>Entidade vagando pelo espaço: onde ela está nadando agora.</li>
 *  <li>Os outros Arautos: onde estão (num planeta, aparece o planeta).</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Sentir {
    public static final int DURACAO = 60 * 20, ESPERA = 180 * 20;
    /** O planeta de cada Tropa (onde fica a Fonte com a entidade presa). */
    private static final String[] PLANETA = {"oa", "korugar", "ysmault", "okaara", "odym", "nok", "zamaron"};

    static void pedir(ServerPlayer p) {
        if (!Arautos.eArauto(p)) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.sentir_so_arauto").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        CompoundTag t = Arautos.tag(p);
        long agora = p.serverLevel().getGameTime();
        long falta = t.getLong("espera_sentir") - agora;
        if (falta > 0) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.espera", Component.translatable("arauto.lanterna.sentir"), (falta + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        t.putLong("sentir_ate", agora + DURACAO);
        t.putLong("espera_sentir", agora + DURACAO + ESPERA);
        p.displayClientMessage(Component.translatable("arauto.lanterna.sentir_inicio").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.6f);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 1.6f);
        enviar(p);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 11) return;
        CompoundTag t = Arautos.tag(p);
        if (!t.contains("sentir_ate")) return;
        if (p.serverLevel().getGameTime() >= t.getLong("sentir_ate")) {
            t.remove("sentir_ate");
            ModNetwork.sendTo(p, new Marcas(new int[0], new int[0], new double[0], new double[0], new String[0], 0));
            ModNetwork.sendTo(p, new Rastro(new int[0], new double[0], new double[0], new double[0], 0));
            return;
        }
        enviar(p);
    }

    /** Onde um jogador está, em coordenadas do espaço (num planeta: o planeta; na Terra: a Terra...). */
    public static Vec3 noEspaco(ServerPlayer q) {
        var dim = q.level().dimension();
        if (dim.equals(SpaceBodies.SPACE)) return q.position();
        if (dim.equals(Level.OVERWORLD)) return SpaceBodies.EARTH.center();
        if (dim.equals(com.lanterna.proibido.SetorProibido.ENTIDADES)) return com.lanterna.space.Setores.CENTRO;
        String fonte = com.lanterna.fonte.Fonte.fonteDe(q.level());
        if (fonte != null) { Tropa t = Arautos.tropa(fonte); if (t != null) return planeta(t); }
        SpaceBodies.Body b = SpaceBodies.bodyAt(dim, q.getX(), q.getZ());
        if (b != null) return b.center();
        if (com.lanterna.space.SpaceBodies.isPlanet(dim)) return com.lanterna.space.ProceduralPlanets.spacePointForRegion(q.getX(), q.getZ());
        return SpaceBodies.EARTH.center();
    }

    private static Vec3 planeta(Tropa t) {
        SpaceBodies.Body b = SpaceBodies.byId(PLANETA[t.ordinal()]);
        return b == null ? Vec3.ZERO : b.center();
    }

    /** As marcas: entidades (tipo 0 presa, 1 com Arauto, 2 vagando) e os outros Arautos (tipo 3). */
    static void enviar(ServerPlayer p) {
        ArautoDados d = Arautos.dados(p);
        long agora = p.server.overworld().getGameTime();
        List<int[]> info = new ArrayList<>();
        List<Vec3> pos = new ArrayList<>();
        List<String> nomes = new ArrayList<>();
        for (Tropa t : Tropa.values()) {
            String nome = t.nome;
            if (d.errante(nome)) { info.add(new int[]{2, t.ordinal()}); pos.add(PoderesArauto.ondeVaga(d, t, agora)); nomes.add(""); continue; }
            if (!d.livre(nome)) { info.add(new int[]{0, t.ordinal()}); pos.add(planeta(t)); nomes.add(""); continue; }
            var dono = d.arauto(nome);
            ServerPlayer q = dono == null ? null : p.server.getPlayerList().getPlayer(dono);
            if (q != null) { info.add(new int[]{1, t.ordinal()}); pos.add(noEspaco(q)); nomes.add(q.getGameProfile().getName()); }
        }
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            if (q == p || !Arautos.eArauto(q)) continue;
            Tropa t = Arautos.tropa(Arautos.de(q).get(0));
            info.add(new int[]{3, t == null ? 0 : t.ordinal()});
            pos.add(noEspaco(q));
            nomes.add(q.getGameProfile().getName());
        }
        int n = info.size();
        int[] tipos = new int[n], tropas = new int[n];
        double[] xs = new double[n], zs = new double[n];
        for (int i = 0; i < n; i++) { tipos[i] = info.get(i)[0]; tropas[i] = info.get(i)[1]; xs[i] = pos.get(i).x; zs[i] = pos.get(i).z; }
        int falta = (int) Math.max(0, Arautos.tag(p).getLong("sentir_ate") - p.serverLevel().getGameTime());
        rastro(p, falta);
        ModNetwork.sendTo(p, new Marcas(tipos, tropas, xs, zs, nomes.toArray(new String[0]), falta));
    }

    /**
     * 1.9.4: na Dimensão das Entidades, o Sentir mostra onde está a SUA entidade (só a da cor de que você é Arauto, a
     * mais perto de você): um feixe de luz na cor dela subindo do lugar e uma seta no alto da tela com a distância.
     */
    static void rastro(ServerPlayer p, int falta) {
        if (!p.level().dimension().equals(com.lanterna.proibido.SetorProibido.ENTIDADES)) return;
        List<Integer> tr = new ArrayList<>();
        List<Vec3> pos = new ArrayList<>();
        for (String nome : Arautos.de(p)) {
            Tropa t = Arautos.tropa(nome);
            if (t == null || !PoderesArauto.arautoDe(p, nome)) continue;
            Vec3 v = com.lanterna.proibido.EntidadesDimensao.maisPerto(p.server, t, p.position(), 1000);
            if (v == null) v = com.lanterna.proibido.EntidadesDimensao.centro(p.server, t);
            if (v == null) continue;
            tr.add(t.ordinal()); pos.add(v);
        }
        int n = tr.size();
        int[] a = new int[n]; double[] x = new double[n], y = new double[n], z = new double[n];
        for (int i = 0; i < n; i++) { a[i] = tr.get(i); x[i] = pos.get(i).x; y[i] = pos.get(i).y; z[i] = pos.get(i).z; }
        ModNetwork.sendTo(p, new Rastro(a, x, y, z, falta));
    }

    /** Servidor → cliente: onde está a entidade do Arauto na Dimensão (vazio = apagar). */
    public record Rastro(int[] tropas, double[] xs, double[] ys, double[] zs, int falta) {
        public static void encode(Rastro m, FriendlyByteBuf b) {
            b.writeVarInt(m.tropas.length);
            for (int i = 0; i < m.tropas.length; i++) { b.writeVarInt(m.tropas[i]); b.writeDouble(m.xs[i]); b.writeDouble(m.ys[i]); b.writeDouble(m.zs[i]); }
            b.writeVarInt(m.falta);
        }
        public static Rastro decode(FriendlyByteBuf b) {
            int n = Math.min(7, b.readVarInt());
            int[] t = new int[n]; double[] x = new double[n], y = new double[n], z = new double[n];
            for (int i = 0; i < n; i++) { t[i] = b.readVarInt(); x[i] = b.readDouble(); y[i] = b.readDouble(); z[i] = b.readDouble(); }
            return new Rastro(t, x, y, z, b.readVarInt());
        }
        public static void handle(Rastro m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.RastroDimensao.receber(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor → cliente: as marcas do Sentir (vazio = acabou) e quanto tempo falta (ticks). */
    public record Marcas(int[] tipos, int[] tropas, double[] xs, double[] zs, String[] nomes, int falta) {
        public static void encode(Marcas m, FriendlyByteBuf b) {
            b.writeVarInt(m.tipos.length);
            for (int i = 0; i < m.tipos.length; i++) {
                b.writeVarInt(m.tipos[i]); b.writeVarInt(m.tropas[i]); b.writeDouble(m.xs[i]); b.writeDouble(m.zs[i]); b.writeUtf(m.nomes[i], 40);
            }
            b.writeVarInt(m.falta);
        }
        public static Marcas decode(FriendlyByteBuf b) {
            int n = Math.min(64, b.readVarInt());
            int[] t = new int[n], tr = new int[n]; double[] x = new double[n], z = new double[n]; String[] nm = new String[n];
            for (int i = 0; i < n; i++) { t[i] = b.readVarInt(); tr[i] = b.readVarInt(); x[i] = b.readDouble(); z[i] = b.readDouble(); nm[i] = b.readUtf(40); }
            return new Marcas(t, tr, x, z, nm, b.readVarInt());
        }
        public static void handle(Marcas m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.SentirCliente.receber(m));
            ctx.get().setPacketHandled(true);
        }
    }

    private Sentir() {}
}
