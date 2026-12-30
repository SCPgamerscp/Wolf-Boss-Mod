package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 肉体腐敗 (Flesh Decay):
 * Reduces movement speed by 60% and attack damage by 60% for both players and mobs.
 */
public class FleshDecayEffect extends MobEffect {
    public FleshDecayEffect() {
        super(MobEffectCategory.HARMFUL, 0x5B2A2A);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                "91a2c3d4-5e6f-4789-a012-3456789abcde",
                -0.60D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
        this.addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                "92b3c4d5-6f70-4890-b123-456789abcdef",
                -0.60D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
    }
}
