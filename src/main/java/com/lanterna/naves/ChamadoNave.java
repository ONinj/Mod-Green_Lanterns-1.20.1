package com.lanterna.naves;

import com.lanterna.LanternaMod;
import com.lanterna.registry.ModSounds;
import com.lanterna.space.SpaceBodies;
import com.lanterna.tropa.TropaItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * A Chave da Nave (o chip de acesso):
 *  - não cai quando o jogador morre: volta para o inventário ao renascer;
 *  - com a chave na mão, clique direito chama a nave para perto do jogador, em qualquer planeta (ou no espaço).
 *    A nave sai de onde estava e entra na atmosfera em fogo, freia e pousa a uns 12 blocos de você.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChamadoNave {
    private static final String GUARDADAS = "lanterna_chaves_guardadas";
    /** Espera entre chamadas (ticks). */
    public static final int ESPERA = 20 * 45;
    /** 1.0.1: espera entre um chamado e outro do mesmo jogador (pela chave ou pelo anel), para não virar teleporte. */
    public static final long ESPERA_MS = 3L * 60L * 1000L;
    private static final String ULTIMO = "lanterna_nave_chamado";
    private static final String PENDENTES = "lanterna_itens_nave";

    private record Pedido(UUID nave, UUID jogador, long desde) {}

    private static final Map<UUID, Pedido> PEDIDOS = new HashMap<>();

    // ===================== A chave não cai na morte =====================

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ListTag guardadas = new ListTag();
        Iterator<ItemEntity> it = e.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack s = it.next().getItem();
            if (s.getItem() instanceof TropaItems.ChaveNave && TropaItems.ChaveNave.ship(s) != null) {
                guardadas.add(s.save(new CompoundTag()));
                it.remove();
            }
        }
        if (!guardadas.isEmpty()) p.getPersistentData().put(GUARDADAS, guardadas);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        if (!e.isWasDeath()) return;
        ListTag guardadas = e.getOriginal().getPersistentData().getList(GUARDADAS, Tag.TAG_COMPOUND);
        Player p = e.getEntity();
        for (int i = 0; i < guardadas.size(); i++) {
            ItemStack s = ItemStack.of(guardadas.getCompound(i));
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        p.getPersistentData().remove(GUARDADAS);
    }

    // ===================== Chamar a nave =====================

    /** 1.0.1: "anel, chame minha nave": chama a nave mais recente do próprio jogador (cada um só chama a sua). */
    public static boolean chamarPorDono(ServerPlayer p) {
        var naves = NaveInterior.navesDe(p.server, p.getUUID());
        if (naves.isEmpty()) {
            p.displayClientMessage(Component.translatable("nave.lanterna.chamar.sem_nave"), false);
            return false;
        }
        return chamar(p, naves.get(0));
    }

    /** Clique direito com a chave. Devolve true se a chamada começou. */
    public static boolean chamar(ServerPlayer p, ItemStack chave) {
        UUID id = TropaItems.ChaveNave.ship(chave);
        if (id == null) return false;
        return chamar(p, id);
    }

    public static boolean chamar(ServerPlayer p, UUID id) {
        long falta = p.getPersistentData().getLong(ULTIMO) + ESPERA_MS - System.currentTimeMillis();
        if (falta > 0 && !p.isCreative()) {
            p.displayClientMessage(Component.translatable("nave.lanterna.chamar.espera", (falta + 999) / 1000), true);
            return false;
        }
        if (p.level().dimension().equals(NaveInterior.DIM)) {
            p.displayClientMessage(Component.translatable("nave.lanterna.chamar.dentro"), true);
            return false;
        }
        if (PEDIDOS.containsKey(id)) {
            p.displayClientMessage(Component.translatable("nave.lanterna.chamar.vindo"), true);
            return false;
        }
        NaveInterior.Posicao pos = NaveInterior.posicao(p.server, id);
        if (pos == null) {
            p.displayClientMessage(Component.translatable("nave.lanterna.chamar.perdida"), true);
            return false;
        }
        if (pos.chave().equals(p.level().dimension()) && p.position().distanceToSqr(pos.x(), pos.y(), pos.z()) < 40 * 40) {
            p.displayClientMessage(Component.translatable("nave.lanterna.chamar.perto"), true);
            return false;
        }
        ServerLevel src = p.server.getLevel(pos.chave());
        if (src == null) return false;
        int fx = ((int) Math.floor(pos.x())) >> 4, fz = ((int) Math.floor(pos.z())) >> 4;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) src.setChunkForced(fx + dx, fz + dz, true);
        PEDIDOS.put(id, new Pedido(id, p.getUUID(), p.server.getTickCount()));
        p.getPersistentData().putLong(ULTIMO, System.currentTimeMillis());
        p.playNotifySound(ModSounds.NAVE_CHAMADO.get(), SoundSource.PLAYERS, 1f, 1f);
        p.displayClientMessage(Component.translatable("nave.lanterna.chamar.ok"), true);
        return true;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || PEDIDOS.isEmpty()) return;
        MinecraftServer server = e.getServer();
        PEDIDOS.values().removeIf(ped -> processar(server, ped));
    }

    /** true = acabou (deu certo ou desistiu). A nave pode levar alguns ticks para carregar do disco. */
    private static boolean processar(MinecraftServer server, Pedido ped) {
        NaveInterior.Posicao pos = NaveInterior.posicao(server, ped.nave());
        ServerPlayer p = server.getPlayerList().getPlayer(ped.jogador());
        if (pos == null || p == null) return true;
        ServerLevel src = server.getLevel(pos.chave());
        if (src == null) return true;
        int cx = ((int) Math.floor(pos.x())) >> 4, cz = ((int) Math.floor(pos.z())) >> 4;
        Entity ent = src.getEntity(ped.nave());
        CompoundTag tag = null;
        if (!(ent instanceof NaveEntity nave)) {
            if (server.getTickCount() - ped.desde() <= 120) return false;
            soltar(src, cx, cz);
            // 1.0.1: a nave não está onde devia (sumiu, foi apagada ou o pedaço do mundo não a tem): volta pela cópia
            // guardada, com a mesma identidade (a sala de dentro, com os baús, continua a mesma)
            CompoundTag copia = NaveInterior.copia(server, ped.nave());
            if (copia == null) {
                p.displayClientMessage(Component.translatable("nave.lanterna.chamar.perdida"), true);
                return true;
            }
            tag = copia.copy();
            LanternaMod.LOGGER.info("Lanterna: a nave {} de {} não foi achada; recuperada pela cópia", ped.nave(), p.getGameProfile().getName());
        } else {
            soltar(src, cx, cz);
            if (!nave.getPassengers().isEmpty() && nave.getPassengers().stream().anyMatch(x -> x instanceof Player && x != p)) {
                p.displayClientMessage(Component.translatable("nave.lanterna.chamar.ocupada"), true);
                return true;
            }
            nave.ejectPassengers();
            tag = new CompoundTag();
            if (!nave.save(tag)) return true;
            nave.discard();
        }
        return pousarPerto(p, tag);
    }

    private static void soltar(ServerLevel src, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) src.setChunkForced(cx + dx, cz + dz, false);
    }

    private static boolean pousarPerto(ServerPlayer p, CompoundTag tag) {
        // onde pousar: à direita do jogador, uns 12 blocos, em chão firme (no espaço, na mesma altura)
        ServerLevel dest = p.serverLevel();
        boolean espaco = dest.dimension().equals(SpaceBodies.SPACE);
        Vec3 olhar = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 lado = new Vec3(-olhar.z, 0, olhar.x);
        Vec3 em = p.position().add(lado.scale(12)).add(olhar.scale(4));
        if (!espaco) {
            dest.getChunk(((int) Math.floor(em.x)) >> 4, ((int) Math.floor(em.z)) >> 4);
            int y = dest.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(em.x), (int) Math.floor(em.z));
            if (y <= dest.getMinBuildHeight() + 1) y = (int) p.getY();
            em = new Vec3(em.x, y, em.z);
        }
        // entra pelo céu, de trás do jogador
        // 1.0.1: no espaço ela vinha de 160 blocos atrás, num pedaço do mundo que não estava carregado: ficava parada lá e
        // nunca chegava (a nave "sumia"). Agora entra de 60 blocos, dentro da área carregada em volta do jogador.
        Vec3 de = espaco ? em.add(olhar.scale(-60)).add(0, 12, 0) : em.add(olhar.scale(-70)).add(0, Math.min(110, dest.getMaxBuildHeight() - 10 - em.y), 0);
        final Vec3 inicio = de;
        Entity nova = EntityType.loadEntityRecursive(tag, dest, en -> { en.moveTo(inicio.x, inicio.y, inicio.z, en.getYRot(), 0); return en; });
        if (!(nova instanceof NaveEntity n)) return true;
        dest.addFreshEntity(n);
        n.chamar(de, em);
        p.displayClientMessage(Component.translatable("nave.lanterna.chamar.chegando"), true);
        return true;
    }

    // ===================== Os itens de uma nave destruída =====================

    /** Entrega ao dono o que estava guardado na nave: num baú ao lado dele, agora ou quando ele entrar no jogo. */
    public static void devolverItens(MinecraftServer server, UUID dono, java.util.List<ItemStack> itens, UUID nave) {
        if (itens.isEmpty()) return;
        LanternaMod.LOGGER.info("Lanterna: nave {} destruída; {} pilhas de itens guardadas para o dono", nave, itens.size());
        ServerPlayer p = server.getPlayerList().getPlayer(dono);
        if (p != null) { entregar(p, itens); return; }
        // fora do jogo: fica guardado no mundo até ele voltar
        guardar(server, dono, itens);
    }

    private static void guardar(MinecraftServer server, UUID dono, java.util.List<ItemStack> itens) {
        var d = Pendentes.get(server);
        ListTag l = d.t.getList(dono.toString(), Tag.TAG_COMPOUND);
        for (ItemStack s : itens) l.add(s.save(new CompoundTag()));
        d.t.put(dono.toString(), l);
        d.setDirty();
    }

    /** Para o teste automático: onde ficou o último baú de resgate. */
    public static net.minecraft.core.BlockPos ultimoBau;

    private static void entregar(ServerPlayer p, java.util.List<ItemStack> itens) {
        ServerLevel l = p.serverLevel();
        // no espaço (ou fora da altura em que dá para pôr blocos) não há onde pôr um baú: vai para o inventário, e o que
        // não couber fica guardado até ele pousar num planeta
        if (p.getY() < l.getMinBuildHeight() + 1 || p.getY() > l.getMaxBuildHeight() - 3) {
            java.util.List<ItemStack> sobra = new java.util.ArrayList<>();
            for (ItemStack st : itens) if (!p.getInventory().add(st)) sobra.add(st);
            p.sendSystemMessage(Component.translatable(sobra.isEmpty() ? "nave.lanterna.itens_inventario" : "nave.lanterna.itens_depois").withStyle(net.minecraft.ChatFormatting.AQUA));
            if (!sobra.isEmpty()) guardar(p.server, p.getUUID(), sobra);
            return;
        }
        // baús ao lado do jogador (um a cada 27 pilhas), num lugar livre
        ultimoBau = null;
        net.minecraft.core.BlockPos base = p.blockPosition().relative(p.getDirection(), 2);
        int i = 0, bau = 0;
        while (i < itens.size() && bau < 8) {
            net.minecraft.core.BlockPos q = livre(l, base.relative(p.getDirection().getClockWise(), bau));
            if (!l.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState())) break;
            if (l.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) {
                for (int k = 0; k < 27 && i < itens.size(); k++) c.setItem(k, itens.get(i++));
                c.setCustomName(Component.translatable("nave.lanterna.bau_resgate"));
            }
            bau++;
            ultimoBau = q.immutable();
            LanternaMod.LOGGER.info("Lanterna: baú com os itens da nave em {} (perto de {})", q, p.getGameProfile().getName());
        }
        // não deu para pôr baú (fora da altura do mundo, por exemplo): vai para o inventário; o que não couber cai aos pés
        while (i < itens.size()) { ItemStack st = itens.get(i++); if (!p.getInventory().add(st)) p.drop(st, false); }
        p.sendSystemMessage(Component.translatable("nave.lanterna.itens_devolvidos").withStyle(net.minecraft.ChatFormatting.AQUA));
        p.playNotifySound(net.minecraft.sounds.SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 1f, 1f);
    }

    private static net.minecraft.core.BlockPos livre(ServerLevel l, net.minecraft.core.BlockPos q) {
        q = new net.minecraft.core.BlockPos(q.getX(), Math.max(l.getMinBuildHeight() + 1, Math.min(l.getMaxBuildHeight() - 8, q.getY())), q.getZ());
        for (int dy = 0; dy < 6; dy++) if (l.getBlockState(q.above(dy)).canBeReplaced()) return q.above(dy);
        return q.above(6);
    }

    @SubscribeEvent
    public static void mudouDeMundo(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !e.getTo().equals(SpaceBodies.SPACE) && !e.getTo().equals(NaveInterior.DIM)) pendentes(p);
    }

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) pendentes(p);
    }

    private static void pendentes(ServerPlayer p) {
        var d = Pendentes.get(p.server);
        String k = p.getUUID().toString();
        if (!d.t.contains(k)) return;
        ListTag l = d.t.getList(k, Tag.TAG_COMPOUND);
        java.util.List<ItemStack> itens = new java.util.ArrayList<>();
        for (int i = 0; i < l.size(); i++) itens.add(ItemStack.of(l.getCompound(i)));
        d.t.remove(k);
        d.setDirty();
        entregar(p, itens);
    }

    static final class Pendentes extends net.minecraft.world.level.saveddata.SavedData {
        final CompoundTag t;
        Pendentes(CompoundTag t) { this.t = t; }
        static Pendentes get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(c -> new Pendentes(c.getCompound("P")), () -> new Pendentes(new CompoundTag()), PENDENTES);
        }
        @Override public CompoundTag save(CompoundTag c) { c.put("P", t); return c; }
    }

    // ===================== O mapa estelar =====================

    /** Onde estão as naves do jogador, em coordenadas do mapa (no espaço; num planeta, o centro dele). */
    public static java.util.List<double[]> noMapa(ServerPlayer p) {
        java.util.List<double[]> l = new java.util.ArrayList<>();
        for (UUID id : NaveInterior.navesDe(p.server, p.getUUID())) {
            NaveInterior.Posicao pos = NaveInterior.posicao(p.server, id);
            if (pos == null) continue;
            var k = pos.chave();
            if (k.equals(SpaceBodies.SPACE)) l.add(new double[]{pos.x(), pos.z()});
            else {
                for (SpaceBodies.Body b : SpaceBodies.TODOS) if (k.equals(b.dimension())) { l.add(new double[]{b.center().x, b.center().z}); break; }
            }
        }
        return l;
    }

    /** O cliente pede (ao abrir o mapa) e o servidor responde com as naves do jogador. */
    public record MapaPedido() {
        public static void encode(MapaPedido m, net.minecraft.network.FriendlyByteBuf b) {}
        public static MapaPedido decode(net.minecraft.network.FriendlyByteBuf b) { return new MapaPedido(); }
        public static void handle(MapaPedido m, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) {
                var l = noMapa(p);
                double[] xs = new double[l.size() * 2];
                for (int i = 0; i < l.size(); i++) { xs[i * 2] = l.get(i)[0]; xs[i * 2 + 1] = l.get(i)[1]; }
                com.lanterna.network.ModNetwork.sendTo(p, new MapaNaves(xs));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public record MapaNaves(double[] xz) {
        public static void encode(MapaNaves m, net.minecraft.network.FriendlyByteBuf b) { b.writeVarInt(m.xz.length); for (double d : m.xz) b.writeDouble(d); }
        public static MapaNaves decode(net.minecraft.network.FriendlyByteBuf b) { double[] x = new double[b.readVarInt()]; for (int i = 0; i < x.length; i++) x[i] = b.readDouble(); return new MapaNaves(x); }
        public static void handle(MapaNaves m, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.lanterna.client.screen.StarMapScreen.naves = m.xz());
            ctx.get().setPacketHandled(true);
        }
    }

    /** "anel, chame minha nave" (o anel manda este pedido). */
    public record PedidoChamar() {
        public static void encode(PedidoChamar m, net.minecraft.network.FriendlyByteBuf b) {}
        public static PedidoChamar decode(net.minecraft.network.FriendlyByteBuf b) { return new PedidoChamar(); }
        public static void handle(PedidoChamar m, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) chamarPorDono(p);
            ctx.get().setPacketHandled(true);
        }
    }

    private ChamadoNave() {}
}
