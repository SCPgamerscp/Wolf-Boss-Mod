package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 地獄森の王の加護 (Blessing of the Hell Forest King):
 * Granted by eating 地獄森の王の至高クッキー (2 hours = 144,000 ticks):
 * - 99.99% incoming damage reduction (* 0.0001F)
 * - 10x outgoing attack damage (* 10.0F)
 * - 10x healing received (* 10.0F)
 * Stacks multiplicatively with Underworld, Yokai, and Bear King blessings.
 */
public class HellDragonBlessingEffect extends MobEffect {
    public HellDragonBlessingEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xE62E2D);
    }
}
