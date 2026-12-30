package com.wolfboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class WolfDreadEffect extends MobEffect {
    public WolfDreadEffect() {
        super(MobEffectCategory.HARMFUL, 0x3D234D);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                "91a4d17c-4f2e-4f10-9a14-123456789abc",
                -0.15D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
        this.addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                "91a4d17c-4f2e-4f10-9a14-123456789abd",
                -0.15D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
    }
}
