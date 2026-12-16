package com.lanterna.energia;

import com.lanterna.lore.LoreItems;
import com.lanterna.mogo.JadeViva;
import com.lanterna.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 2.14.0: o que a Mineradora da guilda pode farmar, além da Essência de Poder. Vale em qualquer planeta (não importa
 * se o item nasce lá): os minérios e coletáveis do mod, os minérios do Minecraft e os de outros mods (tags
 * forge:raw_materials e forge:gems). Drops de chefe nunca entram. A lista é a mesma no jogo e no servidor.
 */
public final class MineradoraAlvos {
    private static final TagKey<Item> BRUTOS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "raw_materials"));
    private static final TagKey<Item> GEMAS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "gems"));

    /** Coletáveis do próprio mod (minérios dos planetas e materiais). */
    private static List<Supplier<? extends Item>> doMod() {
        List<Supplier<? extends Item>> l = new ArrayList<>(List.of(
                LoreItems.IRA_BRUTA, LoreItems.AMBAR_DA_POSSE, LoreItems.FRAGMENTO_DE_PAVOR, LoreItems.JADE_ESTELAR,
                LoreItems.PEROLA_DO_AMANHA, LoreItems.LAGRIMA_INDIGO, LoreItems.CRISTAL_DEVOTO, LoreItems.OBSIDIANA_DO_FIM,
                ModItems.FRAGMENTO_ESTELAR, ModItems.ALIEN_ALLOY, EnergiaRegistro.CRISTAL_BRUTO, LoreItems.ERVA_TALEUN));
        if (JadeViva.ITEM != null) l.add(JadeViva.ITEM);
        return l;
    }

    private static final Item[] VANILLA = {Items.COAL, Items.RAW_IRON, Items.RAW_COPPER, Items.RAW_GOLD, Items.REDSTONE,
            Items.LAPIS_LAZULI, Items.QUARTZ, Items.GLOWSTONE_DUST, Items.AMETHYST_SHARD, Items.PRISMARINE_CRYSTALS,
            Items.FLINT, Items.CLAY_BALL, Items.EMERALD, Items.DIAMOND, Items.ANCIENT_DEBRIS};

    /** A lista em ordem: primeiro os do mod, depois os do Minecraft, depois os de outros mods. */
    public static List<Item> lista() {
        Set<Item> s = new LinkedHashSet<>();
        for (Supplier<? extends Item> r : doMod()) try { Item i = r.get(); if (i != null) s.add(i); } catch (Throwable ignored) {}
        for (Item i : VANILLA) s.add(i);
        for (Item i : ForgeRegistries.ITEMS) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(i);
            if (id == null || id.getNamespace().equals("lanterna")) continue;   // do mod, só os da lista acima
            ItemStack st = new ItemStack(i);
            if (st.is(BRUTOS) || st.is(GEMAS)) s.add(i);
        }
        return new ArrayList<>(s);
    }

    public static boolean permitido(Item i) {
        return i != null && i != Items.AIR && lista().contains(i);
    }

    /**
     * Quanto de cada leva sai deste item, em relação à Essência (1 = o mesmo número). Os comuns saem em dobro, os
     * valiosos bem menos.
     */
    public static double fator(Item i) {
        if (i == Items.ANCIENT_DEBRIS) return 0.2;
        if (i == Items.DIAMOND) return 0.34;
        if (i == Items.EMERALD || i == Items.RAW_GOLD) return 0.5;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(i);
        Rarity r = new ItemStack(i).getRarity();
        if (id != null && id.getNamespace().equals("lanterna")) {
            return switch (r) {
                case EPIC -> 0.15;
                case RARE -> 0.25;
                case UNCOMMON -> 0.5;
                default -> 1.0;
            };
        }
        return switch (r) {
            case EPIC -> 0.15;
            case RARE -> 0.25;
            case UNCOMMON -> 0.5;
            default -> 2.0;
        };
    }

    private MineradoraAlvos() {}
}
