package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 衰弱の腐敗 (Wither Rot):
 * Amplifies all Wither damage taken by 5x (enforced in BossEventHandlers.onLivingHurt).
 */
public class WitherRotEffect extends MobEffect {
    public WitherRotEffect() {
        super(MobEffectCategory.HARMFUL, 0x7A28B8);
    }
}
