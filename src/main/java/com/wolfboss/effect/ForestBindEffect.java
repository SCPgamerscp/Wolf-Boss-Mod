package com.wolfboss.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class ForestBindEffect extends MobEffect {
    public ForestBindEffect() {
        super(MobEffectCategory.HARMFUL, 0x2E8B57);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                "52f8d201-4f2e-4f10-9a14-987654321abc",
                -0.92D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    entity.getX(), entity.getY() + 0.5D, entity.getZ(),
                    3, 0.45D, 0.4D, 0.45D, 0.02D);
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 6 == 0;
    }
}
