package com.lanterna.bau;

import com.lanterna.construct.Affinity;
import com.lanterna.power.EquipmentHelper;
import com.lanterna.tropa.Nivel;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;

import java.util.function.Supplier;

/**
 * 2.9.4: o Baú do Anel, um baú pessoal que o anel guarda (Alt+E). São 5 páginas de 54 espaços (5 baús duplos).
 * Começa com 1 fileira e destrava de 9 em 9 espaços: até 20 fileiras pelo nível (1 a cada 12,5 níveis, até o 250)
 * e até 9 pela afinidade do anel (Desconfiado 0 ... Uno com o anel 5). O conteúdo fica no jogador (não some ao trocar
 * de anel nem ao morrer); com um anel de afinidade menor, os espaços que passam do limite só deixam tirar.
 */
public final class BauAnel {
    public static final int PAGINA = 54, PAGINAS = 5, TOTAL = PAGINA * PAGINAS;
    private static final String TAG = "lanterna_bau_anel";

    private BauAnel() {}

    public static int liberados(Player p) {
        int nivel = Math.min(250, Nivel.nivel(p));
        int afin = Affinity.level(Affinity.points(EquipmentHelper.ring(p)));
        int fileiras = 1 + (int) (nivel / 12.5f) + afin * 9 / 5;
        return Math.min(TOTAL, fileiras * 9);
    }

    private static CompoundTag dados(Player p) {
        CompoundTag persist = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, persist);
        return persist;
    }

    static SimpleContainer carregar(Player p) {
        SimpleContainer c = new SimpleContainer(TOTAL);
        ListTag l = dados(p).getList(TAG, Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            int s = t.getShort("S");
            if (s >= 0 && s < TOTAL) c.setItem(s, ItemStack.of(t));
        }
        return c;
    }

    static void salvar(Player p, SimpleContainer c) {
        ListTag l = new ListTag();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            CompoundTag t = s.save(new CompoundTag());
            t.putShort("S", (short) i);
            l.add(t);
        }
        dados(p).put(TAG, l);
    }

    public static void abrir(ServerPlayer p) {
        if (EquipmentHelper.ring(p).isEmpty()) {
            p.displayClientMessage(Component.translatable("bau.lanterna.sem_anel").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int lib = liberados(p);
        SimpleContainer c = carregar(p);
        NetworkHooks.openScreen(p, new SimpleMenuProvider((id, inv, pl) -> new BauMenu(id, inv, c, lib), Component.translatable("bau.lanterna.titulo")),
                buf -> buf.writeVarInt(lib));
    }

    /** Jogador -> servidor: abrir o baú (Alt+E). */
    public record Abrir() {
        public static void encode(Abrir m, FriendlyByteBuf b) {}
        public static Abrir decode(FriendlyByteBuf b) { return new Abrir(); }
        public static void handle(Abrir m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.containerMenu == p.inventoryMenu) abrir(p);
        }
    }
}
