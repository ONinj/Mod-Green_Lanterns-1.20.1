package com.lanterna.rede;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Baú Interligado: o Central recebe; cada Ponto da mesma rede manda tudo o que entra nele para o Central.
 * Os Pontos não conversam entre si. Aceita cabos (Mekanism etc.) pela capacidade de itens.
 */
public class BauLigadoBE extends LigacaoBE {
    public final SimpleContainer inv = new SimpleContainer(27) {
        @Override
        public void setChanged() {
            super.setChanged();
            BauLigadoBE.this.setChanged();
        }
    };
    final IItemHandler handler = new InvWrapper(inv);
    private final LazyOptional<IItemHandler> cap = LazyOptional.of(() -> handler);
    private int t;

    public BauLigadoBE(BlockPos pos, BlockState s) {
        super(RedeLuz.BAU_BE.get(), pos, s);
    }

    @Nullable
    BauLigadoBE meuCentral() {
        if (central) return null;
        for (BauLigadoBE b : RedeLuz.daRede(chave(), BauLigadoBE.class)) if (b.central && b != this) return b;
        return null;
    }

    @Override
    public void tickServidor() {
        if (central || ++t % 5 != 0 || inv.isEmpty()) return;
        BauLigadoBE c = meuCentral();
        if (c == null) return;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            ItemStack sobra = ItemHandlerHelper.insertItemStacked(c.handler, s.copy(), false);
            if (sobra.getCount() != s.getCount()) inv.setItem(i, sobra);
        }
    }

    public void soltar() {
        if (level != null) Containers.dropContents(level, worldPosition, inv);
    }

    @Override
    public int tipo() {
        return 2;
    }

    @Override
    public Component info() {
        if (chave() == null) return Component.translatable("rede.lanterna.info.sem_nome");
        if (central) {
            List<BauLigadoBE> l = RedeLuz.daRede(chave(), BauLigadoBE.class);
            return Component.translatable("rede.lanterna.info.central", l.size() - 1);
        }
        BauLigadoBE c = meuCentral();
        if (c == null) return Component.translatable("rede.lanterna.info.ponto_sem");
        return Component.translatable("rede.lanterna.info.ponto", c.getLevel() == null ? "?" : c.getLevel().dimension().location().getPath(),
                c.getBlockPos().getX(), c.getBlockPos().getY(), c.getBlockPos().getZ());
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        if (c == ForgeCapabilities.ITEM_HANDLER) return cap.cast();
        return super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("itens", inv.createTag());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        inv.fromTag(tag.getList("itens", 10));
    }
}
