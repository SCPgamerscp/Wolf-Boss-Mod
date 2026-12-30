package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

public enum StormfangArmorMaterial implements ArmorMaterial {
    STORMFANG;

    private static final int[] BASE_DURABILITY = {13, 15, 16, 11};
    private static final int[] PROTECTION = {5, 8, 9, 5}; // Boots 5, Leggings 8

    @Override public int getDurabilityForType(ArmorItem.Type type) { return BASE_DURABILITY[type.getSlot().getIndex()] * 65; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return PROTECTION[type.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return 22; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(WolfBossMod.STORMFANG_TUSK.get()); }
    @Override public String getName() { return WolfBossMod.MODID + ":stormfang"; }
    @Override public float getToughness() { return 4.0F; }
    @Override public float getKnockbackResistance() { return 0.25F; }
}
