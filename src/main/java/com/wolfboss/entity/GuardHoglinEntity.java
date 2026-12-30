package com.wolfboss.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class GuardHoglinEntity extends Hoglin {
    private UUID bossUuid;

    public GuardHoglinEntity(EntityType<? extends Hoglin> type, Level level) {
        super(type, level);
        this.setImmuneToZombification(true);
        this.setCustomName(Component.translatable("entity.wolfboss.guard_hoglin"));
        this.setCustomNameVisible(true);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createGuardAttributes() {
        return Hoglin.createAttributes()
                .add(Attributes.MAX_HEALTH, 55.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.29D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    public void setBossUuid(UUID uuid) {
        this.bossUuid = uuid;
    }

    public UUID getBossUuid() {
        return this.bossUuid;
    }

    @Override
    public boolean isConverting() {
        return false; // Never zombifies in the Overworld!
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide && this.isAlive()) {
            this.setImmuneToZombification(true);

            // Permanent Strength II (amp 1), Regeneration II (amp 1), Resistance II (amp 1)
            MobEffectInstance str = this.getEffect(MobEffects.DAMAGE_BOOST);
            if (str == null || str.getDuration() < 100 || str.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1, false, true, true));
            }
            MobEffectInstance reg = this.getEffect(MobEffects.REGENERATION);
            if (reg == null || reg.getDuration() < 100 || reg.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 1, false, true, true));
            }
            MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
            if (res == null || res.getDuration() < 100 || res.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1, false, true, true));
            }

            // Lightning aura particles
            if (this.tickCount % 6 == 0 && this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        this.getX(), this.getY() + 0.9D, this.getZ(),
                        2, 0.55D, 0.4D, 0.55D, 0.02D);
            }

            // Sync target with BoarKing (including Brain memory for Mob Battles!)
            if (this.tickCount % 15 == 0 && this.bossUuid != null && this.level() instanceof ServerLevel sl) {
                Entity owner = sl.getEntity(this.bossUuid);
                if (owner instanceof BoarKingEntity boss && boss.isAlive()) {
                    LivingEntity bt = boss.getTarget();
                    if (bt != null && bt.isAlive() && !(bt instanceof BoarKingEntity) && !(bt instanceof GuardHoglinEntity)) {
                        this.setTarget(bt);
                        this.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, bt);
                    }
                }
            }
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof BoarKingEntity || target instanceof GuardHoglinEntity) {
            return;
        }
        super.setTarget(target);
        if (target != null) {
            this.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof BoarKingEntity || source.getEntity() instanceof GuardHoglinEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof BoarKingEntity || target instanceof GuardHoglinEntity) {
            return false;
        }
        return super.doHurtTarget(target);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.bossUuid != null) tag.putUUID("BossUuid", this.bossUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setImmuneToZombification(true);
        if (tag.hasUUID("BossUuid")) this.bossUuid = tag.getUUID("BossUuid");
    }
}
