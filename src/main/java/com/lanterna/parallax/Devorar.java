package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.FormaVerdadeira;
import com.lanterna.arauto.Fusao;
import com.lanterna.guilda.Conquista;
import com.lanterna.guilda.Conquistas;
import com.lanterna.guilda.Guildas;
import com.lanterna.network.ModNetwork;
import com.lanterna.space.ProceduralPlanets;
import com.lanterna.space.SpaceBodies;
import com.lanterna.space.SpaceTravel;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;
import java.util.function.Supplier;

/**
 * 2.10.0: o Parallax devora um planeta (Alt+Z). Só o Parallax na Forma Verdadeira, fundido com ele ou que escolheu
 * dominar tudo. Fica só a cabeça; a fumaça negra envolve o planeta, ele encolhe e some do servidor para sempre.
 * 5 s num planeta livre; 10 s num planeta de guilda ou de Tropa (os Lanternas de lá atiram, sem efeito).
 * Não podem ser devorados: a Terra, os planetas das Tropas e os dos lendários (só os planetas gerados podem).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID)
public final class Devorar {
    public static final int NORMAL = 100, GUILDA = 200, ESPERA = 20 * 60 * 5, ALCANCE = 2500;

    private record Ativo(String planeta, Vec3 onde, int total, boolean guilda) {}
    private static final Map<UUID, int[]> TEMPO = new HashMap<>();
    private static final Map<UUID, Ativo> ATIVOS = new HashMap<>();

    public static boolean pode(ServerPlayer p) {
        return "amarelo".equals(FormaVerdadeira.ativa(p))
                && (Fusao.fundido(p, "amarelo") || Dominio.parallaxDominante(p) || liberado(p));
    }

    /** 2.8.1: liberado por comando de operador (vale para qualquer Arauto do Parallax na Forma Verdadeira). */
    public static boolean liberado(ServerPlayer p) { return p.getPersistentData().getBoolean("lanterna_devorar_liberado"); }

    public static int alternar(ServerPlayer p) {
        boolean novo = !liberado(p);
        p.getPersistentData().putBoolean("lanterna_devorar_liberado", novo);
        p.sendSystemMessage(Component.translatable(novo ? "devorar.lanterna.cmd_on" : "devorar.lanterna.cmd_off")
                .withStyle(novo ? ChatFormatting.GREEN : ChatFormatting.RED));
        return 1;
    }

    /** Alt+Z. */
    public static void pedir(ServerPlayer p) {
        if (ATIVOS.containsKey(p.getUUID())) return;
        if (!pode(p)) { msg(p, "devorar.lanterna.nao_pode"); return; }
        if (!p.level().dimension().equals(SpaceBodies.SPACE)) { msg(p, "devorar.lanterna.so_espaco"); return; }
        long agora = p.server.overworld().getGameTime();
        long ultimo = p.getPersistentData().getLong("lanterna_devorou");
        if (ultimo > 0 && agora - ultimo < ESPERA) {
            p.displayClientMessage(Component.translatable("devorar.lanterna.espera", (ESPERA - (agora - ultimo)) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        SpaceBodies.Body alvo = null;
        double melhor = Double.MAX_VALUE;
        for (SpaceBodies.Body b : SpaceBodies.near(p.position(), 1)) {
            if (b == SpaceBodies.SUN) continue;
            double gap = b.center().distanceTo(p.position()) - b.radius();
            if (gap < melhor) { melhor = gap; alvo = b; }
        }
        if (alvo == null || melhor > ALCANCE) { msg(p, "devorar.lanterna.longe"); return; }
        if (alvo.procedural() == null || alvo.lendario()) {
            p.displayClientMessage(Component.translatable("devorar.lanterna.proibido", alvo.displayName()).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        boolean guilda = Guildas.get(p.server).conquistas.containsKey(alvo.id());
        // a forma não entra no planeta: se estiver perto demais, recua
        Vec3 fora = p.position().subtract(alvo.center());
        double minimo = alvo.radius() + 60;
        Vec3 onde = fora.length() < minimo ? alvo.center().add(fora.normalize().scale(minimo)) : p.position();
        p.teleportTo(onde.x, onde.y, onde.z);
        Ativo a = new Ativo(alvo.id(), onde, guilda ? GUILDA : NORMAL, guilda);
        ATIVOS.put(p.getUUID(), a);
        TEMPO.put(p.getUUID(), new int[]{0});
        enviar(new Cena(p.getId(), alvo.id(), a.total, guilda, true));
        p.level().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3f, 0.5f);
        p.displayClientMessage(Component.translatable("devorar.lanterna.comecou", alvo.displayName()).withStyle(ChatFormatting.GOLD), true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Ativo a = ATIVOS.get(p.getUUID());
        if (a == null) return;
        if (!p.isAlive() || !p.level().dimension().equals(SpaceBodies.SPACE) || !"amarelo".equals(FormaVerdadeira.ativa(p))) {
            cancelar(p);
            return;
        }
        // parado na frente do planeta enquanto come
        p.setDeltaMovement(Vec3.ZERO);
        if (p.position().distanceToSqr(a.onde) > 4) p.teleportTo(a.onde.x, a.onde.y, a.onde.z);
        int t = ++TEMPO.get(p.getUUID())[0];
        if (t % 20 == 0) p.level().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2f, 0.6f);
        if (t >= a.total) terminar(p, a);
    }

    private static void cancelar(ServerPlayer p) {
        Ativo a = ATIVOS.remove(p.getUUID());
        TEMPO.remove(p.getUUID());
        if (a != null) enviar(new Cena(p.getId(), a.planeta, 0, false, false));
    }

    private static void terminar(ServerPlayer p, Ativo a) {
        ATIVOS.remove(p.getUUID());
        TEMPO.remove(p.getUUID());
        MinecraftServer s = p.server;
        SpaceBodies.Body b = SpaceBodies.byId(a.planeta);
        Component nome = b == null ? Component.literal(a.planeta) : b.displayName();
        // quem estiver no planeta é jogado para o espaço
        if (b != null && b.dimension() != null) {
            ServerLevel mundo = s.getLevel(b.dimension());
            if (mundo != null) for (ServerPlayer q : new ArrayList<>(mundo.players())) {
                if (SpaceBodies.bodyAt(mundo.dimension(), q.getX(), q.getZ()) != b) continue;
                Vec3 sai = b.center().add(0, b.radius() + 300, 0);
                SpaceTravel.travel(q, SpaceBodies.SPACE, sai, q.getYRot(), q.getXRot(), "devorar.lanterna.jogado");
            }
        }
        Guildas gs = Guildas.get(s);
        Conquista c = gs.conquistas.get(a.planeta);
        if (c != null) Conquistas.largar(s, c);
        gs.liberados.remove(a.planeta);
        Dados d = Dados.get(s);
        d.ids.add(a.planeta);
        d.setDirty();
        ProceduralPlanets.CONSUMIDOS.add(a.planeta);
        p.getPersistentData().putLong("lanterna_devorou", s.overworld().getGameTime());
        enviar(new Cena(p.getId(), a.planeta, 0, false, false));
        sincronizar(s, null);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 4f, 0.4f);
        s.getPlayerList().broadcastSystemMessage(Component.translatable("devorar.lanterna.devorou", p.getDisplayName(), nome)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
    }

    private static void msg(ServerPlayer p, String k) {
        p.displayClientMessage(Component.translatable(k).withStyle(ChatFormatting.GRAY), true);
    }

    private static void enviar(Object m) {
        if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), m);
    }

    // ===================== os planetas que já foram devorados =====================

    @SubscribeEvent
    public static void iniciou(ServerStartedEvent e) {
        ProceduralPlanets.CONSUMIDOS.clear();
        ProceduralPlanets.CONSUMIDOS.addAll(Dados.get(e.getServer()).ids);
        ATIVOS.clear();
        TEMPO.clear();
    }

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sincronizar(p.server, p);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) cancelar(p);
    }

    static void sincronizar(MinecraftServer s, ServerPlayer so) {
        Lista m = new Lista(new ArrayList<>(Dados.get(s).ids));
        if (so != null) ModNetwork.sendTo(so, m);
        else enviar(m);
    }

    public static final class Dados extends SavedData {
        final Set<String> ids = new LinkedHashSet<>();

        static Dados get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(Dados::load, Dados::new, "lanterna_planetas_devorados");
        }

        static Dados load(CompoundTag t) {
            Dados d = new Dados();
            for (var x : t.getList("ids", 8)) d.ids.add(x.getAsString());
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            ListTag l = new ListTag();
            for (String id : ids) l.add(StringTag.valueOf(id));
            t.put("ids", l);
            return t;
        }
    }

    /** Todos os planetas devorados (no cliente, eles param de aparecer). */
    public record Lista(List<String> ids) {
        public static void encode(Lista m, FriendlyByteBuf b) {
            b.writeVarInt(m.ids.size());
            for (String s : m.ids) b.writeUtf(s, 64);
        }

        public static Lista decode(FriendlyByteBuf b) {
            int n = b.readVarInt();
            List<String> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(b.readUtf(64));
            return new Lista(l);
        }

        public static void handle(Lista m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> { ProceduralPlanets.CONSUMIDOS.clear(); ProceduralPlanets.CONSUMIDOS.addAll(m.ids); });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Começo (ou fim) da cena: quem devora, que planeta, quanto tempo e se é de guilda. */
    public record Cena(int quem, String planeta, int total, boolean guilda, boolean comecou) {
        public static void encode(Cena m, FriendlyByteBuf b) {
            b.writeVarInt(m.quem); b.writeUtf(m.planeta, 64); b.writeVarInt(m.total); b.writeBoolean(m.guilda); b.writeBoolean(m.comecou);
        }

        public static Cena decode(FriendlyByteBuf b) {
            return new Cena(b.readVarInt(), b.readUtf(64), b.readVarInt(), b.readBoolean(), b.readBoolean());
        }

        public static void handle(Cena m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.lanterna.client.entidades.DevorarCliente.receber(m.quem, m.planeta, m.total, m.guilda, m.comecou)));
            ctx.get().setPacketHandled(true);
        }
    }
}
