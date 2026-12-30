package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

public enum WolfKingArmorMaterial implements ArmorMaterial {
    WOLF_KING;

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return 1200;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return type == ArmorItem.Type.CHESTPLATE ? 10 : 5;
    }

    @Override
    public int getEnchantmentValue() {
        return 18;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(WolfBossMod.WOLF_KING_FANG.get());
    }

    @Override
    public String getName() {
        return WolfBossMod.MODID + ":wolf_king";
    }

    @Override
    public float getToughness() {
        return 4.0F;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.25F;
    }
}
