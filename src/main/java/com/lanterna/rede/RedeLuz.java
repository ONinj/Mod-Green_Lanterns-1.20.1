package com.lanterna.rede;

import com.lanterna.LanternaMod;
import com.lanterna.registry.ModBlockEntities;
import com.lanterna.registry.ModBlocks;
import com.lanterna.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 2.10.1 Rede de Luz: Roteador de Luz (recebe a energia das máquinas), Receptor de Luz (solta essa energia em outro
 * lugar, até em outro planeta) e o Baú Interligado (Pontos mandam os itens para o Central da mesma rede).
 * As redes têm nome e são da guilda do dono (ou do próprio jogador sem guilda). Os três podem manter o chunk carregado.
 */
public final class RedeLuz {
    private RedeLuz() {}

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).sound(SoundType.NETHERITE_BLOCK)
                .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7);
    }

    public static final RegistryObject<Block> ROTEADOR = ModBlocks.BLOCKS.register("roteador_luz",
            () -> new AntenaBlock(props(), () -> RedeLuz.ROTEADOR_BE.get(), 3));
    public static final RegistryObject<Block> RECEPTOR = ModBlocks.BLOCKS.register("receptor_luz",
            () -> new AntenaBlock(props(), () -> RedeLuz.RECEPTOR_BE.get(), 2));
    public static final RegistryObject<Block> BAU = ModBlocks.BLOCKS.register("bau_interligado",
            () -> new BauLigadoBlock(props().lightLevel(s -> 4), () -> RedeLuz.BAU_BE.get()));

    public static final RegistryObject<BlockEntityType<RoteadorBE>> ROTEADOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("roteador_luz",
            () -> BlockEntityType.Builder.of(RoteadorBE::new, ROTEADOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<ReceptorBE>> RECEPTOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("receptor_luz",
            () -> BlockEntityType.Builder.of(ReceptorBE::new, RECEPTOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<BauLigadoBE>> BAU_BE = ModBlockEntities.BLOCK_ENTITIES.register("bau_interligado",
            () -> BlockEntityType.Builder.of(BauLigadoBE::new, BAU.get()).build(null));

    public static final RegistryObject<Item> ROTEADOR_ITEM = item("roteador_luz", ROTEADOR);
    public static final RegistryObject<Item> RECEPTOR_ITEM = item("receptor_luz", RECEPTOR);
    public static final RegistryObject<Item> BAU_ITEM = item("bau_interligado", BAU);

    private static RegistryObject<Item> item(String nome, RegistryObject<Block> b) {
        return ModItems.ITEMS.register(nome, () -> new BlockItem(b.get(), new Item.Properties().rarity(Rarity.UNCOMMON)) {
            @Override
            public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
                tip.add(Component.translatable("block.lanterna." + nome + ".desc").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    public static void init() {}

    /** Mantém os tickets de chunk entre reinícios (o próprio bloco tira o ticket quando é quebrado ou desligado). */
    public static void setup() {
        ForgeChunkManager.setForcedChunkLoadingCallback(LanternaMod.MODID, (level, helper) -> {});
    }

    // ---------------- blocos vivos (carregados) ----------------
    private static final Set<LigacaoBE> VIVOS = Collections.newSetFromMap(new WeakHashMap<>());

    static void entrar(LigacaoBE be) {
        VIVOS.add(be);
    }

    static void sair(LigacaoBE be) {
        VIVOS.remove(be);
    }

    /** Blocos carregados da mesma rede (mesmo dono/guilda e mesmo nome), de qualquer dimensão. */
    public static <T extends LigacaoBE> List<T> daRede(String chave, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        if (chave == null) return l;
        for (LigacaoBE be : new ArrayList<>(VIVOS))
            if (tipo.isInstance(be) && !be.isRemoved() && chave.equals(be.chave())) l.add(tipo.cast(be));
        return l;
    }

    static void carregar(ServerLevel sl, LigacaoBE be, boolean sim) {
        ChunkPos c = new ChunkPos(be.getBlockPos());
        ForgeChunkManager.forceChunk(sl, LanternaMod.MODID, be.getBlockPos(), c.x, c.z, sim, true);
    }
}
