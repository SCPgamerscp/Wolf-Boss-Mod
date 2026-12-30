package com.wolfboss.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class SanctuaryCrownItem extends ArmorItem {
    public SanctuaryCrownItem(Properties props) {
        super(SanctuaryArmorMaterial.SANCTUARY_CROWN, Type.HELMET, props);
    }

    @Override
    public void onArmorTick(ItemStack stack, Level level, Player player) {
        if (!level.isClientSide) {
            MobEffectInstance reg = player.getEffect(MobEffects.REGENERATION);
            if (reg == null || reg.getDuration() < 100 || reg.getAmplifier() < 1) {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 1, false, true, true));
            }
            if (player.hasEffect(MobEffects.WEAKNESS)) {
                player.removeEffect(MobEffects.WEAKNESS);
            }
            if (player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.sanctuary_crown"));
    }
}
