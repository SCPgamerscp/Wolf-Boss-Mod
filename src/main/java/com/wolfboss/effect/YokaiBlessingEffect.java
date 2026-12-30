package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 大妖怪の加護 (Yokai Blessing):
 * Granted by 大妖怪の秘薬 for 10 minutes: 99% damage reduction & 3x healing received.
 * Enforced in BossEventHandlers (onLivingHurt & onLivingHeal).
 */
public class YokaiBlessingEffect extends MobEffect {
    public YokaiBlessingEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xFFB833);
    }
}
