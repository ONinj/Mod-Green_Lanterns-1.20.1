package com.lanterna;

import com.lanterna.capability.ModCapabilities;
import com.lanterna.network.ModNetwork;
import com.lanterna.registry.ModBlockEntities;
import com.lanterna.registry.ModBlocks;
import com.lanterna.registry.ModCreativeTabs;
import com.lanterna.registry.ModItems;
import com.lanterna.registry.ModEntities;
import com.lanterna.registry.ModMenus;
import com.lanterna.registry.ModParticles;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(LanternaMod.MODID)
public class LanternaMod {
    public static final String MODID = "lanterna";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LanternaMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Lore (raças, bosses, minérios, missões) e construtos: os registros ficam nos campos estáticos
        com.lanterna.lore.LoreBlocks.init();
        com.lanterna.lore.LoreItems.init();
        com.lanterna.essencia.Essencias.init();
        com.lanterna.lore.LoreEntities.init();
        com.lanterna.construct.ConstructRegistry.init();
        com.lanterna.construct.oficina.OficinaRegistro.init();
        com.lanterna.especies.EspeciesEntities.init();
        com.lanterna.tropa.TropaEntities.init();
        com.lanterna.hall.HallEntities.init();
        com.lanterna.tropa.TropaItems.init();
        com.lanterna.naves.bloco.NaveBlocks.init();
        com.lanterna.guilda.GuildaItems.init();
        com.lanterna.rede.RedeLuz.init();
        com.lanterna.morte.bolha.BolhaRegistro.init();
        com.lanterna.energia.EnergiaRegistro.init(modBus);
        com.lanterna.mogo.JadeViva.init();
        com.lanterna.mogo.MogoBlocos.init();
        com.lanterna.mogo.MogoEntidades.init();
        com.lanterna.naves.NaveEntities.init();

        ModBlocks.BLOCKS.register(modBus);
        com.lanterna.registry.ModStructures.TYPES.register(modBus);
        com.lanterna.registry.ModStructures.PIECES.register(modBus);
        com.lanterna.registry.ModStructures.FEATURES.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        com.lanterna.armor.ModArmorItems.register(modBus);
        com.lanterna.armor.ModTrajes.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        com.lanterna.baterias.ModBaterias.register(modBus); // Baterias Centrais das 7 Tropas
        ModMenus.MENUS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        com.lanterna.registry.ModSounds.SONS.register(modBus);
        com.lanterna.construct.ModEfeitos.init(modBus);

        modBus.addListener(this::commonSetup);
        modBus.addListener(ModCapabilities::register);
        modBus.addListener(com.lanterna.mission.LoreCapability::register);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, LanternaConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // as missões guardam os pontos no desenho antigo dos planetas; precisam nascer antes de qualquer mundo abrir
        // (num servidor, se nascessem depois, os marcadores ficariam nos lugares velhos)
        event.enqueueWork(() -> com.lanterna.mission.Missions.all().size());
        event.enqueueWork(ModNetwork::register);
        event.enqueueWork(com.lanterna.rede.RedeLuz::setup);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
