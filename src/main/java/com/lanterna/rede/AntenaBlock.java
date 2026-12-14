package com.lanterna.rede;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

import java.util.function.Supplier;

/**
 * 2.13.0: Roteador e Receptor de Luz no formato de cabo (como os do Mekanism): um miolo pequeno e um braço de cabo
 * para cada lado onde encosta um bloco que guarda, envia ou recebe energia.
 */
public class AntenaBlock extends LigacaoBlock {
    public static final BooleanProperty[] LADOS = {BlockStateProperties.DOWN, BlockStateProperties.UP, BlockStateProperties.NORTH,
            BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST};
    private final VoxelShape[] formas = new VoxelShape[64];

    /** @param miolo meia-largura do miolo em pixels (Roteador 3, Receptor 2) */
    public AntenaBlock(Properties p, Supplier<BlockEntityType<? extends LigacaoBE>> tipo, int miolo) {
        super(p, tipo);
        BlockState s = stateDefinition.any();
        for (BooleanProperty b : LADOS) s = s.setValue(b, false);
        registerDefaultState(s);
        double a = 8 - miolo, z = 8 + miolo, c0 = 6.5, c1 = 9.5;
        VoxelShape nucleo = Block.box(a, a, a, z, z, z);
        VoxelShape[] braco = {
                Block.box(c0, 0, c0, c1, a, c1), Block.box(c0, z, c0, c1, 16, c1),
                Block.box(c0, c0, 0, c1, c1, a), Block.box(c0, c0, z, c1, c1, 16),
                Block.box(0, c0, c0, a, c1, c1), Block.box(z, c0, c0, 16, c1, c1)};
        for (int m = 0; m < 64; m++) {
            VoxelShape v = nucleo;
            for (int i = 0; i < 6; i++) if ((m & (1 << i)) != 0) v = Shapes.or(v, braco[i]);
            formas[m] = v;
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LADOS);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int m = 0;
        for (int i = 0; i < 6; i++) if (s.getValue(LADOS[i])) m |= 1 << i;
        return formas[m];
    }

    private static boolean energia(BlockGetter level, BlockPos pos, Direction d) {
        if (level.getBlockState(pos.relative(d)).getBlock() instanceof AntenaBlock) return true;
        BlockEntity be = level.getBlockEntity(pos.relative(d));
        return be != null && be.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).isPresent();
    }

    private BlockState ligar(BlockState s, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.values()) s = s.setValue(LADOS[d.ordinal()], energia(level, pos, d));
        return s;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return ligar(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState s, Direction d, BlockState viz, LevelAccessor level, BlockPos pos, BlockPos vpos) {
        return s.setValue(LADOS[d.ordinal()], energia(level, pos, d));
    }

    @Override
    public void onNeighborChange(BlockState s, net.minecraft.world.level.LevelReader level, BlockPos pos, BlockPos vizinho) {
        // a máquina vizinha pode ganhar ou perder energia sem trocar de bloco (BE carregou): confere de novo
        if (level instanceof net.minecraft.world.level.Level l && !l.isClientSide) {
            BlockState n = ligar(s, l, pos);
            if (n != s) l.setBlock(pos, n, 3);
        }
    }
}
