package com.wolfboss.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class StormfangLeggingsItem extends ArmorItem {
    public StormfangLeggingsItem(Properties props) {
        super(StormfangArmorMaterial.STORMFANG, Type.LEGGINGS, props);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.stormfang_leggings"));
    }
}
