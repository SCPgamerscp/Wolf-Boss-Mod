package com.wolfboss.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 大妖怪の毒 (Yokai Poison):
 * Deals 15 magic damage every second (20 ticks) to both players and mobs (Mob Battle compatible).
 */
public class YokaiPoisonEffect extends MobEffect {
    public YokaiPoisonEffect() {
        super(MobEffectCategory.HARMFUL, 0x9C28D6);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && entity.isAlive()) {
            // Reset brief i-frames so the 15 magic damage/sec ticks reliably even during intense combat
            entity.invulnerableTime = 0;
            entity.hurt(entity.damageSources().magic(), 15.0F);
            if (entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.WITCH,
                        entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                        8, 0.45D, 0.5D, 0.45D, 0.04D);
            }
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }
}
