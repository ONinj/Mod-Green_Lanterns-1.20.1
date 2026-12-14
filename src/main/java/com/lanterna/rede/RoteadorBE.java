package com.lanterna.rede;

import com.lanterna.energia.Bateria;
import com.lanterna.energia.MaquinaBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Recebe energia (FE) de qualquer lado e deixa ela à disposição dos Receptores da mesma rede. */
public class RoteadorBE extends LigacaoBE {
    public static final int CAPACIDADE = 4_000_000;
    public static final int ENTRADA = 1_000_000;
    final Bateria energia = new Bateria(CAPACIDADE, ENTRADA, 0, this::setChanged);
    private final LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> energia);

    public RoteadorBE(BlockPos pos, BlockState s) {
        super(RedeLuz.ROTEADOR_BE.get(), pos, s);
    }

    @Override
    public void tickServidor() {}

    /** Tira energia para um Receptor (ignora o limite de saída do lado de fora). */
    int tirar(int max, boolean simular) {
        int v = Math.min(max, energia.getEnergyStored());
        if (!simular && v > 0) energia.definir(energia.getEnergyStored() - v);
        if (!simular && v > 0) setChanged();
        return v;
    }

    @Override
    public int tipo() {
        return 0;
    }

    @Override
    public Component info() {
        int r = RedeLuz.daRede(chave(), ReceptorBE.class).size();
        return Component.translatable("rede.lanterna.info.roteador", MaquinaBE.fe(energia.getEnergyStored()), MaquinaBE.fe(CAPACIDADE), r);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        if (c == ForgeCapabilities.ENERGY) return cap.cast();
        return super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("fe", energia.getEnergyStored());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energia.definir(t.getInt("fe"));
    }
}
