package com.lanterna.essencia;

import com.lanterna.baterias.Tropa;
import com.lanterna.guilda.GuildaItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * 2.8.0: Compactador Emocional. Uma prensa com uma câmara de vidro no meio.
 *  · Clique com Essência de Poder: ela vira Essência da emoção escolhida (1 por 1).
 *  · Clique com qualquer essência de emoção: entra na câmara. A prensa junta sozinha, de 4 em 4, até o bloco maciço.
 *  · Clique de mão vazia: pega os blocos maciços prontos (ou vê o que tem dentro).
 *  · Agachado de mão vazia: troca a emoção que a Essência de Poder vira.
 *  · 2.13.5: agachado de mão vazia clicando no TOPO: troca onde a prensa para (Núcleo, Coração ou bloco maciço).
 *    Clique de mão vazia tira o que está pronto nesse nível (até 64).
 * Funis e canos também colocam (por cima/lados) e tiram os blocos prontos (por baixo).
 */
public class CompactadorBlock extends BaseEntityBlock {
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape FORMA = Block.box(1, 0, 1, 15, 16, 15);

    public CompactadorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return FORMA; }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new BE(pos, s); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, Essencias.COMPACTADOR_BE.get(), (lv, pos, st, be) -> be.tick((ServerLevel) lv));
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand mao, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(l.getBlockEntity(pos) instanceof BE be)) return InteractionResult.PASS;
        ItemStack na = p.getItemInHand(mao);
        if (na.isEmpty()) {
            if (p.isShiftKeyDown() && hit.getDirection() == Direction.UP) {
                be.alvo = be.alvo >= 5 ? 3 : be.alvo + 1;
                be.setChanged();
                p.displayClientMessage(Component.translatable("compactador.lanterna.alvo", Component.translatable("compactador.lanterna.nivel." + be.alvo))
                        .withStyle(ChatFormatting.AQUA), true);
                l.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 0.9f);
                return InteractionResult.CONSUME;
            }
            if (p.isShiftKeyDown()) {
                be.emocao = (be.emocao + 1) % Tropa.values().length;
                be.setChanged();
                Tropa t = Tropa.values()[be.emocao];
                p.displayClientMessage(Component.translatable("compactador.lanterna.emocao", Essencias.emocao(t)).withStyle(st -> st.withColor(t.cor)), true);
                l.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.3f);
                return InteractionResult.CONSUME;
            }
            ItemStack pronto = be.tirarPronto(64);
            if (!pronto.isEmpty()) {
                if (!p.getInventory().add(pronto)) p.drop(pronto, false);
                l.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8f, 1.4f);
            } else p.displayClientMessage(be.estado(), false);
            return InteractionResult.CONSUME;
        }
        int antes = na.getCount();
        ItemStack sobra = be.colocar(na.copy());
        if (sobra.getCount() == antes) return InteractionResult.PASS;
        p.setItemInHand(mao, sobra);
        l.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.7f, 1.2f);
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState novo, boolean mov) {
        if (!s.is(novo.getBlock()) && l.getBlockEntity(pos) instanceof BE be) {
            for (Tropa t : Tropa.values())
                for (int n = 0; n < Essencias.NIVEIS; n++) {
                    long q = be.estoque[t.ordinal()][n];
                    while (q > 0) {
                        int k = (int) Math.min(q, n >= 5 ? 1 : 64);
                        Containers.dropItemStack(l, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, Essencias.de(n, t, k));
                        q -= k;
                    }
                }
        }
        super.onRemove(s, l, pos, novo, mov);
    }

    public static class BE extends BlockEntity {
        /** Quantas essências de cada emoção e nível estão dentro. */
        final long[][] estoque = new long[Tropa.values().length][Essencias.NIVEIS];

        public long[] estoque(Tropa t) { return estoque[t.ordinal()].clone(); }
        int emocao = Tropa.AMARELO.ordinal();
        /** 2.13.5: até que nível a prensa junta (3 Núcleo, 4 Coração, 5 bloco maciço); é o nível que sai. */
        int alvo = 5;
        private int batida;
        private final LazyOptional<IItemHandler> cap = LazyOptional.of(() -> new Funil(this));

        public BE(BlockPos pos, BlockState s) { super(Essencias.COMPACTADOR_BE.get(), pos, s); }

        /** Põe o que der; devolve a sobra. */
        ItemStack colocar(ItemStack s) {
            if (s.is(GuildaItems.ESSENCIA.get())) {
                estoque[emocao][0] += s.getCount();
                setChanged();
                return ItemStack.EMPTY;
            }
            int n = Essencias.nivel(s);
            Tropa t = Essencias.tropa(s);
            if (n < 0 || t == null) return s;
            estoque[t.ordinal()][n] += s.getCount();
            setChanged();
            return ItemStack.EMPTY;
        }

        ItemStack tirarPronto(int max) {
            for (Tropa t : Tropa.values()) {
                long q = estoque[t.ordinal()][alvo];
                if (q > 0) {
                    int k = (int) Math.min(q, Math.min(max, alvo >= 5 ? 1 : 64));
                    estoque[t.ordinal()][alvo] -= k;
                    setChanged();
                    return Essencias.de(alvo, t, k);
                }
            }
            return ItemStack.EMPTY;
        }

        Component estado() {
            MutableComponent m = Component.translatable("compactador.lanterna.estado", Essencias.emocao(Tropa.values()[emocao])).withStyle(ChatFormatting.GOLD);
            m.append(Component.literal("\n  ").append(Component.translatable("compactador.lanterna.alvo", Component.translatable("compactador.lanterna.nivel." + alvo))).withStyle(ChatFormatting.AQUA));
            boolean vazio = true;
            for (Tropa t : Tropa.values()) {
                long[] e = estoque[t.ordinal()];
                long soma = 0;
                for (long x : e) soma += x;
                if (soma == 0) continue;
                vazio = false;
                m.append(Component.literal("\n  ").append(Essencias.emocao(t).copy().withStyle(st -> st.withColor(t.cor)))
                        .append(Component.literal(": " + e[0] + " · " + e[1] + " · " + e[2] + " · " + e[3] + " · " + e[4] + " · " + e[5]).withStyle(ChatFormatting.GRAY)));
            }
            if (vazio) m.append(Component.literal("\n  ").append(Component.translatable("compactador.lanterna.vazio").withStyle(ChatFormatting.GRAY)));
            return m;
        }

        /** A prensa bate a cada segundo: junta de 4 em 4 (2.13.4; era 9) em todos os níveis. */
        void tick(ServerLevel l) {
            if (++batida % 20 != 0) return;
            boolean fez = false;
            Tropa cor = null;
            for (Tropa t : Tropa.values()) {
                long[] e = estoque[t.ordinal()];
                for (int n = 0; n < alvo; n++) {
                    if (e[n] >= Essencias.JUNTA) {
                        long k = e[n] / Essencias.JUNTA;
                        e[n] -= k * Essencias.JUNTA;
                        e[n + 1] += k;
                        fez = true;
                        cor = t;
                    }
                }
            }
            if (!fez) return;
            setChanged();
            BlockPos p = getBlockPos();
            l.playSound(null, p, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 0.7f);
            int c = cor.cor;
            l.sendParticles(new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f), 1.2f),
                    p.getX() + 0.5, p.getY() + 0.55, p.getZ() + 0.5, 14, 0.18, 0.12, 0.18, 0.02);
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putInt("emocao", emocao);
            tag.putInt("alvo", alvo);
            for (Tropa t : Tropa.values()) tag.putLongArray(t.nome, estoque[t.ordinal()]);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            emocao = Math.floorMod(tag.getInt("emocao"), Tropa.values().length);
            alvo = tag.contains("alvo") ? Math.max(3, Math.min(5, tag.getInt("alvo"))) : 5;
            for (Tropa t : Tropa.values()) {
                long[] a = tag.getLongArray(t.nome);
                for (int n = 0; n < Essencias.NIVEIS && n < a.length; n++) estoque[t.ordinal()][n] = a[n];
            }
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction d) {
            if (c == ForgeCapabilities.ITEM_HANDLER) return cap.cast();
            return super.getCapability(c, d);
        }

        @Override
        public void invalidateCaps() {
            super.invalidateCaps();
            cap.invalidate();
        }
    }

    /** Para funis e canos: entra qualquer essência; sai só o bloco maciço pronto. */
    private record Funil(BE be) implements IItemHandler {
        public int getSlots() { return 2; }

        public @NotNull ItemStack getStackInSlot(int s) {
            if (s != 1) return ItemStack.EMPTY;
            for (Tropa t : Tropa.values()) {
                long q = be.estoque[t.ordinal()][be.alvo];
                if (q > 0) return Essencias.de(be.alvo, t, (int) Math.min(q, be.alvo >= 5 ? 1 : 64));
            }
            return ItemStack.EMPTY;
        }

        public @NotNull ItemStack insertItem(int s, @NotNull ItemStack st, boolean sim) {
            if (s != 0 || !isItemValid(0, st)) return st;
            if (!sim) be.colocar(st.copy());
            return ItemStack.EMPTY;
        }

        public @NotNull ItemStack extractItem(int s, int q, boolean sim) {
            if (s != 1 || q <= 0) return ItemStack.EMPTY;
            ItemStack x = getStackInSlot(1);
            if (x.isEmpty()) return ItemStack.EMPTY;
            x.setCount(Math.min(x.getCount(), q));
            if (!sim) be.tirarPronto(x.getCount());
            return x;
        }

        public int getSlotLimit(int s) { return 64; }

        public boolean isItemValid(int s, @NotNull ItemStack st) {
            return s == 0 && (st.is(GuildaItems.ESSENCIA.get()) || (Essencias.nivel(st) >= 0 && Essencias.tropa(st) != null));
        }
    }
}
