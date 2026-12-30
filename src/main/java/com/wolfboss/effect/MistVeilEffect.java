package com.wolfboss.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class MistVeilEffect extends MobEffect {
    public MistVeilEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x72D5FF);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                "72d5ff01-4f2e-4f10-9a14-123456789abe",
                0.22D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CLOUD,
                    entity.getX(), entity.getY() + 0.4D, entity.getZ(),
                    2, 0.35D, 0.2D, 0.35D, 0.01D);
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 5 == 0;
    }
}
