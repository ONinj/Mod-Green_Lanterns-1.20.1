package com.lanterna.rede;

import com.lanterna.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class LigacaoBlock extends BaseEntityBlock {
    private final Supplier<BlockEntityType<? extends LigacaoBE>> tipo;

    public LigacaoBlock(Properties p, Supplier<BlockEntityType<? extends LigacaoBE>> tipo) {
        super(p);
        this.tipo = tipo;
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return tipo.get().create(pos, s);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) {
        if (level.isClientSide || t != tipo.get()) return null;
        return (l, p, st, be) -> ((LigacaoBE) be).tickServidor();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity quem, ItemStack st) {
        super.setPlacedBy(level, pos, s, quem, st);
        if (!level.isClientSide && quem instanceof Player p && level.getBlockEntity(pos) instanceof LigacaoBE be) {
            be.dono = p.getUUID();
            be.setChanged();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof LigacaoBE be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) p;
        if (!be.podeMexer(sp)) {
            sp.displayClientMessage(Component.translatable("rede.lanterna.nao_e_seu"), true);
            return InteractionResult.CONSUME;
        }
        if (be instanceof BauLigadoBE b && !sp.isShiftKeyDown()) {
            sp.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, b.inv),
                    Component.translatable(b.nome.isEmpty() ? "block.lanterna.bau_interligado" : "rede.lanterna.bau_titulo", b.nome)));
            return InteractionResult.CONSUME;
        }
        abrirConfig(sp, be, null);
        return InteractionResult.CONSUME;
    }

    public static void abrirConfig(ServerPlayer sp, LigacaoBE be, @Nullable Component erro) {
        Component info = erro != null ? erro : be.info();
        java.util.List<RedePackets.Item> lista = new java.util.ArrayList<>();
        for (Redes.Rede r : Redes.get(sp.server).lista(be.tipoRede()))
            lista.add(new RedePackets.Item(r.nome(), r.donoNome(), r.temSenha(), r.dono().equals(sp.getUUID())));
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp),
                new RedePackets.Abrir(be.getBlockPos(), be.tipo(), be.nome, be.global, be.central, be.carregar, Component.Serializer.toJson(info), lista));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState novo, boolean moving) {
        if (!s.is(novo.getBlock()) && level.getBlockEntity(pos) instanceof BauLigadoBE b) b.soltar();
        super.onRemove(s, level, pos, novo, moving);
    }
}
