package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.UUID;

public class DeerMinionEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_GORE = 1;

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(DeerMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(DeerMinionEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.deer_king.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.deer_king.walk");
    private static final RawAnimation ANIM_GORE = RawAnimation.begin().thenPlayAndHold("animation.deer_king.gore");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.deer_king.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID bossUuid;
    private int lastClientAnimSeq = -1;
    private boolean attackFacingLocked = false;

    public DeerMinionEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 15;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_ANIM_SEQ, 0);
    }

    public int getActionState() {
        return this.entityData.get(DATA_ACTION);
    }

    public void setActionState(int action) {
        this.attackFacingLocked = false;
        this.entityData.set(DATA_ACTION, action);
        if (action != ACTION_NONE) {
            this.entityData.set(DATA_ANIM_SEQ, this.entityData.get(DATA_ANIM_SEQ) + 1);
        }
    }

    public boolean isAttackFacingLocked() {
        return this.attackFacingLocked;
    }

    public void setAttackFacingLocked(boolean locked) {
        this.attackFacingLocked = locked;
    }

    public int getAnimSeq() {
        return this.entityData.get(DATA_ANIM_SEQ);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.ARMOR, 10.0D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4D)
                .add(Attributes.FOLLOW_RANGE, 44.0D);
    }

    public void setBossUuid(UUID uuid) {
        this.bossUuid = uuid;
    }

    public UUID getBossUuid() {
        return this.bossUuid;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new DeerMinionCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 20.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide && this.isAlive()) {
            // Permanent Strength III, Regeneration IV, Resistance II (visible=true, safe refresh <100 ticks)
            MobEffectInstance str = this.getEffect(MobEffects.DAMAGE_BOOST);
            if (str == null || str.getDuration() < 100 || str.getAmplifier() < 2) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 2, false, true, true));
            }
            MobEffectInstance reg = this.getEffect(MobEffects.REGENERATION);
            if (reg == null || reg.getDuration() < 100 || reg.getAmplifier() < 3) {
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 3, false, true, true));
            }
            MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
            if (res == null || res.getDuration() < 100 || res.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1, false, true, true));
            }

            if (this.tickCount % 20 == 0 && (this.getTarget() == null || !this.getTarget().isAlive())
                    && this.bossUuid != null && this.level() instanceof ServerLevel sl) {
                Entity owner = sl.getEntity(this.bossUuid);
                if (owner instanceof DeerKingEntity boss && boss.getTarget() != null && boss.getTarget().isAlive()) {
                    this.setTarget(boss.getTarget());
                }
            }
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof DeerKingEntity || target instanceof DeerMinionEntity) {
            return;
        }
        super.setTarget(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof DeerKingEntity || source.getEntity() instanceof DeerMinionEntity) {
            return false;
        }
        return super.hurt(source, amount);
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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::predicate));
    }

    private PlayState predicate(AnimationState<DeerMinionEntity> state) {
        if (this.isDeadOrDying()) {
            state.getController().setAnimationSpeed(1.0D);
            return state.setAndContinue(ANIM_DEATH);
        }
        int seq = this.getAnimSeq();
        if (this.lastClientAnimSeq == -1) {
            this.lastClientAnimSeq = seq;
        } else if (seq != this.lastClientAnimSeq) {
            this.lastClientAnimSeq = seq;
            state.getController().forceAnimationReset();
        }
        if (this.getActionState() == ACTION_GORE) {
            state.getController().setAnimationSpeed(1.0D);
            return state.setAndContinue(ANIM_GORE);
        }
        if (state.isMoving()) {
            state.getController().setAnimationSpeed(0.95D);
            return state.setAndContinue(ANIM_WALK);
        }
        state.getController().setAnimationSpeed(1.0D);
        return state.setAndContinue(ANIM_IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    static class DeerMinionCombatGoal extends Goal {
        private final DeerMinionEntity mob;
        private boolean attacking = false;
        private int timer = 0;
        private int cooldown = 8;
        private boolean hitDone = false;

        DeerMinionCombatGoal(DeerMinionEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && !mob.hasEffect(WolfBossMod.STUN.get());
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            attacking = false;
            timer = 0;
            hitDone = false;
            mob.setAttackFacingLocked(false);
            mob.setActionState(ACTION_NONE);
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || mob.hasEffect(WolfBossMod.STUN.get())) return;

            if (!mob.isAttackFacingLocked()) {
                double dx = target.getX() - mob.getX();
                double dz = target.getZ() - mob.getZ();
                if (dx * dx + dz * dz > 1.0e-4D) {
                    float yaw = Mth.approachDegrees(mob.getYRot(), (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F, 26.0F);
                    mob.setYRot(yaw);
                    mob.yBodyRot = yaw;
                    mob.setYHeadRot(yaw);
                }
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }

            double dist = mob.distanceTo(target);
            if (!attacking) {
                if (dist > 2.2D) {
                    mob.getNavigation().moveTo(target, 1.05D);
                } else {
                    mob.getNavigation().stop();
                }
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                if (dist <= 3.0D) {
                    attacking = true;
                    timer = 0;
                    hitDone = false;
                    mob.getNavigation().stop();
                    mob.setActionState(ACTION_GORE);
                }
                return;
            }

            mob.getNavigation().stop();
            timer++;
            if (timer == 1 && dist > 1.6D && dist <= 4.2D) {
                Vec3 diff = target.position().subtract(mob.position()).multiply(1.0D, 0.0D, 1.0D);
                if (diff.lengthSqr() > 1.0e-4D) {
                    Vec3 step = diff.normalize().scale(0.32D);
                    mob.setDeltaMovement(step.x, mob.getDeltaMovement().y, step.z);
                }
            }
            if (timer >= 5) {
                mob.setAttackFacingLocked(true);
            }
            // gore (0.75s = 15t): antlers sweep up at 0.45s (tick 9)!
            if (!hitDone && timer == 9) {
                hitDone = true;
                Vec3 fwd = Vec3.directionFromRotation(0, mob.getYRot()).scale(1.5D);
                Vec3 hitPos = mob.position().add(fwd);
                double hitRadius = 2.2D;
                AABB hitBox = new AABB(
                        hitPos.x - hitRadius, mob.getY() - 1.0D, hitPos.z - hitRadius,
                        hitPos.x + hitRadius, mob.getY() + 2.8D, hitPos.z + hitRadius);
                if (target.getBoundingBox().intersects(hitBox)) {
                    mob.doHurtTarget(target);
                }
                mob.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.15F);
                if (mob.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.END_ROD, hitPos.x, mob.getY() + 1.0D, hitPos.z, 8, 0.4D, 0.3D, 0.4D, 0.05D);
                }
            }
            if (timer >= 15) {
                attacking = false;
                timer = 0;
                hitDone = false;
                cooldown = 10;
                mob.setActionState(ACTION_NONE);
            }
        }
    }
}
