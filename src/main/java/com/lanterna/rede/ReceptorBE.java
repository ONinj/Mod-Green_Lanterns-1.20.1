package com.lanterna.rede;

import com.lanterna.energia.MaquinaBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Puxa a energia dos Roteadores da mesma rede (qualquer dimensão) e solta nos blocos encostados nele. */
public class ReceptorBE extends LigacaoBE {
    public static final int SAIDA = 1_000_000;
    private long ultimo;
    /** 2.13.6: o Receptor aparece como fonte de energia (só sai), para os cabos do Mekanism e de outros mods se ligarem nele. */
    private final LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> new Saida(this));

    public ReceptorBE(BlockPos pos, BlockState s) {
        super(RedeLuz.RECEPTOR_BE.get(), pos, s);
    }

    @Override
    public void tickServidor() {
        if (level == null) return;
        String k = chave();
        if (k == null) return;
        List<RoteadorBE> rot = RedeLuz.daRede(k, RoteadorBE.class);
        if (rot.isEmpty()) return;
        long total = 0;
        for (Direction d : Direction.values()) {
            if (total >= SAIDA) break;
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (be == null || be instanceof LigacaoBE) continue;
            IEnergyStorage alvo = be.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).orElse(null);
            if (alvo == null || !alvo.canReceive()) continue;
            for (RoteadorBE r : rot) {
                int quer = alvo.receiveEnergy((int) Math.min(SAIDA - total, Integer.MAX_VALUE), true);
                if (quer <= 0) break;
                int tem = r.tirar(quer, true);
                if (tem <= 0) continue;
                int foi = alvo.receiveEnergy(tem, false);
                r.tirar(foi, false);
                total += foi;
            }
        }
        ultimo = total;
    }

    @Override
    public int tipo() {
        return 1;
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

    private List<RoteadorBE> roteadores() {
        String k = chave();
        return k == null ? List.of() : RedeLuz.daRede(k, RoteadorBE.class);
    }

    /** O lado de fora: quem puxa tira dos Roteadores da rede; não aceita energia. */
    private record Saida(ReceptorBE r) implements IEnergyStorage {
        public int receiveEnergy(int max, boolean sim) { return 0; }
        public int extractEnergy(int max, boolean sim) {
            int falta = Math.min(max, SAIDA), foi = 0;
            for (RoteadorBE x : r.roteadores()) {
                if (foi >= falta) break;
                foi += x.tirar(falta - foi, sim);
            }
            if (!sim) r.ultimo += foi;
            return foi;
        }
        public int getEnergyStored() {
            long e = 0;
            for (RoteadorBE x : r.roteadores()) e += x.energia.getEnergyStored();
            return (int) Math.min(Integer.MAX_VALUE, e);
        }
        public int getMaxEnergyStored() {
            long e = 0;
            for (RoteadorBE x : r.roteadores()) e += RoteadorBE.CAPACIDADE;
            return (int) Math.min(Integer.MAX_VALUE, Math.max(e, 1));
        }
        public boolean canExtract() { return true; }
        public boolean canReceive() { return false; }
    }

    @Override
    public Component info() {
        List<RoteadorBE> rot = RedeLuz.daRede(chave(), RoteadorBE.class);
        long e = 0;
        for (RoteadorBE r : rot) e += r.energia.getEnergyStored();
        return Component.translatable("rede.lanterna.info.receptor", rot.size(), MaquinaBE.fe(e), MaquinaBE.fe(ultimo));
    }
}
