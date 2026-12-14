package com.lanterna.morte.bolha;

import com.lanterna.LanternaMod;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.item.PowerRingItem;
import com.lanterna.power.EquipmentHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BolhaRegistro {
    private BolhaRegistro() {}

    public static final RegistryObject<EntityType<BolhaItens>> BOLHA = com.lanterna.registry.ModEntities.ENTITIES.register("bolha_itens",
            () -> EntityType.Builder.<BolhaItens>of(BolhaItens::new, MobCategory.MISC).sized(1.6f, 1.6f)
                    .clientTrackingRange(10).updateInterval(20).fireImmune().build(LanternaMod.id("bolha_itens").toString()));

    public static void init() {}

    /** Depois das outras regras da morte (anel que volta, bateria, chaves de nave): o que sobrou vai para a bolha. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void aoMorrer(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isCanceled()) return;
        if (p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) || e.getDrops().isEmpty()) return;
        List<ItemStack> itens = new ArrayList<>();
        ItemStack anelFora = ItemStack.EMPTY;
        int cor = -1;
        ItemStack noDedo = EquipmentHelper.ring(p);
        if (noDedo.getItem() instanceof PowerRingItem) cor = PowerRingItem.getColor(noDedo);
        for (Iterator<ItemEntity> it = e.getDrops().iterator(); it.hasNext(); ) {
            ItemStack s = it.next().getItem();
            if (s.isEmpty()) continue;
            if (anelFora.isEmpty() && s.getItem() instanceof PowerRingItem && s.hasTag() && s.getTag().getBoolean("lanterna_caiu_dedo")) {
                anelFora = s.copy();
                anelFora.getTag().remove("lanterna_caiu_dedo");
                if (cor < 0) cor = PowerRingItem.getColor(s);
            } else itens.add(s.copy());
            it.remove();
        }
        if (cor < 0) {
            // sem anel: usa a cor da Tropa se ele tiver uma; senão, verde
            var d = ModCapabilities.get(p).orElse(null);
            cor = 0x2BFF88;
            if (d != null && d.color() != 0) cor = d.color();
        }
        if (itens.isEmpty() && anelFora.isEmpty()) return;
        double y = Math.max(p.getY() + 0.6, p.level().getMinBuildHeight() + 2);
        BolhaItens.criar((ServerLevel) p.level(), p.getX(), y, p.getZ(), p.getUUID(), p.getGameProfile().getName(), cor & 0xFFFFFF, itens, anelFora);
        p.sendSystemMessage(Component.translatable("bolha.lanterna.morte", p.getBlockX(), p.getBlockY(), p.getBlockZ()).withStyle(s -> s.withColor(0xBBBBBB)));
    }
}
