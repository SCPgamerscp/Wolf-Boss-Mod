package com.wolfboss.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 豊王の狂熊 (Frenzied Polar Bear summoned by 森の豊王):
 * - Normal Polar Bear size
 * - Permanent Resistance IV (amp 3) + Strength VI (amp 5)
 * - Friendly-fire immune with Bear King and sibling minions
 * - Mob Battle target synced with Bear King
 * - Auto-despawns when Bear King dies
 */
public class BearKingPolarBearEntity extends PolarBear {
    private UUID bossUuid;

    public BearKingPolarBearEntity(EntityType<? extends PolarBear> type, Level level) {
        super(type, level);
        this.setCustomName(Component.translatable("entity.wolfboss.bear_king_polar_bear"));
        this.setCustomNameVisible(false);
    }

    public static AttributeSupplier.Builder createMinionAttributes() {
        return PolarBear.createAttributes()
                .add(Attributes.MAX_HEALTH, 45.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, BearKingEntity.class, BearKingPolarBearEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void setBossUuid(@Nullable UUID uuid) {
        this.bossUuid = uuid;
    }

    @Nullable
    public UUID getBossUuid() {
        return this.bossUuid;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData, @Nullable CompoundTag tag) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData, tag);
        this.setBaby(false);
        applyPermanentBuffs();
        return data;
    }

    private void applyPermanentBuffs() {
        // Resistance IV (amp 3) + Strength VI (amp 5), <100 tick refresh, visible=true
        MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (res == null || res.getDuration() < 100 || res.getAmplifier() < 3) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 3, false, true, true));
        }
        MobEffectInstance str = this.getEffect(MobEffects.DAMAGE_BOOST);
        if (str == null || str.getDuration() < 100 || str.getAmplifier() < 5) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 300, 5, false, true, true));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;

        if (this.tickCount == 1 || this.tickCount % 40 == 0) {
            applyPermanentBuffs();
        }

        // Sync target with Bear King and auto-despawn when Bear King dies
        if (this.bossUuid != null && this.level() instanceof ServerLevel sl) {
            Entity bossEnt = sl.getEntity(this.bossUuid);
            if (!(bossEnt instanceof BearKingEntity boss) || !boss.isAlive()) {
                sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.9D, this.getZ(), 16, 0.5D, 0.6D, 0.5D, 0.05D);
                this.discard();
                return;
            }
            LivingEntity bossTarget = boss.getTarget();
            if (bossTarget != null && bossTarget.isAlive()
                    && !(bossTarget instanceof BearKingEntity)
                    && !(bossTarget instanceof BearKingPolarBearEntity)) {
                if (this.getTarget() != bossTarget) {
                    this.setTarget(bossTarget);
                }
            }
        }

        if (this.getTarget() instanceof BearKingEntity || this.getTarget() instanceof BearKingPolarBearEntity) {
            this.setTarget(null);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof BearKingEntity || attacker instanceof BearKingPolarBearEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof BearKingEntity || entity instanceof BearKingPolarBearEntity) {
            return true;
        }
        return super.isAlliedTo(entity);
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.bossUuid != null) tag.putUUID("BossUuid", this.bossUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("BossUuid")) this.bossUuid = tag.getUUID("BossUuid");
    }
}
