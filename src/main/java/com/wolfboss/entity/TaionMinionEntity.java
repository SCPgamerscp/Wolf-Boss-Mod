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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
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

/**
 * タイオンの眷属 (Taion's Minion - single-headed chimera model at ~0.52 scale):
 * - HP 180, Armor 10, Attack 16
 * - Friendly-fire immune to Taion & other minions
 * - Syncs target with Taion for Mob Battles
 * - Auto-despawns when Taion dies
 * - GeckoLib 4 unified controller synced to exact bite (tick 10) & claw (tick 14) frames
 */
public class TaionMinionEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_BITE = 1;
    public static final int ACTION_CLAW_R = 2;
    public static final int ACTION_CLAW_L = 3;

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(TaionMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(TaionMinionEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.chimera_beast.idle");
    private static final RawAnimation ANIM_RUN = RawAnimation.begin().thenLoop("animation.chimera_beast.run");
    private static final RawAnimation ANIM_BITE = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_bite");
    private static final RawAnimation ANIM_CLAW_R = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_claw_right");
    private static final RawAnimation ANIM_CLAW_L = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_claw_left");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID bossUuid;
    private int lastClientAnimSeq = -1;
    private boolean attackFacingLocked = false;

    public TaionMinionEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 20;
        this.setMaxUpStep(1.2F);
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
                .add(Attributes.MAX_HEALTH, 180.0D)
                .add(Attributes.ARMOR, 10.0D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    public void setBossUuid(@Nullable UUID uuid) {
        this.bossUuid = uuid;
    }

    @Nullable
    public UUID getBossUuid() {
        return this.bossUuid;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new TaionMinionCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, TaionEntity.class, TaionMinionEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        // Face target smoothly (locked during the strike phase of melee attacks)
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive() && !this.hasEffect(WolfBossMod.STUN.get()) && !this.attackFacingLocked) {
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            if (dx * dx + dz * dz > 1.0e-4D) {
                float yaw = Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F, 26.0F);
                this.setYRot(yaw);
                this.yBodyRot = yaw;
                this.setYHeadRot(yaw);
            }
        }

        // Sync target with Taion & auto-despawn on Taion death
        if (this.bossUuid != null && this.level() instanceof ServerLevel sl) {
            Entity b = sl.getEntity(this.bossUuid);
            if (!(b instanceof TaionEntity boss) || !boss.isAlive()) {
                sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.9D, this.getZ(), 16, 0.5D, 0.6D, 0.5D, 0.05D);
                this.discard();
                return;
            }
            LivingEntity bossTarget = boss.getTarget();
            if (bossTarget != null && bossTarget.isAlive()
                    && !(bossTarget instanceof TaionEntity) && !(bossTarget instanceof TaionMinionEntity)) {
                if (this.getTarget() != bossTarget) {
                    this.setTarget(bossTarget);
                }
            }
        }
        if (this.getTarget() instanceof TaionEntity || this.getTarget() instanceof TaionMinionEntity) {
            this.setTarget(null);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.LIGHTNING_BOLT)) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof TaionEntity || attacker instanceof TaionMinionEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof TaionEntity || entity instanceof TaionMinionEntity) return true;
        return super.isAlliedTo(entity);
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
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<TaionMinionEntity> state) {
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

        state.getController().setAnimationSpeed(1.0D);
        return switch (this.getActionState()) {
            case ACTION_BITE -> state.setAndContinue(ANIM_BITE);
            case ACTION_CLAW_R -> state.setAndContinue(ANIM_CLAW_R);
            case ACTION_CLAW_L -> state.setAndContinue(ANIM_CLAW_L);
            default -> state.setAndContinue(state.isMoving() ? ANIM_RUN : ANIM_IDLE);
        };
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    static class TaionMinionCombatGoal extends Goal {
        private final TaionMinionEntity mob;
        private int moveType = ACTION_NONE; // 0=none, 1=bite (22t, hit@10), 2=claw_r (25t, hit@14), 3=claw_l (25t, hit@14)
        private int timer = 0;
        private int cooldown = 8;
        private boolean hitDone = false;

        TaionMinionCombatGoal(TaionMinionEntity mob) {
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
            moveType = ACTION_NONE;
            timer = 0;
            hitDone = false;
            mob.setAttackFacingLocked(false);
            mob.setActionState(ACTION_NONE);
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || mob.hasEffect(WolfBossMod.STUN.get())) {
                if (moveType != ACTION_NONE) {
                    moveType = ACTION_NONE;
                    mob.setActionState(ACTION_NONE);
                }
                return;
            }
            double dist = mob.distanceTo(target);

            if (moveType == ACTION_NONE) {
                if (dist > 2.4D) {
                    mob.getNavigation().moveTo(target, 1.2D);
                } else {
                    mob.getNavigation().stop();
                }
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                if (dist <= 3.6D) {
                    int r = mob.getRandom().nextInt(3);
                    moveType = r + 1;
                    timer = 0;
                    hitDone = false;
                    mob.getNavigation().stop();
                    mob.setActionState(moveType);
                }
                return;
            }

            mob.getNavigation().stop();
            timer++;
            if (timer == 1 && dist > 1.8D && dist <= 4.8D) {
                Vec3 diff = target.position().subtract(mob.position()).multiply(1.0D, 0.0D, 1.0D);
                if (diff.lengthSqr() > 1.0e-4D) {
                    Vec3 step = diff.normalize().scale(0.34D);
                    mob.setDeltaMovement(step.x, mob.getDeltaMovement().y, step.z);
                }
            }
            int lockTick = (moveType == ACTION_BITE) ? 6 : 8;
            if (timer >= lockTick) {
                mob.setAttackFacingLocked(true);
            }
            int hitTick = (moveType == ACTION_BITE) ? 10 : 14;
            int endTick = (moveType == ACTION_BITE) ? 22 : 25;
            if (!hitDone && timer == hitTick) {
                hitDone = true;
                Vec3 fwd = Vec3.directionFromRotation(0, mob.getYRot()).scale(1.8D);
                Vec3 hitPos = mob.position().add(fwd);
                double hitRadius = (moveType == ACTION_BITE) ? 2.5D : 2.7D;
                AABB hitBox = new AABB(
                        hitPos.x - hitRadius, mob.getY() - 1.0D, hitPos.z - hitRadius,
                        hitPos.x + hitRadius, mob.getY() + 3.0D, hitPos.z + hitRadius);
                if (target.getBoundingBox().intersects(hitBox)) {
                    if (target.hurt(mob.damageSources().mobAttack(mob), 16.0F)) {
                        target.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 80, 0, false, true, true));
                    }
                }
                mob.playSound(moveType == ACTION_BITE ? SoundEvents.RAVAGER_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F, 1.2F);
                if (mob.level() instanceof ServerLevel sl) {
                    sl.sendParticles(moveType == ACTION_BITE ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK, hitPos.x, mob.getY() + 1.0D, hitPos.z, 6, 0.5D, 0.3D, 0.5D, 0.08D);
                }
            }
            if (timer >= endTick) {
                moveType = ACTION_NONE;
                timer = 0;
                hitDone = false;
                cooldown = 10;
                mob.setActionState(ACTION_NONE);
            }
        }
    }
}
