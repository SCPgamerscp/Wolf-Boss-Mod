package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.effect.StunEffect;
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
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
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

public class BoarKingEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_CHARGE = 1;
    public static final int ACTION_SLAM = 2;
    public static final int ACTION_ROAR = 3;
    public static final int ACTION_DIG = 4;
    public static final int ACTION_STUNNED = 5;
    public static final int ACTION_DOUBLE_CHARGE = 6;
    public static final int ACTION_THUNDER_STOMP = 7;

    private static final float SINGLE_HIT_DAMAGE_CAP = 130.0F;
    private static final int MAX_GUARD_HOGLINS = 3;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(BoarKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(BoarKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(BoarKingEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.boar_king.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.boar_king.walk");
    private static final RawAnimation ANIM_CHARGE = RawAnimation.begin().thenLoop("animation.boar_king.charge");
    private static final RawAnimation ANIM_DIG = RawAnimation.begin().thenPlayAndHold("animation.boar_king.dig");
    private static final RawAnimation ANIM_SLAM = RawAnimation.begin().thenPlayAndHold("animation.boar_king.slam");
    private static final RawAnimation ANIM_ROAR = RawAnimation.begin().thenPlayAndHold("animation.boar_king.roar");
    private static final RawAnimation ANIM_STUNNED = RawAnimation.begin().thenLoop("animation.boar_king.stunned");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.boar_king.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.boar_king"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private boolean phase2Triggered = false;
    private boolean changedWeather = false;
    private int roarTicks = 0;
    private int parryStunTicks = 0;
    private int summonCooldown = 260;
    private int lastClientAnimSeq = -1;

    public BoarKingEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 650;
        this.setMaxUpStep(1.6F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1050.0D)
                .add(Attributes.ARMOR, 22.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 12.0D)
                .add(Attributes.ATTACK_DAMAGE, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.29D) // Heavy deliberate walk; bursts fast during charge/leap
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.95D)
                .add(Attributes.FOLLOW_RANGE, 60.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_ANIM_SEQ, 0);
    }

    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public void setPhase(int phase) { this.entityData.set(DATA_PHASE, phase); }
    public int getActionState() { return this.entityData.get(DATA_ACTION); }
    private boolean attackFacingLocked = false;
    public void setActionState(int action) {
        this.attackFacingLocked = false;
        this.entityData.set(DATA_ACTION, action);
        if (action != ACTION_NONE) {
            this.entityData.set(DATA_ANIM_SEQ, this.entityData.get(DATA_ANIM_SEQ) + 1);
        }
    }
    public boolean isAttackFacingLocked() { return this.attackFacingLocked; }
    public void setAttackFacingLocked(boolean locked) { this.attackFacingLocked = locked; }
    public int getAnimSeq() { return this.entityData.get(DATA_ANIM_SEQ); }
    public boolean isParryStunned() { return this.parryStunTicks > 0; }

    public void triggerParryStun() {
        this.roarTicks = 0;
        this.parryStunTicks = 100; // 5 seconds stunned, 1.75x damage taken!
        this.setActionState(ACTION_STUNNED);
        this.getNavigation().stop();
        this.playSound(WolfBossMod.BOAR_STUN.get(), 2.6F, 1.0F);
        if (this.level() instanceof ServerLevel sl) {
            WolfBossNetwork.sendShakeNearby(sl, this.position(), 32.0D, 1.8F, 16);
            for (ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(this) <= 56.0D * 56.0D) {
                    sp.displayClientMessage(Component.translatable("message.wolfboss.boar_stunned"), true);
                }
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BoarKingCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 32.0F));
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
        if (target instanceof GuardHoglinEntity) return;
        super.setTarget(target);
        if (target != null && this.level() instanceof ServerLevel sl) {
            List<GuardHoglinEntity> guards = sl.getEntitiesOfClass(
                    GuardHoglinEntity.class, this.getBoundingBox().inflate(52.0D),
                    g -> this.getUUID().equals(g.getBossUuid()) && g.isAlive());
            for (GuardHoglinEntity g : guards) {
                g.setTarget(target);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof GuardHoglinEntity) return false;
        if (source.is(DamageTypes.LIGHTNING_BOLT)) return false;
        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL)) {
            if (this.getPhase() == 2 && !this.isParryStunned()) {
                amount *= 0.80F; // 20% damage reduction in Phase 2 (disabled while parry-stunned!)
            }
            amount = Math.min(amount, SINGLE_HIT_DAMAGE_CAP);
        }
        return super.hurt(source, amount);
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

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            // Restore clear weather if Phase 2 triggered thunder
            if (this.changedWeather) {
                sl.setWeatherParameters(6000, 0, false, false);
                this.changedWeather = false;
            }
            // Despawn Guard Hoglins with lightning flash
            List<GuardHoglinEntity> guards = sl.getEntitiesOfClass(
                    GuardHoglinEntity.class, this.getBoundingBox().inflate(64.0D),
                    g -> this.getUUID().equals(g.getBossUuid()));
            for (GuardHoglinEntity g : guards) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, g.getX(), g.getY() + 0.9D, g.getZ(), 24, 0.5D, 0.5D, 0.5D, 0.08D);
                g.discard();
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
        if (this.isParryStunned() || act == ACTION_CHARGE || act == ACTION_DOUBLE_CHARGE || act == ACTION_THUNDER_STOMP) return;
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

        // Permanent Regeneration II while alive (visible=true, safe refresh <100 ticks)
        if (this.isAlive()) {
            MobEffectInstance reg = this.getEffect(MobEffects.REGENERATION);
            if (reg == null || reg.getDuration() < 100 || reg.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 1, false, true, true));
            }
        }

        // Parry Stun countdown
        if (this.parryStunTicks > 0) {
            this.parryStunTicks--;
            this.getNavigation().stop();
            if (this.getActionState() != ACTION_STUNNED) {
                this.setActionState(ACTION_STUNNED);
            }
            if (this.parryStunTicks % 4 == 0 && this.level() instanceof ServerLevel sl) {
                double a = this.tickCount * 0.45D;
                sl.sendParticles(ParticleTypes.CRIT,
                        this.getX() + Math.cos(a) * 1.4D, this.getY() + 3.2D, this.getZ() + Math.sin(a) * 1.4D,
                        3, 0.15D, 0.08D, 0.15D, 0.02D);
            }
            if (this.parryStunTicks == 0) {
                this.setActionState(ACTION_NONE);
            }
            return;
        }

        // Phase 2 Storm Surge at <= 50% HP: +100 HP heal + thunder weather + storm lightning ring!
        if (!this.phase2Triggered && this.isAlive() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            this.phase2Triggered = true;
            this.setPhase(2);
            this.heal(100.0F);
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            this.bossEvent.setName(Component.translatable("entity.wolfboss.boar_king.phase2"));
            this.bossEvent.setDarkenScreen(true);
            this.setActionState(ACTION_ROAR);
            this.roarTicks = 28; // Exact 1.4s roar length!
            this.getNavigation().stop();

            if (this.level() instanceof ServerLevel sl) {
                sl.setWeatherParameters(0, 6000, true, true);
                this.changedWeather = true;
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 64.0D * 64.0D) {
                        sp.displayClientMessage(Component.translatable("message.wolfboss.boar_phase2"), true);
                    }
                }
            }
        }

        // Phase 2 Roar execution
        if (this.roarTicks > 0) {
            this.roarTicks--;
            this.getNavigation().stop();
            if (this.roarTicks == 22 && this.level() instanceof ServerLevel sl) {
                this.playSound(WolfBossMod.BOAR_ROAR.get(), 2.8F, 0.9F);
                this.playSound(WolfBossMod.BOAR_THUNDER.get(), 2.8F, 1.0F);
                for (int i = 0; i < 6; i++) {
                    double a = (i / 6.0D) * Math.PI * 2.0D;
                    spawnStormLightning(sl, this.position().add(Math.cos(a) * 6.0D, 0, Math.sin(a) * 6.0D), 18.0F, false);
                }
                this.dealAreaDamage(this.position(), 8.0D, 18.0F, 0.65D, true);
                WolfBossNetwork.sendShakeNearby(sl, this.position(), 40.0D, 2.2F, 24);
                this.summonGuardHoglins(sl, 2);
            }
            if (this.roarTicks == 0 && this.getActionState() == ACTION_ROAR) {
                this.setActionState(ACTION_NONE);
            }
        }

        // Periodic Guard Hoglin summon
        if (this.getTarget() != null && this.roarTicks <= 0) {
            if (this.summonCooldown > 0) {
                this.summonCooldown--;
            } else {
                this.summonCooldown = this.getPhase() == 2 ? 320 : 420;
                if (this.level() instanceof ServerLevel sl) {
                    this.summonGuardHoglins(sl, this.getPhase() == 2 ? 2 : 1);
                }
            }
        }

        // Phase 2 storm spark aura
        if (this.getPhase() == 2 && this.tickCount % 4 == 0 && this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    this.getX(), this.getY() + 1.8D, this.getZ(),
                    4, 1.4D, 1.0D, 1.4D, 0.04D);
        }
    }

    public void spawnStormLightning(ServerLevel sl, Vec3 pos, float damage, boolean applyStun) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(pos);
            bolt.setVisualOnly(true); // Zero fire / terrain destruction!
            sl.addFreshEntity(bolt);
        }
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 1.0D, pos.z, 20, 1.0D, 1.4D, 1.0D, 0.08D);
        this.dealAreaDamage(pos, 3.4D, damage, 0.45D, applyStun);
    }

    public float getPhaseDamageMultiplier() {
        return this.getPhase() == 2 ? 1.5F : 1.0F;
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * this.getPhaseDamageMultiplier();
        return target.hurt(this.damageSources().mobAttack(this), dmg);
    }

    public void throwBoulderAt(LivingEntity target, boolean stormy) {
        if (this.level().isClientSide) return;
        Vec3 origin = this.position().add(0, 1.9D, 0).add(Vec3.directionFromRotation(0, this.getYRot()).scale(2.2D));
        Vec3 diff = target.position().add(0, target.getBbHeight() * 0.5D, 0).subtract(origin);
        double dist = diff.horizontalDistance();
        double arcY = Mth.clamp(dist * 0.015D, 0.08D, 0.42D);
        Vec3 aim = diff.add(0, arcY * dist * 0.15D + 0.25D, 0);
        Vec3 dir = aim.lengthSqr() > 1.0e-4D ? aim.normalize() : Vec3.directionFromRotation(0, this.getYRot());
        float dmg = 18.0F * this.getPhaseDamageMultiplier();
        this.level().addFreshEntity(StormBoulderEntity.create(this.level(), this, origin, dir, dmg, stormy));
        this.playSound(WolfBossMod.ROCK_THROW.get(), 2.2F, 1.0F);
    }

    public void throwOmniBoulders(boolean stormy) {
        if (this.level().isClientSide) return;
        int count = stormy ? 8 : 6;
        float dmg = 15.0F * this.getPhaseDamageMultiplier();
        for (int i = 0; i < count; i++) {
            double a = (i / (double) count) * Math.PI * 2.0D;
            Vec3 dir = new Vec3(Math.cos(a), 0.14D, Math.sin(a));
            Vec3 origin = this.position().add(Math.cos(a) * 2.0D, 1.8D, Math.sin(a) * 2.0D);
            this.level().addFreshEntity(StormBoulderEntity.create(this.level(), this, origin, dir, dmg, stormy));
        }
        this.playSound(WolfBossMod.ROCK_THROW.get(), 2.5F, 0.85F);
    }

    private void summonGuardHoglins(ServerLevel sl, int count) {
        List<GuardHoglinEntity> existing = sl.getEntitiesOfClass(
                GuardHoglinEntity.class, this.getBoundingBox().inflate(52.0D),
                g -> this.getUUID().equals(g.getBossUuid()) && g.isAlive());
        int toSpawn = Math.min(count, MAX_GUARD_HOGLINS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double a = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(a) * 4.5D;
            double sz = this.getZ() + Math.sin(a) * 4.5D;
            GuardHoglinEntity hog = WolfBossMod.GUARD_HOGLIN.get().create(sl);
            if (hog != null) {
                hog.moveTo(sx, this.getY() + 0.5D, sz, this.getYRot(), 0.0F);
                hog.setBossUuid(this.getUUID());
                if (this.getTarget() != null) {
                    hog.setTarget(this.getTarget());
                }
                sl.addFreshEntity(hog);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, sx, this.getY() + 0.9D, sz, 20, 0.5D, 0.5D, 0.5D, 0.06D);
            }
        }
    }

    public int dealAreaDamage(Vec3 center, double radius, float damage, double knockback, boolean applyStun) {
        return dealAreaDamage(center, radius, damage, knockback, applyStun, null);
    }

    public int dealAreaDamage(Vec3 center, double radius, float damage, double knockback, boolean applyStun,
                              @Nullable Set<UUID> alreadyHit) {
        float finalDamage = damage * this.getPhaseDamageMultiplier();
        AABB box = new AABB(
                center.x - radius, center.y - 2.0D, center.z - radius,
                center.x + radius, center.y + 4.5D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != this && !(e instanceof GuardHoglinEntity) && e.isAlive()
                        && (alreadyHit == null || !alreadyHit.contains(e.getUUID()))
                        && e.distanceToSqr(center) <= radius * radius);
        int hitCount = 0;
        for (LivingEntity target : targets) {
            if (target.hurt(this.damageSources().mobAttack(this), finalDamage)) {
                hitCount++;
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                Vec3 push = target.position().subtract(center);
                if (push.lengthSqr() < 1e-4) push = Vec3.directionFromRotation(0, this.getYRot());
                push = push.normalize().scale(knockback); // Moderate knockback!
                target.push(push.x, 0.24D, push.z);
                if (applyStun) {
                    // 1.0s (20 ticks) stun on big hits!
                    StunEffect.applyStun(target, 20, true);
                }
            }
        }
        return hitCount;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", this.getPhase());
        tag.putBoolean("Phase2Triggered", this.phase2Triggered);
        tag.putBoolean("ChangedWeather", this.changedWeather);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Phase")) {
            int p = tag.getInt("Phase");
            this.setPhase(p);
            if (p == 2) {
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.boar_king.phase2"));
                this.bossEvent.setDarkenScreen(true);
            }
        }
        this.phase2Triggered = tag.getBoolean("Phase2Triggered");
        this.changedWeather = tag.getBoolean("ChangedWeather");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<BoarKingEntity> state) {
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

        int act = this.getActionState();
        switch (act) {
            case ACTION_STUNNED -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_STUNNED);
            }
            case ACTION_CHARGE, ACTION_DOUBLE_CHARGE -> {
                state.getController().setAnimationSpeed(this.getPhase() == 2 ? 1.25D : 1.10D);
                return state.setAndContinue(ANIM_CHARGE);
            }
            case ACTION_SLAM, ACTION_THUNDER_STOMP -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_SLAM);
            }
            case ACTION_DIG -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_DIG);
            }
            case ACTION_ROAR -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_ROAR);
            }
            default -> {
                state.getController().setAnimationSpeed(this.getPhase() == 2 ? 1.15D : 1.0D);
                return state.isMoving() ? state.setAndContinue(ANIM_WALK) : state.setAndContinue(ANIM_IDLE);
            }
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== BOAR KING COMBAT AI (8 VARIED ATTACKS) ====================
    static class BoarKingCombatGoal extends Goal {
        private final BoarKingEntity boss;
        private int activeMove = ACTION_NONE;
        private int timer = 0;
        private int cooldown = 20;
        private int omniCooldown = 120;
        private int stompCooldown = 110;
        private int tempestCooldown = 140;
        private int doubleChargeCooldown = 130;
        private Vec3 chargeDir = Vec3.ZERO;
        private boolean hitDone = false;
        private int landTick = -1;
        private int turnPauseTicks = 0;
        private int digKind = 0; // 0=boulder volley, 1=omni boulders
        private int volleyLeft = 0;
        private int dashesLeft = 0;
        private final Set<UUID> hitTargetsThisDash = new HashSet<>();

        public BoarKingCombatGoal(BoarKingEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive()
                    && boss.roarTicks <= 0
                    && !boss.isParryStunned()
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
            activeMove = ACTION_NONE;
            timer = 0;
            hitDone = false;
            landTick = -1;
            turnPauseTicks = 0;
            hitTargetsThisDash.clear();
            boss.setAttackFacingLocked(false);
            if (!boss.isParryStunned() && boss.roarTicks <= 0) {
                boss.setActionState(ACTION_NONE);
            }
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive() || boss.roarTicks > 0
                    || boss.isParryStunned() || boss.hasEffect(WolfBossMod.STUN.get())) {
                return;
            }

            boolean p2 = boss.getPhase() == 2;
            double dist = boss.distanceTo(target);
            if (activeMove != ACTION_CHARGE && activeMove != ACTION_DOUBLE_CHARGE && activeMove != ACTION_THUNDER_STOMP
                    && !boss.isAttackFacingLocked()) {
                boss.getLookControl().setLookAt(target, 28.0F, 28.0F);
            }
            if (omniCooldown > 0) omniCooldown--;
            if (stompCooldown > 0) stompCooldown--;
            if (tempestCooldown > 0) tempestCooldown--;
            if (doubleChargeCooldown > 0) doubleChargeCooldown--;

            if (activeMove == ACTION_NONE) {
                // Heavy deliberate stride between moves
                boss.getNavigation().moveTo(target, p2 ? 1.05D : 0.92D);
                if (boss.tickCount % 14 == 0 && boss.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
                    boss.playSound(WolfBossMod.BOAR_STOMP.get(), 0.75F, 0.95F);
                }
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                float roll = boss.getRandom().nextFloat();
                if (tempestCooldown <= 0 && dist < 10.0D && roll < 0.35F) {
                    tempestCooldown = p2 ? 150 : 200;
                    startMove(ACTION_ROAR);
                } else if (stompCooldown <= 0 && dist >= 4.0D && dist <= 16.0D && roll < 0.45F) {
                    stompCooldown = p2 ? 120 : 160;
                    aimCharge(target);
                    startMove(ACTION_THUNDER_STOMP);
                } else if (p2 && doubleChargeCooldown <= 0 && dist >= 6.0D && dist <= 22.0D && roll < 0.55F) {
                    doubleChargeCooldown = 140;
                    dashesLeft = 2;
                    turnPauseTicks = 0;
                    aimCharge(target);
                    startMove(ACTION_DOUBLE_CHARGE);
                } else if (omniCooldown <= 0 && roll < 0.45F) {
                    omniCooldown = p2 ? 130 : 175;
                    digKind = 1;
                    startMove(ACTION_DIG);
                } else if (dist < 5.5D && roll < 0.65F) {
                    startMove(ACTION_SLAM);
                } else if (dist >= 6.5D && dist <= 20.0D && roll < 0.50F) {
                    aimCharge(target);
                    startMove(ACTION_CHARGE);
                } else {
                    digKind = 0;
                    volleyLeft = p2 ? 2 : 1;
                    startMove(ACTION_DIG);
                }
                return;
            }

            timer++;
            switch (activeMove) {
                case ACTION_SLAM -> {
                    boss.getNavigation().stop();
                    if (timer == 1) {
                        boss.playSound(WolfBossMod.BOAR_ROAR.get(), 1.6F, 1.1F);
                        if (dist > 2.8D && dist <= 6.8D) {
                            aimCharge(target);
                            boss.setDeltaMovement(chargeDir.x * 0.36D, boss.getDeltaMovement().y, chargeDir.z * 0.36D);
                        }
                    }
                    if (timer >= 6) boss.setAttackFacingLocked(true);
                    // slam (0.95s = 19t): exact ground impact at 0.55s (tick 11)!
                    if (!hitDone && timer == 11) {
                        hitDone = true;
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(2.8D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaDamage(hitPos, 5.2D, 22.0F, 0.60D, true);
                        boss.playSound(WolfBossMod.ROCK_SMASH.get(), 2.2F, 0.88F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 0.6D, hitPos.z, 22, 1.6D, 0.4D, 1.6D, 0.14D);
                            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, hitPos.x, boss.getY() + 0.4D, hitPos.z, 18, 1.8D, 0.25D, 1.8D, 0.06D);
                            WolfBossNetwork.sendShakeNearby(sl, hitPos, 28.0D, 1.4F, 12);
                        }
                    }
                    if (timer >= 19) finishMove(p2 ? 16 : 22);
                }
                case ACTION_THUNDER_STOMP -> {
                    boss.getNavigation().stop();
                    // slam (0.95s = 19t): leap at tick 1 with vy=0.35 (10t airtime) -> lands right at 0.55s (tick 11) slam impact!
                    if (timer == 1) {
                        aimCharge(target);
                        boss.faceDirection(chargeDir);
                        boss.playSound(WolfBossMod.BOAR_ROAR.get(), 1.9F, 1.0F);
                        double hSpd = Mth.clamp(dist * 0.095D, 0.35D, 1.05D);
                        boss.setDeltaMovement(chargeDir.x * hSpd, 0.35D, chargeDir.z * hSpd);
                    }
                    if (!hitDone && ((timer >= 7 && boss.onGround()) || timer >= 12)) {
                        hitDone = true;
                        landTick = timer;
                        boss.playSound(WolfBossMod.ROCK_SMASH.get(), 2.4F, 0.85F);
                        boss.playSound(WolfBossMod.BOAR_THUNDER.get(), 2.2F, 1.1F);
                        boss.dealAreaDamage(boss.position(), 6.2D, 22.0F, 0.65D, true);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.getX(), boss.getY() + 0.4D, boss.getZ(), 1, 0, 0, 0, 0);
                            int bolts = p2 ? 5 : 3;
                            for (int i = 0; i < bolts; i++) {
                                double a = (i / (double) bolts) * Math.PI * 2.0D;
                                boss.spawnStormLightning(sl, boss.position().add(Math.cos(a) * 4.5D, 0, Math.sin(a) * 4.5D), 16.0F, false);
                            }
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 34.0D, 1.8F, 16);
                        }
                    }
                    if (hitDone && timer >= 19) finishMove(p2 ? 18 : 24);
                }
                case ACTION_CHARGE -> {
                    int dur = p2 ? 18 : 20;
                    double spd = p2 ? 1.30D : 1.15D;
                    boss.getNavigation().stop();
                    boss.faceDirection(chargeDir);
                    if (timer == 1) boss.playSound(WolfBossMod.BOAR_ROAR.get(), 2.0F, 0.95F);
                    if (timer % 4 == 0) boss.playSound(WolfBossMod.BOAR_STOMP.get(), 1.1F, 1.1F);
                    boss.setDeltaMovement(chargeDir.x * spd, boss.getDeltaMovement().y, chargeDir.z * spd);
                    if (timer >= 2 && timer <= dur - 1) {
                        Vec3 hitCenter = boss.position().add(chargeDir.scale(2.0D));
                        int hits = boss.dealAreaDamage(hitCenter, 4.0D, 24.0F, 0.65D, true, hitTargetsThisDash);
                        if (hits > 0) {
                            boss.playSound(WolfBossMod.ROCK_SMASH.get(), 1.8F, 1.0F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.CRIT, hitCenter.x, boss.getY() + 1.4D, hitCenter.z, 16, 1.0D, 0.5D, 1.0D, 0.14D);
                                WolfBossNetwork.sendShakeNearby(sl, hitCenter, 24.0D, 1.1F, 10);
                            }
                        }
                    }
                    if (timer >= dur) finishMove(p2 ? 16 : 22);
                }
                case ACTION_DOUBLE_CHARGE -> {
                    boss.getNavigation().stop();
                    if (turnPauseTicks > 0) {
                        turnPauseTicks--;
                        timer--; // Keep dash timer paused during turnaround
                        aimCharge(target);
                        boss.faceDirection(chargeDir);
                        boss.setDeltaMovement(boss.getDeltaMovement().x * 0.4D, boss.getDeltaMovement().y, boss.getDeltaMovement().z * 0.4D);
                        if (boss.level() instanceof ServerLevel sl && turnPauseTicks % 2 == 0) {
                            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, boss.getX(), boss.getY() + 1.5D, boss.getZ(), 10, 1.1D, 0.7D, 1.1D, 0.06D);
                        }
                        if (turnPauseTicks == 0) {
                            timer = 0;
                            hitTargetsThisDash.clear();
                        }
                        return;
                    }
                    int dashDur = 15;
                    double spd = 1.34D;
                    boss.faceDirection(chargeDir);
                    if (timer == 1) boss.playSound(WolfBossMod.BOAR_ROAR.get(), 2.0F, 1.05F);
                    if (timer % 4 == 0) boss.playSound(WolfBossMod.BOAR_STOMP.get(), 1.1F, 1.15F);
                    boss.setDeltaMovement(chargeDir.x * spd, boss.getDeltaMovement().y, chargeDir.z * spd);
                    if (timer % 5 == 0 && boss.level() instanceof ServerLevel sl) {
                        boss.spawnStormLightning(sl, boss.position().subtract(chargeDir.scale(1.8D)), 14.0F, false);
                    }
                    if (timer >= 2 && timer <= dashDur - 1) {
                        Vec3 hitCenter = boss.position().add(chargeDir.scale(2.0D));
                        int hits = boss.dealAreaDamage(hitCenter, 4.0D, 24.0F, 0.60D, true, hitTargetsThisDash);
                        if (hits > 0) {
                            boss.playSound(WolfBossMod.ROCK_SMASH.get(), 1.8F, 1.05F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, hitCenter.x, boss.getY() + 1.4D, hitCenter.z, 18, 1.0D, 0.6D, 1.0D, 0.12D);
                                WolfBossNetwork.sendShakeNearby(sl, hitCenter, 24.0D, 1.1F, 10);
                            }
                        }
                    }
                    if (timer >= dashDur) {
                        dashesLeft--;
                        if (dashesLeft > 0 && target.isAlive()) {
                            turnPauseTicks = 7; // Crisp brake & turn toward target before 2nd charge!
                        } else {
                            finishMove(20);
                        }
                    }
                }
                case ACTION_DIG -> {
                    boss.getNavigation().stop();
                    if (timer >= 11) boss.setAttackFacingLocked(true);
                    // dig (0.95s = 19t): upward tusk-flick launches boulders at 0.80s (tick 16)!
                    if (!hitDone && timer == 16) {
                        hitDone = true;
                        if (digKind == 1) {
                            boss.throwOmniBoulders(p2);
                        } else {
                            boss.throwBoulderAt(target, p2);
                        }
                        if (boss.level() instanceof ServerLevel sl) {
                            Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(2.2D);
                            sl.sendParticles(ParticleTypes.CLOUD, boss.getX() + fwd.x, boss.getY() + 0.8D, boss.getZ() + fwd.z, 14, 0.9D, 0.4D, 0.9D, 0.08D);
                        }
                    }
                    if (timer >= 19) {
                        if (digKind == 0 && volleyLeft > 1 && target.isAlive()) {
                            volleyLeft--;
                            startMove(ACTION_DIG);
                        } else {
                            finishMove(p2 ? 16 : 22);
                        }
                    }
                }
                case ACTION_ROAR -> {
                    boss.getNavigation().stop();
                    // roar (1.4s = 28t): jaw opens wide at 0.30s (tick 6)!
                    if (!hitDone && timer == 6) {
                        hitDone = true;
                        boss.playSound(WolfBossMod.BOAR_ROAR.get(), 2.4F, 0.9F);
                        boss.playSound(WolfBossMod.BOAR_THUNDER.get(), 2.0F, 1.0F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, boss.getX(), boss.getY() + 1.8D, boss.getZ(), 42, 2.5D, 1.2D, 2.5D, 0.12D);
                            int pillars = p2 ? 6 : 4;
                            for (int i = 0; i < pillars; i++) {
                                double a = (i / (double) pillars) * Math.PI * 2.0D + boss.getRandom().nextDouble() * 0.4D;
                                double r = 4.5D + boss.getRandom().nextDouble() * 3.0D;
                                boss.spawnStormLightning(sl, boss.position().add(Math.cos(a) * r, 0, Math.sin(a) * r), 18.0F, true);
                            }
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 36.0D, 1.8F, 18);
                        }
                    }
                    if (timer >= 28) finishMove(p2 ? 18 : 24);
                }
                default -> finishMove(18);
            }
        }

        private void aimCharge(LivingEntity target) {
            Vec3 diff = target.position().subtract(boss.position()).multiply(1, 0, 1);
            chargeDir = diff.lengthSqr() > 1e-4 ? diff.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
        }

        private void startMove(int action) {
            activeMove = action;
            timer = 0;
            hitDone = false;
            landTick = -1;
            hitTargetsThisDash.clear();
            boss.getNavigation().stop();
            if (action == ACTION_CHARGE || action == ACTION_DOUBLE_CHARGE) {
                boss.faceDirection(chargeDir);
            }
            boss.setActionState(action);
        }

        private void finishMove(int nextCd) {
            activeMove = ACTION_NONE;
            timer = 0;
            hitDone = false;
            landTick = -1;
            turnPauseTicks = 0;
            hitTargetsThisDash.clear();
            cooldown = nextCd;
            boss.setActionState(ACTION_NONE);
        }
    }
}
