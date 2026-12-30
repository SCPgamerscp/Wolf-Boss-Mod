package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 墜落の呪い (Curse of Plummeting):
 * Multiplies incoming fall damage by 30x in BossEventHandlers.
 */
public class FallCurseEffect extends MobEffect {
    public FallCurseEffect() {
        super(MobEffectCategory.HARMFUL, 0x8A2BE2);
    }
}
