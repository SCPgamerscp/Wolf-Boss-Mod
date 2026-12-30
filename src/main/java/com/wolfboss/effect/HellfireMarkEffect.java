package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 業火の呪印 (Hellfire Mark):
 * Multiplies incoming fire damage by 50 * level (50 * (amplifier + 1)) in BossEventHandlers.
 * Scales up to Lv.7 across Erimaki Dragon's 12 phases (duration: 1 minute).
 */
public class HellfireMarkEffect extends MobEffect {
    public HellfireMarkEffect() {
        super(MobEffectCategory.HARMFUL, 0xFF4500);
    }
}
