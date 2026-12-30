package com.wolfboss.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 牛丼 (Gyudon - Combat Support Food):
 * Can be eaten even when full; grants Resistance III, Regeneration III, and Strength IV for 8 minutes (9600 ticks).
 */
public class GyudonItem extends Item {
    public static final int DURATION_TICKS = 8 * 60 * 20; // 8 minutes = 9600 ticks

    public static final FoodProperties GYUDON_FOOD = new FoodProperties.Builder()
            .nutrition(12)
            .saturationMod(1.0F)
            .alwaysEat()
            .effect(() -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DURATION_TICKS, 2, false, true, true), 1.0F)
            .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, DURATION_TICKS, 2, false, true, true), 1.0F)
            .effect(() -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, DURATION_TICKS, 3, false, true, true), 1.0F)
            .build();

    public GyudonItem(Properties properties) {
        super(properties.food(GYUDON_FOOD));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.gyudon").withStyle(ChatFormatting.GOLD));
    }
}
