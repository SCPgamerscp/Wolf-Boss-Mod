package com.wolfboss.effect;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

/**
 * 致死的出血 (Lethal Bleeding):
 * Deals 15 * level (15 * (amplifier + 1)) magic damage every second (20 ticks)
 * to both players and mobs (Mob Battle compatible).
 */
public class LethalBleedingEffect extends MobEffect {
    private static final DustParticleOptions BLOOD_DUST =
            new DustParticleOptions(new Vector3f(0.75F, 0.02F, 0.06F), 1.45F);

    public LethalBleedingEffect() {
        super(MobEffectCategory.HARMFUL, 0xA80018);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && entity.isAlive()) {
            int level = Math.max(1, amplifier + 1);
            float dmg = 15.0F * level;
            entity.invulnerableTime = 0;
            entity.hurt(entity.damageSources().magic(), dmg);
            if (entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(BLOOD_DUST,
                        entity.getX(), entity.getY() + entity.getBbHeight() * 0.55D, entity.getZ(),
                        10 + level * 2, 0.45D, 0.55D, 0.45D, 0.05D);
                sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                        entity.getX(), entity.getY() + entity.getBbHeight() * 0.7D, entity.getZ(),
                        Math.min(8, 2 + level), 0.35D, 0.35D, 0.35D, 0.04D);
            }
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }
}
