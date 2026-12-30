package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

public enum SanctuaryArmorMaterial implements ArmorMaterial {
    SANCTUARY_CROWN;

    @Override public int getDurabilityForType(ArmorItem.Type type) { return 1400; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return 7; }
    @Override public int getEnchantmentValue() { return 22; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_GOLD; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(WolfBossMod.DEER_KING_ANTLER.get()); }
    @Override public String getName() { return WolfBossMod.MODID + ":sanctuary_crown"; }
    @Override public float getToughness() { return 4.0F; }
    @Override public float getKnockbackResistance() { return 0.25F; }
}
