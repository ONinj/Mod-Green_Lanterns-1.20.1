package com.lanterna.hall;

import com.lanterna.LanternaMod;
import com.lanterna.registry.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.RegistryObject;

public final class HallEntities {
    public static final RegistryObject<EntityType<EstatuaEntity>> ESTATUA = ModEntities.ENTITIES.register("estatua_heroi",
            () -> EntityType.Builder.<EstatuaEntity>of(EstatuaEntity::new, MobCategory.MISC)
                    .sized(0.8f, 2.4f).clientTrackingRange(10).updateInterval(40).fireImmune()
                    .build(LanternaMod.id("estatua_heroi").toString()));

    public static void init() {}

    private HallEntities() {}
}
