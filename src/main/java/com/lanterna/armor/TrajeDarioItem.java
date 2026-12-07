package com.lanterna.armor;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;

/**
 * 1.6.0: o uniforme 3D do Dario Vale (ferramentas/modelo_dario.py): traje_dario (Lanterna Verde) e
 * traje_dario_parallax (verde e dourado, depois de drenar a Bateria Central). A entidade do Dario veste sozinha
 * (RaceEntity.setRole); as peças não aparecem no menu criativo.
 */
public class TrajeDarioItem extends UniformeTropaItem {
    private final boolean parallax;

    public TrajeDarioItem(Type type, boolean parallax) {
        super(ModArmorMaterials.TROPA_VERDE, type, new Item.Properties(), "verde");
        this.parallax = parallax;
    }

    @Override
    public String arquivo() { return parallax ? "traje_dario_parallax" : "traje_dario"; }

    @Override
    public String getArmorTexture(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.Entity entity,
                                  net.minecraft.world.entity.EquipmentSlot slot, String type) {
        return "lanterna:textures/item/armor/" + arquivo() + ".png";
    }

    /** Veste (ou troca) o traje do Dario conforme o papel: "dario" = verde; "dario_memoria"/"dario_parallax" = Parallax. */
    public static void vestir(net.minecraft.world.entity.Mob e, String role) {
        if (!role.startsWith("dario")) return;
        boolean px = !role.equals("dario");
        var pecas = px ? new Item[]{ModArmorItems.DARIO_PX_HELMET.get(), ModArmorItems.DARIO_PX_CHESTPLATE.get(), ModArmorItems.DARIO_PX_LEGGINGS.get(), ModArmorItems.DARIO_PX_BOOTS.get()}
                : new Item[]{ModArmorItems.DARIO_HELMET.get(), ModArmorItems.DARIO_CHESTPLATE.get(), ModArmorItems.DARIO_LEGGINGS.get(), ModArmorItems.DARIO_BOOTS.get()};
        var slots = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            e.setItemSlot(slots[i], new net.minecraft.world.item.ItemStack(pecas[i]));
            e.setDropChance(slots[i], 0f);
        }
    }
}
