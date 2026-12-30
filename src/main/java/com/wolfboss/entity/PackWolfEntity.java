package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class PackWolfEntity extends Wolf {
    private UUID bossUuid;

    public PackWolfEntity(EntityType<? extends Wolf> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.38D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 36.0D);
    }

    public void setBossUuid(UUID uuid) {
        this.bossUuid = uuid;
    }

    public UUID getBossUuid() {
        return this.bossUuid;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.45F));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }


    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide && this.isAlive()) {
            MobEffectInstance str = this.getEffect(MobEffects.DAMAGE_BOOST);
            if (str == null || str.getDuration() < 100 || str.getAmplifier() < 2) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 2, false, true, true));
            }
            MobEffectInstance reg = this.getEffect(MobEffects.REGENERATION);
            if (reg == null || reg.getDuration() < 100 || reg.getAmplifier() < 3) {
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 3, false, true, true));
            }
        }
        if (!this.level().isClientSide && this.isAlive() && this.tickCount % 20 == 0) {
            if ((this.getTarget() == null || !this.getTarget().isAlive()) && this.bossUuid != null
                    && this.level() instanceof ServerLevel sl) {
                Entity owner = sl.getEntity(this.bossUuid);
                if (owner instanceof WolfBossEntity boss && boss.getTarget() != null && boss.getTarget().isAlive()) {
                    this.setTarget(boss.getTarget());
                }
            }
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof WolfBossEntity || target instanceof PackWolfEntity) {
            return;
        }
        super.setTarget(target);
    }

    @Override
    public boolean isAngry() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof WolfBossEntity || source.getEntity() instanceof PackWolfEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 60, 0));
        }
        return hit;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.bossUuid != null) {
            tag.putUUID("BossUuid", this.bossUuid);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("BossUuid")) {
            this.bossUuid = tag.getUUID("BossUuid");
        }
    }
}
