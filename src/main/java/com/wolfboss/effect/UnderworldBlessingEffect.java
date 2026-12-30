package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 冥府の加護 (Underworld Blessing):
 * Granted by 冥府の霊薬 for 20 minutes: 90% damage reduction and 3x attack damage.
 * Enforced cleanly in BossEventHandlers.onLivingHurt.
 */
public class UnderworldBlessingEffect extends MobEffect {
    public UnderworldBlessingEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x35F2DF);
    }
}
