package com.lanterna.essencia;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.registry.ModBlockEntities;
import com.lanterna.registry.ModBlocks;
import com.lanterna.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 2.8.0: as essências de cada emoção e a compactação (no estilo da matéria vermelha: 4 viram 1, cinco vezes; até a 2.13.3 eram 9).
 *
 *  nível 0  Essência de <emoção>             (sai do Compactador, trocando Essência de Poder 1 por 1)
 *  nível 1  Essência Condensada de <emoção>  4 × nível 0
 *  nível 2  Cristal de <emoção>              4 × nível 1
 *  nível 3  Núcleo de <emoção>               4 × nível 2
 *  nível 4  Coração de <emoção>              4 × nível 3
 *  nível 5  <Emoção>                         4 × nível 4 — o bloco maciço (ex.: "Medo"), que reconstrói a Bateria
 *
 * A emoção fica no item (NBT "emocao" = nome da Tropa em português) e pinta o item na cor dela.
 */
public final class Essencias {
    /** 2.13.4: quantas essências de um nível viram 1 do nível seguinte (bloco maciço = 4^5 = 1024 essências). */
    public static final int JUNTA = 4;

    public static final int NIVEIS = 6;
    public static final String NBT = "emocao";

    @SuppressWarnings("unchecked")
    public static final RegistryObject<Item>[] NIVEL = new RegistryObject[NIVEIS];

    static {
        for (int i = 0; i < NIVEIS; i++) {
            final int n = i;
            NIVEL[i] = ModItems.ITEMS.register("essencia_emocional_" + i, () -> new EssenciaItem(
                    new Item.Properties().rarity(n >= 5 ? Rarity.EPIC : n >= 3 ? Rarity.RARE : Rarity.UNCOMMON).stacksTo(n >= 5 ? 1 : 64), n));
        }
    }

    public static final RegistryObject<Block> COMPACTADOR = ModBlocks.BLOCKS.register("compactador_emocional",
            () -> new CompactadorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f, 12f)
                    .sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 9)));
    public static final RegistryObject<Item> COMPACTADOR_ITEM = ModItems.ITEMS.register("compactador_emocional",
            () -> new BlockItem(COMPACTADOR.get(), new Item.Properties().rarity(Rarity.RARE)) {
                @Override
                public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
                    tip.add(Component.translatable("block.lanterna.compactador_emocional.desc").withStyle(ChatFormatting.GRAY));
                }
            });
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CompactadorBlock.BE>> COMPACTADOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("compactador_emocional",
            () -> BlockEntityType.Builder.of(CompactadorBlock.BE::new, COMPACTADOR.get()).build(null));

    /** A emoção de cada Tropa (chave de tradução "emocao.lanterna.<tropa>"). */
    public static Component emocao(Tropa t) { return Component.translatable("emocao.lanterna." + t.nome); }

    @Nullable
    public static Tropa tropa(ItemStack s) {
        CompoundTag t = s.getTag();
        if (t == null) return null;
        String n = t.getString(NBT);
        for (Tropa x : Tropa.values()) if (x.nome.equals(n)) return x;
        return null;
    }

    public static int nivel(ItemStack s) { return s.getItem() instanceof EssenciaItem e ? e.nivel : -1; }

    public static ItemStack de(int nivel, Tropa t, int qtd) {
        ItemStack s = new ItemStack(NIVEL[nivel].get(), qtd);
        s.getOrCreateTag().putString(NBT, t.nome);
        return s;
    }

    /** Todas as variações (para a aba do criativo e o JEI). */
    public static List<ItemStack> todas() {
        List<ItemStack> l = new ArrayList<>();
        for (Tropa t : Tropa.values()) for (int i = 0; i < NIVEIS; i++) l.add(de(i, t, 1));
        return l;
    }

    public static void init() {}

    private Essencias() {}

    public static class EssenciaItem extends Item {
        public final int nivel;

        public EssenciaItem(Properties p, int nivel) {
            super(p);
            this.nivel = nivel;
        }

        @Override
        public Component getName(ItemStack s) {
            Tropa t = tropa(s);
            if (t == null) return Component.translatable("item.lanterna.essencia_emocional_" + nivel, "?");
            return Component.translatable("item.lanterna.essencia_emocional_" + nivel, emocao(t)).withStyle(st -> st.withColor(t.cor));
        }

        @Override
        public boolean isFoil(ItemStack s) { return nivel >= 4; }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level l, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand mao) {
            ItemStack s = p.getItemInHand(mao);
            if (nivel == 5 && !l.isClientSide && p instanceof net.minecraft.server.level.ServerPlayer sp && Reconstrucao.usar(sp, s))
                return net.minecraft.world.InteractionResultHolder.consume(s);
            return super.use(l, p, mao);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.translatable(nivel == 5 ? "item.lanterna.essencia_emocional.desc_final" : "item.lanterna.essencia_emocional.desc", nivel)
                    .withStyle(ChatFormatting.GRAY));
            if (nivel == 5) tip.add(Component.translatable("item.lanterna.essencia_emocional.desc_bateria").withStyle(ChatFormatting.GOLD));
        }
    }
}
