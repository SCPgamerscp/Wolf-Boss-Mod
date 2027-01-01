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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public class DeerKingEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_CHARGE = 1;
    public static final int ACTION_GORE = 2;
    public static final int ACTION_ROAR = 3;
    public static final int ACTION_CAST = 4;
    public static final int ACTION_MULTI_CHARGE = 5;
    public static final int ACTION_SHOCKWAVE = 6;

    private static final float SINGLE_HIT_DAMAGE_CAP = 150.0F;
    private static final int MAX_DEER_MINIONS = 4;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(DeerKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(DeerKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(DeerKingEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.deer_king.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.deer_king.walk");
    private static final RawAnimation ANIM_CHARGE = RawAnimation.begin().thenLoop("animation.deer_king.charge");
    private static final RawAnimation ANIM_GORE = RawAnimation.begin().thenPlayAndHold("animation.deer_king.gore");
    private static final RawAnimation ANIM_ROAR = RawAnimation.begin().thenPlayAndHold("animation.deer_king.roar");
    private static final RawAnimation ANIM_CAST = RawAnimation.begin().thenPlayAndHold("animation.deer_king.cast");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.deer_king.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.deer_king"),
            BossEvent.BossBarColor.GREEN,
            BossEvent.BossBarOverlay.NOTCHED_12);

    private boolean phase2Triggered = false;
    private int roarTicks = 0;
    private int sanctuaryFieldTicks = 0;
    private Vec3 sanctuaryFieldCenter = Vec3.ZERO;
    private int judgmentStrikesLeft = 0;
    private int judgmentStrikeTimer = 0;
    private int summonCooldown = 280;
    private int lastClientAnimSeq = -1;

    // New attack state: Celestial Pillars (telegraphed delayed lightning pillars)
    private final List<Vec3> pendingPillars = new ArrayList<>();
    private int pillarTimer = 0;

    // New attack state: Expanding Sacred Shockwave rings
    private int shockwaveRingsLeft = 0;
    private int shockwaveRingTimer = 0;
    private int shockwaveStep = 0;
    private Vec3 shockwaveCenter = Vec3.ZERO;

    public DeerKingEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 800;
        this.setMaxUpStep(1.6F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1200.0D)
                .add(Attributes.ARMOR, 25.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 15.0D)
                .add(Attributes.ATTACK_DAMAGE, 22.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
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
        this.goalSelector.addGoal(1, new DeerKingCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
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
        if (target instanceof DeerMinionEntity) {
            return;
        }
        super.setTarget(target);
        if (target != null && this.level() instanceof ServerLevel sl) {
            List<DeerMinionEntity> minions = sl.getEntitiesOfClass(
                    DeerMinionEntity.class, this.getBoundingBox().inflate(52.0D),
                    m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
            for (DeerMinionEntity m : minions) {
                m.setTarget(target);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof DeerMinionEntity) {
            return false;
        }
        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL)) {
            if (this.getPhase() == 2) {
                amount *= 0.75F; // 25% damage reduction in Phase 2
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
            List<DeerMinionEntity> minions = sl.getEntitiesOfClass(
                    DeerMinionEntity.class, this.getBoundingBox().inflate(64.0D),
                    m -> this.getUUID().equals(m.getBossUuid()));
            for (DeerMinionEntity m : minions) {
                sl.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + 0.8D, m.getZ(), 16, 0.4D, 0.5D, 0.4D, 0.05D);
                m.discard();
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
        if (act == ACTION_CHARGE || act == ACTION_MULTI_CHARGE) return;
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

        // Phase 2 Radiant Awakening at <= 50% HP: +150 HP heal + Grand Lightning Ring!
        if (!this.phase2Triggered && this.isAlive() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            this.phase2Triggered = true;
            this.setPhase(2);
            this.heal(150.0F);
            this.bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
            this.bossEvent.setName(Component.translatable("entity.wolfboss.deer_king.phase2"));
            this.bossEvent.setDarkenScreen(true);
            this.setActionState(ACTION_ROAR);
            this.roarTicks = 40;
            this.getNavigation().stop();

            if (this.level() instanceof ServerLevel sl) {
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 64.0D * 64.0D) {
                        sp.displayClientMessage(Component.translatable("message.wolfboss.deer_phase2"), true);
                    }
                }
            }
        }

        // Roar / Phase 2 Awakening execution
        if (this.roarTicks > 0) {
            this.roarTicks--;
            this.getNavigation().stop();
            if (this.roarTicks == 32 && this.level() instanceof ServerLevel sl) {
                this.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 3.0F, 0.85F);
                this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 2.2F, 1.35F);
                for (int i = 0; i < 6; i++) {
                    double a = (i / 6.0D) * Math.PI * 2.0D;
                    Vec3 p = this.position().add(Math.cos(a) * 6.5D, 0, Math.sin(a) * 6.5D);
                    spawnSacredLightning(sl, p, 22.0F);
                }
                this.dealAreaDamage(this.position(), 9.0D, 20.0F, 2.0D);
                WolfBossNetwork.sendShakeNearby(sl, this.position(), 42.0D, 2.2F, 26);
                this.activateSanctuaryField();
                this.summonDeerMinions(sl, 2);
            }
            if (this.roarTicks == 0 && this.getActionState() == ACTION_ROAR) {
                this.setActionState(ACTION_NONE);
            }
        }

        // Periodic minion summon in combat
        if (this.getTarget() != null && this.roarTicks <= 0) {
            if (this.summonCooldown > 0) {
                this.summonCooldown--;
            } else {
                this.summonCooldown = this.getPhase() == 2 ? 320 : 420;
                if (this.level() instanceof ServerLevel sl) {
                    this.summonDeerMinions(sl, this.getPhase() == 2 ? 2 : 1);
                }
            }
        }

        // Active Sanctuary Field tick (heals self/minions + Weakness II & Glowing on foes — NO movement slowdown!)
        if (this.sanctuaryFieldTicks > 0) {
            this.sanctuaryFieldTicks--;
            if (this.level() instanceof ServerLevel sl) {
                if (this.sanctuaryFieldTicks % 4 == 0) {
                    double r = 10.0D;
                    for (int i = 0; i < 28; i++) {
                        double a = (i / 28.0D) * Math.PI * 2.0D;
                        sl.sendParticles(this.getPhase() == 2 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                                sanctuaryFieldCenter.x + Math.cos(a) * r,
                                sanctuaryFieldCenter.y + 0.35D,
                                sanctuaryFieldCenter.z + Math.sin(a) * r,
                                1, 0.1D, 0.15D, 0.1D, 0.01D);
                    }
                }
                if (this.sanctuaryFieldTicks % 20 == 0) {
                    AABB box = new AABB(
                            sanctuaryFieldCenter.x - 10.0D, sanctuaryFieldCenter.y - 2.0D, sanctuaryFieldCenter.z - 10.0D,
                            sanctuaryFieldCenter.x + 10.0D, sanctuaryFieldCenter.y + 4.5D, sanctuaryFieldCenter.z + 10.0D);
                    List<LivingEntity> inField = sl.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive);
                    for (LivingEntity e : inField) {
                        if (e == this || e instanceof DeerMinionEntity) {
                            e.heal(1.0F);
                        } else {
                            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 1));
                            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0));
                        }
                    }
                }
            }
        }

        // Phase 2 Ultimate: Sanctuary Judgment (3 rapid sacred lightning strikes synced within cast animation!)
        if (this.judgmentStrikesLeft > 0) {
            this.judgmentStrikeTimer--;
            if (this.judgmentStrikeTimer <= 0) {
                this.judgmentStrikesLeft--;
                this.judgmentStrikeTimer = 4; // Strikes at cast tick 14, 18, 22 -> finishes inside cast animation!
                LivingEntity target = this.getTarget();
                if (target != null && target.isAlive() && this.level() instanceof ServerLevel sl) {
                    spawnSacredLightning(sl, target.position(), 24.0F);
                    WolfBossNetwork.sendShakeNearby(sl, target.position(), 26.0D, 1.2F, 10);
                }
            }
        }

        // Celestial Pillars telegraph (runs during cast windup ticks 1..13, erupts cleanly on cast snap at tick 14!)
        if (!this.pendingPillars.isEmpty() && this.level() instanceof ServerLevel sl) {
            this.pillarTimer--;
            if (this.pillarTimer > 0) {
                if (this.pillarTimer % 2 == 0) {
                    for (Vec3 p : this.pendingPillars) {
                        for (int y = 0; y < 5; y++) {
                            sl.sendParticles(this.getPhase() == 2 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                                    p.x, p.y + 0.3D + y * 1.1D, p.z,
                                    2, 0.35D, 0.2D, 0.35D, 0.02D);
                        }
                    }
                }
            } else {
                this.eruptCelestialPillars(sl);
            }
        }

        // Expanding Sacred Shockwave rings (r = 4.5 -> 8.5 -> 12.5)
        if (this.shockwaveRingsLeft > 0 && this.level() instanceof ServerLevel sl) {
            this.shockwaveRingTimer--;
            if (this.shockwaveRingTimer <= 0) {
                this.shockwaveRingsLeft--;
                this.shockwaveRingTimer = 6;
                this.shockwaveStep++;
                double radius = 4.5D + (this.shockwaveStep - 1) * 4.0D;
                double inner = Math.max(0.0D, radius - 3.2D);
                int pts = (int) (radius * 7);
                for (int i = 0; i < pts; i++) {
                    double a = (i / (double) pts) * Math.PI * 2.0D;
                    sl.sendParticles(this.getPhase() == 2 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                            shockwaveCenter.x + Math.cos(a) * radius,
                            shockwaveCenter.y + 0.6D,
                            shockwaveCenter.z + Math.sin(a) * radius,
                            2, 0.15D, 0.25D, 0.15D, 0.04D);
                }
                if (this.shockwaveStep == 1) {
                    sl.sendParticles(ParticleTypes.SONIC_BOOM, shockwaveCenter.x, shockwaveCenter.y + 1.5D, shockwaveCenter.z, 1, 0, 0, 0, 0);
                }
                float dmg = this.getPhase() == 2 ? 25.0F : 19.0F;
                this.dealRingDamage(shockwaveCenter, inner, radius + 1.0D, dmg, 1.65D);
                this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 1.35F);
                WolfBossNetwork.sendShakeNearby(sl, shockwaveCenter, 34.0D, 1.4F, 12);
            }
        }

        // Phase 2 golden aura particles
        if (this.getPhase() == 2 && this.tickCount % 4 == 0 && this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD,
                    this.getX(), this.getY() + 2.2D, this.getZ(),
                    3, 1.3D, 1.1D, 1.3D, 0.02D);
        }
    }

    public void activateSanctuaryField() {
        this.sanctuaryFieldCenter = this.position();
        this.sanctuaryFieldTicks = 140; // 7 seconds
        this.playSound(SoundEvents.BEACON_ACTIVATE, 2.0F, 1.25F);
    }

    public void startSanctuaryJudgment() {
        this.judgmentStrikesLeft = 3;
        this.judgmentStrikeTimer = 1; // 1st strike hits immediately on cast snap (tick 14), 2nd at 18, 3rd at 22!
        this.playSound(SoundEvents.BEACON_POWER_SELECT, 2.2F, 1.3F);
    }

    public void startSacredShockwave() {
        this.shockwaveCenter = this.position();
        this.shockwaveRingsLeft = 3;
        this.shockwaveRingTimer = 1;
        this.shockwaveStep = 0;
        this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.8F, 1.4F);
    }

    public void startCelestialPillars(LivingEntity target, int delayTicks) {
        this.pendingPillars.clear();
        int count = this.getPhase() == 2 ? 6 : 4;
        Vec3 center = target.position();
        this.pendingPillars.add(center);
        for (int i = 1; i < count; i++) {
            double a = ((i - 1) / (double) (count - 1)) * Math.PI * 2.0D + this.random.nextDouble() * 0.6D;
            double dist = 3.2D + this.random.nextDouble() * 3.8D;
            this.pendingPillars.add(center.add(Math.cos(a) * dist, 0, Math.sin(a) * dist));
        }
        this.pillarTimer = delayTicks;
        this.playSound(SoundEvents.BEACON_POWER_SELECT, 2.0F, 1.5F);
    }

    public void eruptCelestialPillars(ServerLevel sl) {
        if (this.pendingPillars.isEmpty()) return;
        float dmg = this.getPhase() == 2 ? 28.0F : 22.0F;
        for (Vec3 p : this.pendingPillars) {
            spawnSacredLightning(sl, p, dmg);
        }
        this.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 2.5F, 1.05F);
        WolfBossNetwork.sendShakeNearby(sl, this.position(), 36.0D, 1.6F, 16);
        this.pendingPillars.clear();
        this.pillarTimer = 0;
    }

    public void fireRadiantStarburst(LivingEntity target) {
        if (this.level().isClientSide) return;
        boolean gold = this.getPhase() == 2;
        int count = gold ? 12 : 8;
        for (int i = 0; i < count; i++) {
            double a = (i / (double) count) * Math.PI * 2.0D;
            Vec3 dir = new Vec3(Math.cos(a), 0.05D, Math.sin(a));
            // Half slightly home toward target, half spread cleanly in 360 degrees
            LivingEntity orbTarget = (i % 2 == 0) ? target : null;
            this.level().addFreshEntity(HolyOrbEntity.create(this.level(), this, orbTarget, dir, gold ? 18.0F : 14.0F, gold));
        }
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY() + 2.2D, this.getZ(), 1, 0, 0, 0, 0);
        }
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.6F, 0.95F);
        this.playSound(SoundEvents.BEACON_ACTIVATE, 1.6F, 1.4F);
    }

    public void spawnSacredLightning(ServerLevel sl, Vec3 pos, float damage) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(pos);
            bolt.setVisualOnly(true); // Zero fire / terrain destruction!
            sl.addFreshEntity(bolt);
        }
        sl.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.0D, pos.z, 22, 1.2D, 1.5D, 1.2D, 0.08D);
        this.dealAreaDamage(pos, 3.6D, damage, 0.9D);
    }

    public void fireHolyOrbs(LivingEntity target, int count) {
        if (this.level().isClientSide) return;
        Vec3 diff = target.position().add(0, target.getBbHeight() * 0.5D, 0)
                .subtract(this.position().add(0, this.getBbHeight() * 0.7D, 0));
        Vec3 base = diff.lengthSqr() > 1.0e-4D ? diff.normalize() : Vec3.directionFromRotation(0, this.getYRot());
        boolean gold = this.getPhase() == 2;
        for (int i = 0; i < count; i++) {
            double spread = (i - (count - 1) * 0.5D) * 0.24D;
            double cos = Math.cos(spread), sin = Math.sin(spread);
            Vec3 dir = new Vec3(base.x * cos - base.z * sin, base.y, base.x * sin + base.z * cos);
            this.level().addFreshEntity(HolyOrbEntity.create(this.level(), this, target, dir, gold ? 20.0F : 16.0F, gold));
        }
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.2F, 1.15F);
    }

    private void summonDeerMinions(ServerLevel sl, int count) {
        List<DeerMinionEntity> existing = sl.getEntitiesOfClass(
                DeerMinionEntity.class, this.getBoundingBox().inflate(52.0D),
                m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
        int toSpawn = Math.min(count, MAX_DEER_MINIONS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double a = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(a) * 4.5D;
            double sz = this.getZ() + Math.sin(a) * 4.5D;
            DeerMinionEntity minion = WolfBossMod.DEER_MINION.get().create(sl);
            if (minion != null) {
                minion.moveTo(sx, this.getY() + 0.5D, sz, this.getYRot(), 0.0F);
                minion.setBossUuid(this.getUUID());
                if (this.getTarget() != null) {
                    minion.setTarget(this.getTarget());
                }
                sl.addFreshEntity(minion);
                sl.sendParticles(ParticleTypes.END_ROD, sx, this.getY() + 0.8D, sz, 18, 0.4D, 0.5D, 0.4D, 0.05D);
            }
        }
    }

    public int dealAreaDamage(Vec3 center, double radius, float damage, double knockback) {
        return dealAreaDamage(center, radius, damage, knockback, null);
    }

    public int dealAreaDamage(Vec3 center, double radius, float damage, double knockback,
                              @Nullable Set<UUID> alreadyHit) {
        AABB box = new AABB(
                center.x - radius, center.y - 2.0D, center.z - radius,
                center.x + radius, center.y + 4.5D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != this && !(e instanceof DeerMinionEntity) && e.isAlive()
                        && (alreadyHit == null || !alreadyHit.contains(e.getUUID()))
                        && e.distanceToSqr(center) <= radius * radius);
        int hitCount = 0;
        for (LivingEntity target : targets) {
            if (target.hurt(this.damageSources().mobAttack(this), damage)) {
                hitCount++;
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                Vec3 push = target.position().subtract(center);
                if (push.lengthSqr() < 1e-4) push = Vec3.directionFromRotation(0, this.getYRot());
                push = push.normalize().scale(knockback);
                target.push(push.x, 0.48D, push.z);
            }
        }
        return hitCount;
    }

    public void dealRingDamage(Vec3 center, double innerRadius, double outerRadius, float damage, double knockback) {
        AABB box = new AABB(
                center.x - outerRadius, center.y - 2.0D, center.z - outerRadius,
                center.x + outerRadius, center.y + 4.5D, center.z + outerRadius);
        double innerSq = innerRadius * innerRadius;
        double outerSq = outerRadius * outerRadius;
        List<LivingEntity> targets = this.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> {
                    if (e == this || e instanceof DeerMinionEntity || !e.isAlive()) return false;
                    double dSq = e.distanceToSqr(center);
                    return dSq >= innerSq && dSq <= outerSq;
                });
        for (LivingEntity target : targets) {
            target.hurt(this.damageSources().mobAttack(this), damage);
            Vec3 push = target.position().subtract(center);
            if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
            push = push.normalize().scale(knockback);
            target.push(push.x, 0.55D, push.z);
        }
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
                this.bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.deer_king.phase2"));
                this.bossEvent.setDarkenScreen(true);
            }
        }
        this.phase2Triggered = tag.getBoolean("Phase2Triggered");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<DeerKingEntity> state) {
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
            case ACTION_CHARGE, ACTION_MULTI_CHARGE -> {
                state.getController().setAnimationSpeed(this.getPhase() == 2 ? 1.25D : 1.10D);
                return state.setAndContinue(ANIM_CHARGE);
            }
            case ACTION_GORE -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_GORE);
            }
            case ACTION_CAST -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_CAST);
            }
            case ACTION_ROAR, ACTION_SHOCKWAVE -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_ROAR);
            }
            default -> {
                state.getController().setAnimationSpeed(this.getPhase() == 2 ? 1.25D : 1.0D);
                return state.isMoving() ? state.setAndContinue(ANIM_WALK) : state.setAndContinue(ANIM_IDLE);
            }
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== DEER KING COMBAT AI (10 VARIED MOVES) ====================
    static class DeerKingCombatGoal extends Goal {
        private final DeerKingEntity boss;
        private int activeMove = ACTION_NONE;
        private int timer = 0;
        private int cooldown = 16;
        private int fieldCooldown = 120;
        private int judgmentCooldown = 150;
        private int shockwaveCooldown = 110;
        private int pillarCooldown = 90;
        private int starburstCooldown = 100;
        private int blitzCooldown = 130;
        private Vec3 chargeDir = Vec3.ZERO;
        private boolean hitDone = false;
        private int blitzRemaining = 0;
        private int turnPauseTicks = 0;
        private int castKind = 0; // 0=orbs, 1=lightning, 2=field, 3=judgment, 4=starburst, 6=pillars
        private final Set<UUID> hitTargetsThisDash = new HashSet<>();

        public DeerKingCombatGoal(DeerKingEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive()
                    && boss.roarTicks <= 0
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
            turnPauseTicks = 0;
            hitTargetsThisDash.clear();
            boss.setAttackFacingLocked(false);
            if (boss.roarTicks <= 0) {
                boss.setActionState(ACTION_NONE);
            }
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive() || boss.roarTicks > 0 || boss.hasEffect(WolfBossMod.STUN.get())) {
                return;
            }

            boolean p2 = boss.getPhase() == 2;
            double dist = boss.distanceTo(target);
            if (activeMove != ACTION_CHARGE && activeMove != ACTION_MULTI_CHARGE && !boss.isAttackFacingLocked()) {
                boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            if (fieldCooldown > 0) fieldCooldown--;
            if (judgmentCooldown > 0) judgmentCooldown--;
            if (shockwaveCooldown > 0) shockwaveCooldown--;
            if (pillarCooldown > 0) pillarCooldown--;
            if (starburstCooldown > 0) starburstCooldown--;
            if (blitzCooldown > 0) blitzCooldown--;

            if (activeMove == ACTION_NONE) {
                boss.getNavigation().moveTo(target, p2 ? 1.25D : 1.05D);
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                float roll = boss.getRandom().nextFloat();
                // Priority & rich variety across all 10 moves
                if (fieldCooldown <= 0 && boss.sanctuaryFieldTicks <= 0) {
                    castKind = 2;
                    fieldCooldown = p2 ? 220 : 280;
                    startMove(ACTION_CAST);
                } else if (p2 && judgmentCooldown <= 0 && roll < 0.45F) {
                    castKind = 3;
                    judgmentCooldown = 190;
                    startMove(ACTION_CAST);
                } else if (dist < 7.0D && shockwaveCooldown <= 0 && roll < 0.50F) {
                    shockwaveCooldown = p2 ? 130 : 170;
                    startMove(ACTION_SHOCKWAVE);
                } else if (starburstCooldown <= 0 && roll < 0.45F) {
                    castKind = 4;
                    starburstCooldown = p2 ? 120 : 160;
                    startMove(ACTION_CAST);
                } else if (pillarCooldown <= 0 && roll < 0.55F) {
                    castKind = 6;
                    pillarCooldown = p2 ? 110 : 150;
                    startMove(ACTION_CAST);
                } else if (dist >= 6.0D && dist <= 22.0D && blitzCooldown <= 0 && roll < 0.65F) {
                    blitzCooldown = p2 ? 140 : 190;
                    blitzRemaining = p2 ? 3 : 2;
                    turnPauseTicks = 0;
                    aimCharge(target);
                    startMove(ACTION_MULTI_CHARGE);
                } else if (dist < 5.4D && roll < 0.72F) {
                    startMove(ACTION_GORE);
                } else if (dist >= 6.5D && dist <= 18.0D && roll < 0.55F) {
                    aimCharge(target);
                    startMove(ACTION_CHARGE);
                } else {
                    castKind = boss.getRandom().nextFloat() < 0.55F ? 0 : 1;
                    startMove(ACTION_CAST);
                }
                return;
            }

            timer++;
            switch (activeMove) {
                case ACTION_GORE -> {
                    boss.getNavigation().stop();
                    if (timer == 1 && dist > 2.8D && dist <= 6.8D) {
                        aimCharge(target);
                        boss.setDeltaMovement(chargeDir.x * 0.38D, boss.getDeltaMovement().y, chargeDir.z * 0.38D);
                    }
                    if (timer >= 5) boss.setAttackFacingLocked(true);
                    // gore (0.75s = 15t): antlers sweep up/left at 0.45s (tick 9)!
                    if (!hitDone && timer == 9) {
                        hitDone = true;
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(3.0D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaDamage(hitPos, 4.8D, p2 ? 28.0F : 24.0F, 1.85D);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 1.9F, 0.9F);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, 0.85F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, boss.getY() + 1.9D, hitPos.z, 6, 1.2D, 0.4D, 1.2D, 0.0D);
                            sl.sendParticles(ParticleTypes.END_ROD, hitPos.x, boss.getY() + 1.8D, hitPos.z, 18, 1.1D, 0.7D, 1.1D, 0.09D);
                            WolfBossNetwork.sendShakeNearby(sl, hitPos, 24.0D, 0.9F, 6);
                        }
                    }
                    if (timer >= 15) finishMove(p2 ? 13 : 17);
                }
                case ACTION_CHARGE -> {
                    int dur = p2 ? 16 : 18;
                    double spd = p2 ? 1.28D : 1.12D;
                    boss.getNavigation().stop();
                    boss.faceDirection(chargeDir);
                    boss.setDeltaMovement(chargeDir.x * spd, boss.getDeltaMovement().y, chargeDir.z * spd);
                    if (boss.level() instanceof ServerLevel sl) {
                        sl.sendParticles(p2 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                                boss.getX(), boss.getY() + 1.0D, boss.getZ(), 4, 0.8D, 0.5D, 0.8D, 0.03D);
                    }
                    if (timer >= 2 && timer <= dur - 1) {
                        Vec3 hitCenter = boss.position().add(chargeDir.scale(1.8D));
                        int hits = boss.dealAreaDamage(hitCenter, 3.8D, p2 ? 32.0F : 26.0F, 2.0D, hitTargetsThisDash);
                        if (hits > 0) {
                            boss.playSound(SoundEvents.RAVAGER_ATTACK, 1.9F, 1.05F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.END_ROD, hitCenter.x, boss.getY() + 1.5D, hitCenter.z, 18, 0.9D, 0.6D, 0.9D, 0.12D);
                                WolfBossNetwork.sendShakeNearby(sl, hitCenter, 24.0D, 1.0F, 8);
                            }
                        }
                    }
                    if (timer >= dur) finishMove(p2 ? 14 : 20);
                }
                case ACTION_MULTI_CHARGE -> {
                    boss.getNavigation().stop();
                    if (turnPauseTicks > 0) {
                        turnPauseTicks--;
                        timer--;
                        aimCharge(target);
                        boss.faceDirection(chargeDir);
                        boss.setDeltaMovement(boss.getDeltaMovement().x * 0.4D, boss.getDeltaMovement().y, boss.getDeltaMovement().z * 0.4D);
                        if (boss.level() instanceof ServerLevel sl && turnPauseTicks % 2 == 0) {
                            sl.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 1.6D, boss.getZ(), 8, 1.0D, 0.7D, 1.0D, 0.05D);
                        }
                        if (turnPauseTicks == 0) {
                            timer = 0;
                            hitTargetsThisDash.clear();
                        }
                        return;
                    }
                    int dashDur = 14;
                    double spd = p2 ? 1.32D : 1.15D;
                    boss.faceDirection(chargeDir);
                    if (timer == 1) {
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 1.6F, 1.15F);
                    }
                    boss.setDeltaMovement(chargeDir.x * spd, boss.getDeltaMovement().y, chargeDir.z * spd);
                    if (boss.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.END_ROD,
                                boss.getX(), boss.getY() + 1.1D, boss.getZ(), 5, 0.7D, 0.5D, 0.7D, 0.04D);
                    }
                    if (timer >= 2 && timer <= dashDur - 1) {
                        Vec3 hitCenter = boss.position().add(chargeDir.scale(1.8D));
                        int hits = boss.dealAreaDamage(hitCenter, 3.8D, p2 ? 28.0F : 22.0F, 1.8D, hitTargetsThisDash);
                        if (hits > 0) {
                            boss.playSound(SoundEvents.RAVAGER_ATTACK, 1.8F, 1.15F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.END_ROD, hitCenter.x, boss.getY() + 1.5D, hitCenter.z, 16, 0.9D, 0.6D, 0.9D, 0.12D);
                                WolfBossNetwork.sendShakeNearby(sl, hitCenter, 24.0D, 0.9F, 8);
                            }
                        }
                    }
                    if (timer >= dashDur) {
                        blitzRemaining--;
                        if (blitzRemaining > 0 && target.isAlive()) {
                            turnPauseTicks = 6; // Brief turnaround telegraph before next blitz dash
                        } else {
                            finishMove(p2 ? 16 : 22);
                        }
                    }
                }
                case ACTION_SHOCKWAVE -> {
                    boss.getNavigation().stop();
                    if (timer < 8 && boss.level() instanceof ServerLevel sl) {
                        sl.sendParticles(p2 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                                boss.getX(), boss.getY() + 1.8D, boss.getZ(), 6, 1.5D, 1.0D, 1.5D, 0.05D);
                    }
                    // roar (2.0s = 40t): head lifts at 0.40s (tick 8)!
                    if (!hitDone && timer == 8) {
                        hitDone = true;
                        boss.startSacredShockwave();
                    }
                    if (timer >= 40) finishMove(p2 ? 16 : 22);
                }
                case ACTION_CAST -> {
                    boss.getNavigation().stop();
                    if (timer >= 9) boss.setAttackFacingLocked(true);
                    // Telegraph Celestial Pillars at cast start (tick 1) so they erupt right on head-snap (tick 14)!
                    if (timer == 1 && castKind == 6) {
                        boss.startCelestialPillars(target, 14);
                    }
                    // cast (1.1s = 22t): head snaps down at 0.70s (tick 14)!
                    if (!hitDone && timer == 14) {
                        hitDone = true;
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 2.4D, boss.getZ(), 20, 1.0D, 0.6D, 1.0D, 0.09D);
                        }
                        if (castKind == 0) {
                            boss.fireHolyOrbs(target, p2 ? 3 : 2);
                        } else if (castKind == 1 && boss.level() instanceof ServerLevel sl) {
                            boss.spawnSacredLightning(sl, target.position(), p2 ? 24.0F : 20.0F);
                        } else if (castKind == 2) {
                            boss.activateSanctuaryField();
                        } else if (castKind == 3) {
                            boss.startSanctuaryJudgment();
                        } else if (castKind == 4) {
                            boss.fireRadiantStarburst(target);
                        } else if (castKind == 6 && boss.level() instanceof ServerLevel sl) {
                            boss.eruptCelestialPillars(sl);
                        }
                    }
                    if (timer >= 22) finishMove(p2 ? 14 : 20);
                }
                default -> finishMove(16);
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
            hitTargetsThisDash.clear();
            boss.getNavigation().stop();
            if (action == ACTION_CHARGE || action == ACTION_MULTI_CHARGE) {
                boss.faceDirection(chargeDir);
            }
            boss.setActionState(action);
        }

        private void finishMove(int nextCd) {
            activeMove = ACTION_NONE;
            timer = 0;
            hitDone = false;
            turnPauseTicks = 0;
            hitTargetsThisDash.clear();
            cooldown = nextCd;
            boss.setActionState(ACTION_NONE);
        }
    }
}
