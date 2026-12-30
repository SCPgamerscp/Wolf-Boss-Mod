package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 猛回転 (Violent Spin):
 * Rapidly rotates the affected entity's Yaw every tick (both client camera for players
 * and body/head rotation for mobs in Mob Battles).
 */
public class ViolentSpinEffect extends MobEffect {
    public ViolentSpinEffect() {
        super(MobEffectCategory.HARMFUL, 0x3AD5FF);
    }
}
