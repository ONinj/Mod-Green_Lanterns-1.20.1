package com.lanterna.bau;

import com.lanterna.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Uma página (54 espaços) do Baú do Anel por vez, mais o inventário do jogador. */
public class BauMenu extends AbstractContainerMenu {
    public static final int LINHAS = 6;
    private final SimpleContainer bau;
    /** 0 = página, 1 = espaços liberados */
    private final ContainerData dados;

    public BauMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(BauAnel.TOTAL), buf.readVarInt());
    }

    public BauMenu(int id, Inventory inv, SimpleContainer bau, int liberados) {
        super(ModMenus.BAU_ANEL.get(), id);
        this.bau = bau;
        this.dados = new SimpleContainerData(2);
        dados.set(1, liberados);
        addDataSlots(dados);
        for (int r = 0; r < LINHAS; r++)
            for (int c = 0; c < 9; c++) addSlot(new SlotPagina(bau, r * 9 + c, 8 + c * 18, 18 + r * 18));
        int base = 18 + LINHAS * 18 + 13;
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, base + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, base + 58));
    }

    public int pagina() { return dados.get(0); }
    public int liberados() { return dados.get(1); }

    public int usados() {
        int n = 0;
        for (int i = 0; i < bau.getContainerSize(); i++) if (!bau.getItem(i).isEmpty()) n++;
        return n;
    }

    /** 0 = página anterior, 1 = próxima, 10..14 = ir para a página. */
    @Override
    public boolean clickMenuButton(Player p, int id) {
        int pg = pagina();
        if (id == 0) pg--;
        else if (id == 1) pg++;
        else if (id >= 10 && id < 10 + BauAnel.PAGINAS) pg = id - 10;
        pg = Math.max(0, Math.min(BauAnel.PAGINAS - 1, pg));
        dados.set(0, pg);
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i);
        if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), copia = st.copy();
        int n = LINHAS * 9;
        if (i < n) { if (!moveItemStackTo(st, n, slots.size(), true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(st, 0, n, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return copia;
    }

    @Override
    public boolean stillValid(Player p) { return true; }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (!p.level().isClientSide) BauAnel.salvar(p, bau);
    }

    /** O espaço i da tela aponta para o espaço (página * 54 + i) do baú. */
    class SlotPagina extends Slot {
        private final int i;

        SlotPagina(Container c, int i, int x, int y) { super(c, i, x, y); this.i = i; }

        int real() { return pagina() * BauAnel.PAGINA + i; }
        public boolean liberado() { return real() < liberados(); }

        @Override public ItemStack getItem() { return container.getItem(real()); }
        @Override public boolean hasItem() { return !getItem().isEmpty(); }
        @Override public void set(ItemStack s) { container.setItem(real(), s); setChanged(); }
        @Override public ItemStack remove(int n) { return container.removeItem(real(), n); }
        @Override public int getContainerSlot() { return real(); }
        @Override public boolean mayPlace(ItemStack s) { return liberado(); }
    }
}
