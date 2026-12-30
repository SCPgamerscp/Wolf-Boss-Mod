package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 森の豊王の加護 (Bear King's Blessing):
 * Granted by eating 森の豊王の至高ケーキ (20 minutes):
 * - 99.5% incoming damage reduction (* 0.005F)
 * - 4x outgoing attack damage (* 4.0F)
 * - 4x healing received (* 4.0F)
 * Stacks multiplicatively with Underworld Blessing and Yokai Blessing.
 */
public class BearKingBlessingEffect extends MobEffect {
    public BearKingBlessingEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x2ECC5A);
    }
}
