package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.util.Mth;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public class WolfBossEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_CROUCH = 1;
    public static final int ACTION_DASH = 2;
    public static final int ACTION_COMBO_1 = 3;
    public static final int ACTION_COMBO_2 = 4;
    public static final int ACTION_COMBO_3 = 5;
    public static final int ACTION_TAIL_SWEEP = 6;
    public static final int ACTION_HOWL = 7;
    public static final int ACTION_LEAP = 8;

    private static final float SINGLE_HIT_DAMAGE_CAP = 120.0F;
    private static final int MAX_PACK_MINIONS = 6;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(WolfBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(WolfBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(WolfBossEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.wolf_boss.idle");
    private static final RawAnimation ANIM_RUN = RawAnimation.begin().thenLoop("animation.wolf_boss.run");
    private static final RawAnimation ANIM_CROUCH = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.crouch");
    private static final RawAnimation ANIM_COMBO_1 = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.combo_bite_1");
    private static final RawAnimation ANIM_COMBO_2 = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.combo_bite_2");
    private static final RawAnimation ANIM_COMBO_3 = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.combo_bite_3");
    private static final RawAnimation ANIM_TAIL_SWEEP = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.tail_sweep");
    private static final RawAnimation ANIM_HOWL = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.howl");
    private static final RawAnimation ANIM_LEAP = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.leap");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.wolf_boss.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.wolf_boss"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private boolean phase2Triggered = false;
    private int howlTicks = 0;
    private boolean howlWithSummon = true;
    private int summonCooldown = 260;
    private int lastClientAnimSeq = -1;

    public WolfBossEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 500;
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ARMOR, 20.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 10.0D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D)
                .add(Attributes.FOLLOW_RANGE, 56.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_ANIM_SEQ, 0);
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, phase);
    }

    public int getActionState() {
        return this.entityData.get(DATA_ACTION);
    }

    private boolean attackFacingLocked = false;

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

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new WolfBossCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 28.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }


    @Override
    public void setTarget(LivingEntity target) {
        if (target instanceof PackWolfEntity) {
            return;
        }
        super.setTarget(target);
        if (target != null && this.level() instanceof ServerLevel sl) {
            List<PackWolfEntity> minions = sl.getEntitiesOfClass(
                    PackWolfEntity.class, this.getBoundingBox().inflate(48.0D),
                    w -> this.getUUID().equals(w.getBossUuid()) && w.isAlive());
            for (PackWolfEntity w : minions) {
                w.setTarget(target);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof PackWolfEntity) {
            return false;
        }
        // Respect /kill or void damage
        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL)) {
            if (this.getPhase() == 2) {
                amount *= 0.70F; // 30% damage reduction in Awakened Phase 2
            }
            amount = Math.min(amount, SINGLE_HIT_DAMAGE_CAP);
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            // Despawn summoned pack wolves on boss defeat
            List<PackWolfEntity> minions = sl.getEntitiesOfClass(
                    PackWolfEntity.class, this.getBoundingBox().inflate(64.0D),
                    w -> this.getUUID().equals(w.getBossUuid()));
            for (PackWolfEntity w : minions) {
                sl.sendParticles(ParticleTypes.SMOKE, w.getX(), w.getY() + 0.5D, w.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.02D);
                w.discard();
            }
        }
    }


    private void faceDirection(Vec3 dir) {
        if (dir.x * dir.x + dir.z * dir.z < 1.0e-4D) return;
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0D / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.setYHeadRot(yaw);
    }

    private void faceCurrentTarget() {
        if (!this.isAlive() || this.hasEffect(WolfBossMod.STUN.get()) || this.attackFacingLocked) return;
        int act = this.getActionState();
        if (act == ACTION_DASH || act == ACTION_LEAP || act == ACTION_TAIL_SWEEP) return;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4D) return;
        float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float nextYaw = Mth.approachDegrees(this.getYRot(), desiredYaw, 28.0F);
        this.setYRot(nextYaw);
        this.yBodyRot = nextYaw;
        this.setYHeadRot(nextYaw);
        this.getLookControl().setLookAt(target, 45.0F, 45.0F);
    }

    @Override
    public void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.faceCurrentTarget();

        // Permanent Regeneration II while alive (only refresh below 100 ticks so 25-tick heal interval never resets)
        if (this.isAlive()) {
            MobEffectInstance reg = this.getEffect(MobEffects.REGENERATION);
            if (reg == null || reg.getDuration() < 100 || reg.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 1, false, true, true));
            }
        }

        // Non-reverting Phase 2 transition at <= 50% HP
        if (!this.phase2Triggered && this.isAlive() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            this.phase2Triggered = true;
            this.setPhase(2);
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.bossEvent.setName(Component.translatable("entity.wolfboss.wolf_boss.phase2"));
            this.bossEvent.setDarkenScreen(true);
            this.triggerHowl(true);

            if (this.level() instanceof ServerLevel sl) {
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 64.0D * 64.0D) {
                        sp.displayClientMessage(Component.translatable("message.wolfboss.phase2"), true);
                    }
                }
            }
        }

        if (this.getPhase() == 2 && this.getTarget() != null && this.howlTicks <= 0
                && !this.hasEffect(WolfBossMod.STUN.get())) {
            if (this.summonCooldown > 0) {
                this.summonCooldown--;
            } else {
                this.summonCooldown = 360;
                this.triggerHowl(true);
            }
        }

        if (this.howlTicks > 0) {
            this.howlTicks--;
            this.getNavigation().stop();
            // howl (1.95s = 39t): jaw opens widest at ~0.60s (tick 12 -> howlTicks == 27)
            if (this.howlTicks == 27) {
                this.playSound(SoundEvents.WOLF_HOWL, 3.5F, 0.52F);
                this.dealAreaDamage(this.position(), 8.0D, 14.0F, 1.9D, true);
                this.spawnShockwaveRing(8.0D, true);
                if (this.level() instanceof ServerLevel sl) {
                    WolfBossNetwork.sendShakeNearby(sl, this.position(), 36.0D, 1.8F, 24);
                    if (this.howlWithSummon) {
                        this.summonPackMinions(sl, 3);
                    }
                }
            }
            if (this.howlTicks == 0 && this.getActionState() == ACTION_HOWL) {
                this.setActionState(ACTION_NONE);
            }
        }

        // Phase 2 ambient crimson aura particles
        if (this.getPhase() == 2 && this.tickCount % 4 == 0 && this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.FLAME,
                    this.getX(), this.getY() + 1.6D, this.getZ(),
                    3, 1.1D, 0.8D, 1.1D, 0.02D);
        }
    }

    public void triggerHowl(boolean withSummon) {
        this.howlWithSummon = withSummon;
        this.setActionState(ACTION_HOWL);
        this.howlTicks = 39;
        this.getNavigation().stop();
    }

    private void summonPackMinions(ServerLevel level, int count) {
        List<PackWolfEntity> existing = level.getEntitiesOfClass(
                PackWolfEntity.class, this.getBoundingBox().inflate(48.0D),
                w -> this.getUUID().equals(w.getBossUuid()) && w.isAlive());
        int toSpawn = Math.min(count, MAX_PACK_MINIONS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double angle = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(angle) * 4.5D;
            double sz = this.getZ() + Math.sin(angle) * 4.5D;
            PackWolfEntity wolf = WolfBossMod.PACK_WOLF.get().create(level);
            if (wolf != null) {
                wolf.moveTo(sx, this.getY() + 0.5D, sz, this.getYRot(), 0.0F);
                wolf.setBossUuid(this.getUUID());
                if (this.getTarget() != null) {
                    wolf.setTarget(this.getTarget());
                }
                level.addFreshEntity(wolf);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sx, this.getY() + 0.6D, sz, 14, 0.4D, 0.4D, 0.4D, 0.04D);
            }
        }
    }

    public void spawnShockwaveRing(double radius, boolean crimson) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        int pts = 36;
        for (int i = 0; i < pts; i++) {
            double a = (i / (double) pts) * Math.PI * 2.0D;
            double px = this.getX() + Math.cos(a) * radius;
            double pz = this.getZ() + Math.sin(a) * radius;
            sl.sendParticles(crimson ? ParticleTypes.FLAME : ParticleTypes.CRIT,
                    px, this.getY() + 0.35D, pz, 2, 0.15D, 0.1D, 0.15D, 0.05D);
        }
    }

    public void fireShockwaveFan(LivingEntity target) {
        if (this.level().isClientSide) return;
        Vec3 toTarget = Vec3.directionFromRotation(0, this.getYRot()).multiply(1.0D, 0.0D, 1.0D);
        if (toTarget.lengthSqr() <= 1.0e-4D) {
            Vec3 diff = target.position().subtract(this.position()).multiply(1.0D, 0.0D, 1.0D);
            toTarget = diff.lengthSqr() > 1.0e-4D ? diff.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            toTarget = toTarget.normalize();
        }
        float[] spreadDeg = {-18.0F, 0.0F, 18.0F};
        for (float deg : spreadDeg) {
            double rad = Math.toRadians(deg);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            Vec3 dir = new Vec3(
                    toTarget.x * cos - toTarget.z * sin,
                    0.0D,
                    toTarget.x * sin + toTarget.z * cos
            );
            this.level().addFreshEntity(WolfShockwaveEntity.create(this.level(), this, dir, 18.0F, true));
        }
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.6F);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public void checkDespawn() {
        if (this.level().getDifficulty() == Difficulty.PEACEFUL && this.shouldDespawnInPeaceful()) {
            this.discard();
        } else {
            this.noActionTime = 0;
        }
    }

    public int dealAreaDamage(Vec3 center, double radius, float damage, double knockback, boolean applyDread) {
        return dealAreaDamage(center, radius, damage, knockback, applyDread, null);
    }

    public int dealAreaDamage(Vec3 center, double radius, float damage, double knockback, boolean applyDread,
                              @Nullable Set<UUID> alreadyHit) {
        AABB box = new AABB(
                center.x - radius, center.y - 2.0D, center.z - radius,
                center.x + radius, center.y + 3.5D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != this && !(e instanceof PackWolfEntity) && e.isAlive()
                        && (alreadyHit == null || !alreadyHit.contains(e.getUUID()))
                        && e.distanceToSqr(center) <= radius * radius);
        int hitCount = 0;
        for (LivingEntity target : targets) {
            // Mist Veil gives 35% evasion chance on non-shockwave strikes
            if (!applyDread && target.hasEffect(WolfBossMod.MIST_VEIL.get()) && this.random.nextFloat() < 0.35F) {
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                continue;
            }
            if (target.hurt(this.damageSources().mobAttack(this), damage)) {
                hitCount++;
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                target.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 80, this.getPhase() == 2 ? 1 : 0));
                if (applyDread) {
                    target.addEffect(new MobEffectInstance(WolfBossMod.WOLF_DREAD.get(), 120, 0));
                }
                Vec3 push = target.position().subtract(center);
                if (push.lengthSqr() < 1.0e-4D) push = Vec3.directionFromRotation(0, this.getYRot());
                push = push.normalize().scale(knockback / 3.0D);
                target.push(push.x, 0.16D, push.z);
            }
        }
        return hitCount;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", this.getPhase());
        tag.putBoolean("Phase2Triggered", this.phase2Triggered);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Phase")) {
            int p = tag.getInt("Phase");
            this.setPhase(p);
            if (p == 2) {
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.wolf_boss.phase2"));
                this.bossEvent.setDarkenScreen(true);
            }
        }
        this.phase2Triggered = tag.getBoolean("Phase2Triggered");
    }

    // ==================== GECKOLIB 4 UNIFIED ANIMATION CONTROLLER ====================
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<WolfBossEntity> state) {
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

        int action = this.getActionState();
        switch (action) {
            case ACTION_CROUCH -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_CROUCH);
            }
            case ACTION_DASH -> {
                state.getController().setAnimationSpeed(2.0D);
                return state.setAndContinue(ANIM_RUN);
            }
            case ACTION_COMBO_1 -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_COMBO_1);
            }
            case ACTION_COMBO_2 -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_COMBO_2);
            }
            case ACTION_COMBO_3 -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_COMBO_3);
            }
            case ACTION_TAIL_SWEEP -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_TAIL_SWEEP);
            }
            case ACTION_HOWL -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_HOWL);
            }
            case ACTION_LEAP -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_LEAP);
            }
            default -> {
                state.getController().setAnimationSpeed(this.getPhase() == 2 ? 1.24D : 1.0D);
                return state.setAndContinue(state.isMoving() ? ANIM_RUN : ANIM_IDLE);
            }
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== BOSS COMBAT AI GOAL ====================
    static class WolfBossCombatGoal extends Goal {
        private final WolfBossEntity boss;
        private int stateTimer = 0;
        private int cooldown = 20;
        private int activeMove = ACTION_NONE;
        private Vec3 dashDir = Vec3.ZERO;
        private boolean leapPending = false;
        private boolean hitDone = false;
        private int landTick = -1;
        private final Set<UUID> hitTargetsThisDash = new HashSet<>();

        public WolfBossCombatGoal(WolfBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = boss.getTarget();
            return target != null && target.isAlive()
                    && boss.howlTicks <= 0
                    && !boss.hasEffect(WolfBossMod.STUN.get());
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
            this.activeMove = ACTION_NONE;
            this.stateTimer = 0;
            this.leapPending = false;
            this.hitDone = false;
            this.landTick = -1;
            this.hitTargetsThisDash.clear();
            this.boss.setAttackFacingLocked(false);
            if (this.boss.howlTicks <= 0) {
                this.boss.setActionState(ACTION_NONE);
            }
        }

        private Vec3 computeHorizDir(LivingEntity target) {
            Vec3 diff = target.position().subtract(boss.position()).multiply(1.0D, 0.0D, 1.0D);
            return diff.lengthSqr() > 1.0e-4D ? diff.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive() || boss.howlTicks > 0 || boss.hasEffect(WolfBossMod.STUN.get())) {
                return;
            }

            boolean p2 = boss.getPhase() == 2;
            double dist = boss.distanceTo(target);
            if (activeMove != ACTION_DASH && activeMove != ACTION_LEAP && activeMove != ACTION_TAIL_SWEEP
                    && !boss.isAttackFacingLocked()) {
                boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }

            if (activeMove == ACTION_NONE) {
                double speed = (dist > 10.0D ? 1.38D : 1.08D) * (p2 ? 1.24D : 1.0D);
                boss.getNavigation().moveTo(target, speed);
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                if (dist < 4.8D && boss.getRandom().nextFloat() < 0.35F) {
                    startMove(ACTION_TAIL_SWEEP);
                } else if (dist < 5.8D) {
                    startMove(ACTION_COMBO_1);
                } else if (p2 && dist >= 7.5D && dist <= 18.0D && boss.getRandom().nextFloat() < 0.48F) {
                    leapPending = true;
                    startMove(ACTION_CROUCH);
                } else if (p2 && dist >= 9.0D && boss.getRandom().nextFloat() < 0.35F) {
                    // Use combo_3 slam animation to telegraph & fire the 3-way shockwave fan!
                    startMove(ACTION_COMBO_3);
                } else if (dist >= 7.0D) {
                    leapPending = false;
                    dashDir = computeHorizDir(target);
                    startMove(ACTION_CROUCH);
                }
                return;
            }

            if (activeMove == ACTION_CROUCH) {
                boss.getNavigation().stop();
                stateTimer++;
                if (boss.level() instanceof ServerLevel sl && stateTimer % 2 == 0) {
                    sl.sendParticles(p2 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                            boss.getX(), boss.getY() + 0.3D, boss.getZ(), 4, 1.0D, 0.2D, 1.0D, 0.02D);
                }
                int dur = leapPending ? 12 : (p2 ? 12 : 15);
                if (stateTimer >= dur) {
                    Vec3 aim = computeHorizDir(target);
                    boss.faceDirection(aim);
                    if (leapPending) {
                        leapPending = false;
                        // vy=0.50 -> exact 14 ticks airtime on flat ground, matching leap anim (0.72s = 14.4t)!
                        double hSpd = Mth.clamp(dist * 0.088D, 0.45D, 1.35D);
                        boss.setDeltaMovement(aim.x * hSpd, 0.50D, aim.z * hSpd);
                        startMove(ACTION_LEAP);
                    } else {
                        dashDir = aim;
                        hitTargetsThisDash.clear();
                        startMove(ACTION_DASH);
                    }
                }
                return;
            }

            stateTimer++;
            switch (activeMove) {
                case ACTION_DASH -> {
                    int dur = p2 ? 14 : 16;
                    double spd = p2 ? 1.30D : 1.12D;
                    boss.getNavigation().stop();
                    boss.faceDirection(dashDir);
                    boss.setDeltaMovement(dashDir.x * spd, boss.getDeltaMovement().y, dashDir.z * spd);
                    if (boss.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 0.4D, boss.getZ(), 3, 0.6D, 0.2D, 0.6D, 0.02D);
                    }
                    if (stateTimer >= 2 && stateTimer <= dur - 1) {
                        Vec3 hitCenter = boss.position().add(dashDir.scale(1.6D));
                        int hits = boss.dealAreaDamage(hitCenter, 3.6D, p2 ? 26.0F : 20.0F, 1.5D, p2, hitTargetsThisDash);
                        if (hits > 0) {
                            boss.playSound(SoundEvents.RAVAGER_ATTACK, 1.8F, 0.85F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.CRIT, hitCenter.x, boss.getY() + 1.3D, hitCenter.z, 14, 0.9D, 0.5D, 0.9D, 0.14D);
                                WolfBossNetwork.sendShakeNearby(sl, hitCenter, 22.0D, 0.9F, 8);
                            }
                        }
                    }
                    if (stateTimer >= dur) finishMove(p2 ? 14 : 20);
                }
                case ACTION_COMBO_1 -> {
                    if (stateTimer == 1 && dist > 3.2D && dist <= 7.5D) {
                        Vec3 step = computeHorizDir(target);
                        boss.setDeltaMovement(step.x * 0.42D, boss.getDeltaMovement().y, step.z * 0.42D);
                    }
                    if (stateTimer >= 4) boss.setAttackFacingLocked(true);
                    boss.getNavigation().stop();
                    // combo_bite_1 (0.55s = 11t): jaw snaps shut at 0.275s (tick 6)!
                    if (stateTimer == 6) {
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(2.8D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaDamage(hitPos, 3.8D, 16.0F, 0.8D, false);
                        boss.playSound(SoundEvents.WOLF_GROWL, 1.8F, 0.7F);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, 0.95F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, boss.getY() + 1.4D, hitPos.z, 4, 0.8D, 0.3D, 0.8D, 0.0D);
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 1.4D, hitPos.z, 12, 0.8D, 0.5D, 0.8D, 0.12D);
                        }
                    }
                    if (stateTimer >= 11) {
                        if (target.isAlive() && boss.distanceTo(target) <= 8.5D) startMove(ACTION_COMBO_2);
                        else finishMove(16);
                    }
                }
                case ACTION_COMBO_2 -> {
                    if (stateTimer == 1 && dist > 3.2D && dist <= 7.5D) {
                        Vec3 step = computeHorizDir(target);
                        boss.setDeltaMovement(step.x * 0.42D, boss.getDeltaMovement().y, step.z * 0.42D);
                    }
                    if (stateTimer >= 4) boss.setAttackFacingLocked(true);
                    boss.getNavigation().stop();
                    // combo_bite_2 (0.55s = 11t): paw sweep center at 0.275s (tick 6)!
                    if (stateTimer == 6) {
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(2.8D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaDamage(hitPos, 3.9D, 18.0F, 0.95D, false);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, 0.75F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, boss.getY() + 1.4D, hitPos.z, 5, 0.9D, 0.3D, 0.9D, 0.0D);
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 1.4D, hitPos.z, 14, 0.9D, 0.5D, 0.9D, 0.14D);
                        }
                    }
                    if (stateTimer >= 11) {
                        if (p2 && target.isAlive() && boss.distanceTo(target) <= 10.0D) startMove(ACTION_COMBO_3);
                        else finishMove(18);
                    }
                }
                case ACTION_COMBO_3 -> {
                    if (stateTimer == 1 && dist > 3.2D && dist <= 8.0D) {
                        Vec3 step = computeHorizDir(target);
                        boss.setDeltaMovement(step.x * 0.48D, boss.getDeltaMovement().y, step.z * 0.48D);
                    }
                    if (stateTimer >= 4) boss.setAttackFacingLocked(true);
                    boss.getNavigation().stop();
                    // combo_bite_3 (0.55s = 11t): heavy jaw clamp at 0.35s (tick 7)!
                    if (stateTimer == 7) {
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(3.0D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaDamage(hitPos, 4.3D, 26.0F, 1.4D, true);
                        boss.fireShockwaveFan(target);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.0F, 0.85F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, boss.getY() + 1.5D, hitPos.z, 6, 1.1D, 0.4D, 1.1D, 0.0D);
                            sl.sendParticles(ParticleTypes.FLAME, hitPos.x, boss.getY() + 1.4D, hitPos.z, 18, 1.0D, 0.6D, 1.0D, 0.09D);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 24.0D, 1.1F, 12);
                        }
                    }
                    if (stateTimer >= 11) finishMove(14);
                }
                case ACTION_TAIL_SWEEP -> {
                    boss.getNavigation().stop();
                    // tail_sweep (0.85s = 17t): mid-sweep impact at 0.40s (tick 8)!
                    if (!hitDone && stateTimer == 8) {
                        hitDone = true;
                        boss.dealAreaDamage(boss.position(), 5.5D, 20.0F, 1.5D, false);
                        boss.spawnShockwaveRing(5.5D, p2);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.65F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, boss.getX(), boss.getY() + 1.2D, boss.getZ(), 8, 2.2D, 0.3D, 2.2D, 0.0D);
                        }
                    }
                    if (stateTimer >= 17) finishMove(p2 ? 14 : 20);
                }
                case ACTION_LEAP -> {
                    boss.getNavigation().stop();
                    // leap (0.72s = 14.4t): vy=0.50 lands at tick 14 in sync with animation end!
                    if (!hitDone && ((stateTimer >= 5 && boss.onGround()) || stateTimer >= 16)) {
                        hitDone = true;
                        landTick = stateTimer;
                        boss.playSound(SoundEvents.GENERIC_EXPLODE, 2.2F, 0.72F);
                        boss.dealAreaDamage(boss.position(), 6.8D, 30.0F, 1.9D, true);
                        boss.spawnShockwaveRing(6.8D, true);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                                    boss.getX(), boss.getY() + 0.5D, boss.getZ(), 1, 0, 0, 0, 0);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 32.0D, 2.0F, 18);
                        }
                    }
                    if (hitDone && stateTimer >= landTick + 2) {
                        finishMove(16);
                    }
                }
                default -> finishMove(15);
            }
        }

        private void startMove(int action) {
            this.activeMove = action;
            this.stateTimer = 0;
            this.hitDone = false;
            this.landTick = -1;
            this.boss.setActionState(action);
        }

        private void finishMove(int nextCooldown) {
            this.activeMove = ACTION_NONE;
            this.stateTimer = 0;
            this.hitDone = false;
            this.landTick = -1;
            this.leapPending = false;
            this.hitTargetsThisDash.clear();
            this.cooldown = nextCooldown;
            this.boss.setActionState(ACTION_NONE);
        }
    }
}
