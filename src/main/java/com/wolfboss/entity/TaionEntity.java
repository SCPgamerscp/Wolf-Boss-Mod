package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * 大妖怪タイオン (Daiyokai Taion - Double-Headed Lion/Tiger Chimera Boss):
 * - Max HP 1000, Armor 30, Toughness 18, Single-Hit Cap 60, Attack ~28
 * - 5 Phases triggered whenever HP drops below 200:
 *     Phase 2: 20s regen at +100 HP/sec (5.0/tick), Crimson glow
 *     Phase 3: 30s regen at +100 HP/sec (5.0/tick), Thunder Blue glow
 *     Phase 4: 40s regen at +100 HP/sec (5.0/tick), Yokai Purple glow
 *     Phase 5: 50s regen at +100 HP/sec (5.0/tick), White Flame glow
 *   Still takes damage normally during regen; attack damage & frequency stay constant.
 * - Full Moveset: Claw L/R, Lion Bite (Scorching + Yokai Poison), Tiger Bite (Lightning + Bleeding + Yokai Poison),
 *   Pounce Combo (leap + 5-burst Power 12 explosion + claw), Fierce Dash + Shockwave, Scorching Breath, Roar (5-burst explosion + summon up to 4 TaionMinionEntity).
 * - Inflicts 大妖怪の毒 (15 magic dmg/sec for 8-12s), Bleeding, and 5-burst Power-12 non-griefing explosions.
 * - Drops 4 Shulker Boxes packed full (27 slots each) with 大妖怪の秘薬.
 */
public class TaionEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_CLAW_RIGHT = 1;
    public static final int ACTION_CLAW_LEFT = 2;
    public static final int ACTION_BITE_LION = 3;
    public static final int ACTION_BITE_TIGER = 4;
    public static final int ACTION_POUNCE = 5;
    public static final int ACTION_DASH = 6;
    public static final int ACTION_BREATH = 7;
    public static final int ACTION_ROAR = 8;
    public static final int ACTION_FIREBALL_BARRAGE = 9;

    private static final int MAX_MINIONS = 4;
    private static final float SINGLE_HIT_CAP = 60.0F;
    private static final float PHASE_TRIGGER_HP = 200.0F;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(TaionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(TaionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_TICKS =
            SynchedEntityData.defineId(TaionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(TaionEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.chimera_beast.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.chimera_beast.walk");
    private static final RawAnimation ANIM_RUN = RawAnimation.begin().thenLoop("animation.chimera_beast.run");
    private static final RawAnimation ANIM_CLAW_R = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_claw_right");
    private static final RawAnimation ANIM_CLAW_L = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_claw_left");
    private static final RawAnimation ANIM_BITE_LION = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_bite_lion");
    private static final RawAnimation ANIM_BITE_TIGER = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.attack_bite_tiger");
    private static final RawAnimation ANIM_POUNCE = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.pounce");
    private static final RawAnimation ANIM_ROAR = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.roar");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.chimera_beast.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.taion"),
            BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private int phaseRoarTicks = 0;
    private int summonCooldown = 260;
    private int lastClientAnimSeq = -1;

    // Touhou-style 20 bullets/sec (1/tick) Danmaku state
    private int danmakuTicks = 0;
    private int danmakuPattern = 0; // 0=Spiral, 1=Target Fan, 2=360 Ring
    private double danmakuAngle = 0.0D;
    private int danmakuCooldown = 30;

    // 5-Burst Power-12 Explosion queue (zero terrain destruction, zero fire!)
    private int pendingExplosions = 0;
    private int explosionInterval = 0;
    private Vec3 explosionAnchor = Vec3.ZERO;

    public TaionEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 320;
        this.setMaxUpStep(1.6F);
        this.setPersistenceRequired();
        this.bossEvent.setDarkenScreen(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ARMOR, 30.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 18.0D)
                .add(Attributes.ATTACK_DAMAGE, 28.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.95D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_REGEN_TICKS, 0);
        this.entityData.define(DATA_ANIM_SEQ, 0);
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, Math.max(1, Math.min(5, phase)));
    }

    public int getActionState() {
        return this.entityData.get(DATA_ACTION);
    }

    private boolean attackFacingLocked = false;

    public void setActionState(int state) {
        this.attackFacingLocked = false;
        this.entityData.set(DATA_ACTION, state);
        if (state != ACTION_NONE) {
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

    public int getPhaseRegenTicks() {
        return this.entityData.get(DATA_REGEN_TICKS);
    }

    public void setPhaseRegenTicks(int ticks) {
        this.entityData.set(DATA_REGEN_TICKS, Math.max(0, ticks));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new TaionCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, TaionMinionEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }


    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.LIGHTNING_BOLT) || source.is(DamageTypes.FALL)) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof TaionMinionEntity || attacker == this) {
            return false;
        }
        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL)) {
            if (amount > SINGLE_HIT_CAP) {
                amount = SINGLE_HIT_CAP;
            }
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive()) {
            checkPhaseTransition();
        }
        return damaged;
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
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof TaionMinionEntity) return true;
        return super.isAlliedTo(entity);
    }

    private void triggerFiveBurstExplosion(Vec3 center) {
        this.pendingExplosions = 5;
        this.explosionInterval = 0;
        this.explosionAnchor = center;
    }

    private void checkPhaseTransition() {
        int curPhase = this.getPhase();
        if (curPhase < 5 && this.getHealth() < PHASE_TRIGGER_HP && this.getPhaseRegenTicks() <= 0) {
            int nextPhase = curPhase + 1;
            this.setPhase(nextPhase);
            // Phase 2: 20s (400t), Phase 3: 30s (600t), Phase 4: 40s (800t), Phase 5: 50s (1000t)
            int regenDuration = (nextPhase * 10) * 20;
            this.setPhaseRegenTicks(regenDuration);
            this.setActionState(ACTION_ROAR);
            this.phaseRoarTicks = 60; // Exact 3.0s roar animation!
            this.getNavigation().stop();
            updateBossBarForPhase(nextPhase);

            this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.72F + (nextPhase - 2) * 0.06F);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 2.0D, this.getZ(), 50, 2.0D, 1.5D, 2.0D, 0.08D);

                String msgKey = "message.wolfboss.taion_phase" + nextPhase;
                ChatFormatting col = switch (nextPhase) {
                    case 2 -> ChatFormatting.RED;
                    case 3 -> ChatFormatting.AQUA;
                    case 4 -> ChatFormatting.LIGHT_PURPLE;
                    default -> ChatFormatting.WHITE;
                };
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 72.0D * 72.0D) {
                        sp.displayClientMessage(Component.translatable(msgKey).withStyle(col, ChatFormatting.BOLD), true);
                    }
                }
            }
        }
    }

    private void updateBossBarForPhase(int phase) {
        switch (phase) {
            case 2 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.taion.phase2"));
            }
            case 3 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.taion.phase3"));
            }
            case 4 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.taion.phase4"));
            }
            case 5 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.WHITE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.taion.phase5"));
            }
            default -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.taion"));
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
        if (act == ACTION_DASH || act == ACTION_POUNCE) return;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4D) return;
        boolean breath = act == ACTION_BREATH || act == ACTION_FIREBALL_BARRAGE;
        float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float nextYaw = Mth.approachDegrees(this.getYRot(), desiredYaw, breath ? 6.0F : 28.0F);
        this.setYRot(nextYaw);
        this.yBodyRot = nextYaw;
        this.setYHeadRot(nextYaw);
        if (!breath) {
            this.getLookControl().setLookAt(target, 45.0F, 45.0F);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.faceCurrentTarget();

        if (this.isAlive()) {
            checkPhaseTransition();
        }

        if (this.phaseRoarTicks > 0 && this.isAlive()) {
            this.phaseRoarTicks--;
            this.getNavigation().stop();
            // Tick 17 of 60-tick roar (phaseRoarTicks == 43): exact 0.85s wide-open jaw roar peak!
            if (this.phaseRoarTicks == 43) {
                this.playSound(SoundEvents.WARDEN_ROAR, 2.8F, 0.78F);
                this.dealAreaHit(this.position(), 10.5D, 28.0F, true, true);
                this.triggerFiveBurstExplosion(this.position());
                if (this.level() instanceof ServerLevel sl) {
                    WolfBossNetwork.sendShakeNearby(sl, this.position(), 56.0D, 2.6F, 26);
                    sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 2.0D, this.getZ(), 90, 2.8D, 2.0D, 2.8D, 0.12D);
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 2.2D, this.getZ(), 60, 2.5D, 1.8D, 2.5D, 0.10D);
                    this.summonMinions(sl, 2);
                }
            }
            if (this.phaseRoarTicks == 0 && this.getActionState() == ACTION_ROAR) {
                this.setActionState(ACTION_NONE);
            }
        }

        // 5-Burst Power-12 non-griefing explosion sequence (every 2 ticks: 21,23,25,27,29t -> finishes inside pounce/roar anim!)
        if (this.pendingExplosions > 0 && this.level() instanceof ServerLevel sl) {
            if (this.explosionInterval <= 0) {
                this.pendingExplosions--;
                this.explosionInterval = 1;
                double ang = (5 - this.pendingExplosions) * (Math.PI * 2.0D / 5.0D);
                double rad = (this.pendingExplosions == 4) ? 0.0D : 4.2D;
                double ex = this.explosionAnchor.x + Math.cos(ang) * rad;
                double ey = this.explosionAnchor.y + 0.8D;
                double ez = this.explosionAnchor.z + Math.sin(ang) * rad;
                // Power 12, fire=false, ExplosionInteraction.NONE (zero terrain destruction!)
                sl.explode(this, ex, ey, ez, 12.0F, false, Level.ExplosionInteraction.NONE);
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, ex, ey, ez, 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.FLAME, ex, ey, ez, 32, 2.2D, 1.5D, 2.2D, 0.12D);
                WolfBossNetwork.sendShakeNearby(sl, new Vec3(ex, ey, ez), 44.0D, 2.0F, 12);
            } else {
                this.explosionInterval--;
            }
        }

        // Touhou-style 20 bullets/sec Danmaku (1 bullet every tick!)
        // Active during Phase 2-5 regeneration OR during 10s (200-tick) Danmaku spell (paused while stunned)!
        boolean phaseDanmaku = this.getPhaseRegenTicks() > 0 && this.getPhase() >= 2;
        if (this.isAlive() && !this.hasEffect(WolfBossMod.STUN.get()) && (phaseDanmaku || this.danmakuTicks > 0)) {
            if (this.danmakuTicks > 0) this.danmakuTicks--;
            if (this.tickCount % 100 == 0) {
                this.danmakuPattern = this.random.nextInt(3);
            }
            if (this.level() instanceof ServerLevel sl) {
                this.fireDanmakuTick(sl);
            }
        } else if (this.isAlive() && this.getTarget() != null) {
            if (this.danmakuCooldown > 0) {
                this.danmakuCooldown--;
            } else {
                // Automatically launch a 10-second (200-tick) 20-bullets/sec Danmaku barrage alongside normal attacks!
                this.startDanmakuBarrage(200);
                this.danmakuCooldown = 260;
            }
        }

        // Phase regen: +100 HP/sec = +5.0F/tick (still takes damage normally!)
        int regen = this.getPhaseRegenTicks();
        if (regen > 0 && this.isAlive()) {
            this.setPhaseRegenTicks(regen - 1);
            this.heal(5.0F);
            if (this.tickCount % 3 == 0 && this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 1.8D, this.getZ(), 8, 1.8D, 1.3D, 1.8D, 0.05D);
                sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 3.4D, this.getZ(), 2, 1.1D, 0.5D, 1.1D, 0.02D);
            }
        }

        // Periodic Taion Minion summoning (max 4 simultaneous)
        if (this.getTarget() != null && this.isAlive()) {
            if (this.summonCooldown > 0) {
                this.summonCooldown--;
            } else {
                this.summonCooldown = 360;
                if (this.level() instanceof ServerLevel sl) {
                    this.summonMinions(sl, 1);
                }
            }
        }
    }

    public void startDanmakuBarrage(int durationTicks) {
        this.danmakuTicks = Math.max(this.danmakuTicks, durationTicks);
        this.danmakuPattern = this.random.nextInt(3);
        this.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0F, 1.3F);
    }

    private void fireDanmakuTick(ServerLevel sl) {
        // 1 bullet every single tick = 20 bullets/sec!
        Vec3 origin = this.position().add(0, 2.3D, 0);
        Vec3 dir;
        if (this.danmakuPattern == 0) {
            // Pattern 1: Rotating Spiral / Vortex (alternating dual-arm spiral)
            this.danmakuAngle += 0.42D;
            double a = this.danmakuAngle + ((this.tickCount & 1) == 0 ? 0.0D : Math.PI);
            double pitch = Math.sin(this.tickCount * 0.15D) * 0.08D;
            dir = new Vec3(Math.cos(a), pitch, Math.sin(a));
        } else if (this.danmakuPattern == 1 && this.getTarget() != null && this.getTarget().isAlive()) {
            // Pattern 2: Sweeping Fan aimed at Target
            Vec3 toTarget = this.getTarget().position().add(0, this.getTarget().getBbHeight() * 0.5D, 0).subtract(origin);
            double baseYaw = Math.atan2(toTarget.z, toTarget.x);
            int fanIdx = (this.tickCount % 7) - 3; // -3 .. +3
            double spread = fanIdx * 0.16D + Math.sin(this.tickCount * 0.25D) * 0.08D;
            double horiz = Math.max(1.0D, Math.hypot(toTarget.x, toTarget.z));
            double dy = Mth.clamp(toTarget.y / horiz, -0.35D, 0.35D);
            dir = new Vec3(Math.cos(baseYaw + spread), dy, Math.sin(baseYaw + spread));
        } else {
            // Pattern 3: 360-degree Rapid Ring Barrage
            int step = this.tickCount % 20;
            double ringOffset = ((this.tickCount / 20) % 2 == 0) ? 0.0D : (Math.PI / 20.0D);
            double a = (step / 20.0D) * Math.PI * 2.0D + ringOffset;
            dir = new Vec3(Math.cos(a), -0.03D, Math.sin(a));
        }

        float dmg = 18.0F + this.random.nextFloat() * 6.0F; // 18 to 24 damage!
        int color = (this.tickCount % 2 == 0) ? (this.getPhase() - 1) : ((this.tickCount / 2) % 5);
        Vec3 spawnPos = origin.add(dir.normalize().scale(2.0D));
        sl.addFreshEntity(YokaiDanmakuEntity.create(sl, this, spawnPos, dir, dmg, color));

        if (this.tickCount % 6 == 0) {
            this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.55F, 1.15F + this.random.nextFloat() * 0.35F);
        }
    }

    public void summonMinions(ServerLevel sl, int count) {
        List<TaionMinionEntity> existing = sl.getEntitiesOfClass(
                TaionMinionEntity.class, this.getBoundingBox().inflate(60.0D),
                m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
        int toSpawn = Math.min(count, MAX_MINIONS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double a = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(a) * 5.0D;
            double sz = this.getZ() + Math.sin(a) * 5.0D;
            TaionMinionEntity minion = WolfBossMod.TAION_MINION.get().create(sl);
            if (minion != null) {
                minion.moveTo(sx, this.getY() + 0.4D, sz, this.getYRot(), 0.0F);
                minion.setBossUuid(this.getUUID());
                if (this.getTarget() != null) {
                    minion.setTarget(this.getTarget());
                }
                sl.addFreshEntity(minion);
                sl.sendParticles(ParticleTypes.FLAME, sx, this.getY() + 1.0D, sz, 22, 0.6D, 0.7D, 0.6D, 0.06D);
            }
        }
    }

    public void strikeVisualLightning(ServerLevel sl, Vec3 pos, float damage) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(pos);
            bolt.setVisualOnly(true);
            sl.addFreshEntity(bolt);
        }
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 1.0D, pos.z, 24, 1.0D, 1.4D, 1.0D, 0.09D);
        dealAreaHit(pos, 3.8D, damage, true, true);
    }

    public void castScorchingBreath(ServerLevel sl) {
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        for (int h = 0; h < 2; h++) {
            double lat = h == 0 ? -0.95D : 0.95D;
            Vec3 headPos = this.position().add(right.scale(lat)).add(0, 2.2D, 0).add(forward.scale(2.5D));
            for (int step = 1; step <= 11; step++) {
                Vec3 p = headPos.add(forward.scale(step * 0.95D))
                        .add(right.scale((this.random.nextDouble() - 0.5D) * step * 0.35D));
                sl.sendParticles(h == 0 ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK,
                        p.x, p.y - step * 0.08D, p.z, 2, 0.25D, 0.25D, 0.25D, 0.04D);
            }
        }
        AABB coneBox = this.getBoundingBox().inflate(11.5D, 4.0D, 11.5D);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, coneBox, e ->
                e != this && !(e instanceof TaionMinionEntity) && e.isAlive());
        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(this.position());
            double dist = toTarget.horizontalDistance();
            if (dist > 11.5D) continue;
            boolean pointBlank = dist <= 3.0D;
            Vec3 horiz = new Vec3(toTarget.x, 0, toTarget.z);
            boolean inCone = pointBlank || (horiz.lengthSqr() > 1.0e-4D && horiz.normalize().dot(forward) >= 0.40D);
            if (inCone) {
                if (target.hurt(this.damageSources().mobAttack(this), 28.0F)) {
                    applyYokaiPoison(target);
                    target.setSecondsOnFire(3);
                }
            }
        }
    }

    public void fireYokaiFireball(ServerLevel sl, LivingEntity target, int shotIndex) {
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        // Alternate launching from Lion (left) and Tiger (right) heads!
        double lat = (shotIndex % 2 == 0) ? -0.95D : 0.95D;
        Vec3 origin = this.position().add(right.scale(lat)).add(0, 2.3D, 0).add(forward.scale(2.4D));
        Vec3 aimDir;
        if (target != null && target.isAlive()) {
            Vec3 aimPoint = target.position().add(0, target.getBbHeight() * 0.45D, 0);
            aimDir = aimPoint.subtract(origin);
            if (aimDir.lengthSqr() < 1.0e-4D) aimDir = forward;
            else aimDir = aimDir.normalize();
            double spread = ((shotIndex % 3) - 1) * 0.06D;
            double cos = Math.cos(spread), sin = Math.sin(spread);
            aimDir = new Vec3(aimDir.x * cos - aimDir.z * sin, aimDir.y, aimDir.x * sin + aimDir.z * cos);
        } else {
            aimDir = forward;
        }
        sl.addFreshEntity(YokaiFireballEntity.create(sl, this, origin, aimDir, 28.0F));
        sl.sendParticles(ParticleTypes.FLAME, origin.x, origin.y, origin.z, 18, 0.4D, 0.4D, 0.4D, 0.08D);
        this.playSound(SoundEvents.BLAZE_SHOOT, 2.2F, 0.72F + (shotIndex * 0.04F));
        this.playSound(SoundEvents.GHAST_SHOOT, 1.5F, 0.85F);
    }

    private void applyYokaiPoison(LivingEntity target) {
        // 8 to 12 seconds (160 to 240 ticks) of 大妖怪の毒 (15 magic damage/sec)
        int dur = 160 + this.random.nextInt(81);
        target.addEffect(new MobEffectInstance(WolfBossMod.YOKAI_POISON.get(), dur, 0, false, true, true));
    }

    public int dealAreaHit(Vec3 center, double radius, float damage, boolean applyPoison, boolean applyBleed) {
        return dealAreaHit(center, radius, damage, applyPoison, applyBleed, null);
    }

    public int dealAreaHit(Vec3 center, double radius, float damage, boolean applyPoison, boolean applyBleed,
                           @Nullable Set<UUID> alreadyHit) {
        AABB box = new AABB(
                center.x - radius, center.y - 2.0D, center.z - radius,
                center.x + radius, center.y + 5.0D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e != this && !(e instanceof TaionMinionEntity) && e.isAlive()
                        && (alreadyHit == null || !alreadyHit.contains(e.getUUID()))
                        && e.distanceToSqr(center) <= radius * radius);
        int hitCount = 0;
        for (LivingEntity target : targets) {
            if (target.hurt(this.damageSources().mobAttack(this), damage)) {
                hitCount++;
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                if (applyPoison) applyYokaiPoison(target);
                if (applyBleed) {
                    target.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 140, 1, false, true, true));
                }
            }
        }
        return hitCount;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            // Auto-despawn all Taion minions
            List<TaionMinionEntity> minions = sl.getEntitiesOfClass(
                    TaionMinionEntity.class, this.getBoundingBox().inflate(80.0D),
                    m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
            for (TaionMinionEntity m : minions) {
                sl.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + 1.0D, m.getZ(), 16, 0.5D, 0.6D, 0.5D, 0.05D);
                m.discard();
            }
            // Drop 4 Shulker Boxes completely packed (all 27 slots!) with 大妖怪の秘薬!
            for (int i = 0; i < 4; i++) {
                this.spawnAtLocation(createFullElixirShulkerBox(i + 1));
            }
        }
    }

    private ItemStack createFullElixirShulkerBox(int idx) {
        ItemStack shulker = new ItemStack(Items.RED_SHULKER_BOX);
        shulker.setHoverName(Component.translatable("item.wolfboss.yokai_elixir_box")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        CompoundTag blockEntityTag = new CompoundTag();
        ListTag items = new ListTag();
        for (int slot = 0; slot < 27; slot++) {
            CompoundTag slotTag = new CompoundTag();
            slotTag.putByte("Slot", (byte) slot);
            new ItemStack(WolfBossMod.YOKAI_ELIXIR.get(), 1).save(slotTag);
            items.add(slotTag);
        }
        blockEntityTag.put("Items", items);
        blockEntityTag.putString("id", "minecraft:shulker_box");
        shulker.addTagElement("BlockEntityTag", blockEntityTag);
        return shulker;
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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", this.getPhase());
        tag.putInt("PhaseRegenTicks", this.getPhaseRegenTicks());
        tag.putInt("SummonCooldown", this.summonCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int p = Math.max(1, Math.min(5, tag.getInt("Phase")));
        this.setPhase(p);
        this.setPhaseRegenTicks(tag.getInt("PhaseRegenTicks"));
        this.summonCooldown = tag.getInt("SummonCooldown");
        updateBossBarForPhase(p);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDER_DRAGON_GROWL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_DEATH;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<TaionEntity> state) {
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
            case ACTION_CLAW_RIGHT -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_CLAW_R);
            }
            case ACTION_CLAW_LEFT -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_CLAW_L);
            }
            case ACTION_BITE_LION -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_BITE_LION);
            }
            case ACTION_BITE_TIGER -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_BITE_TIGER);
            }
            case ACTION_POUNCE -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_POUNCE);
            }
            case ACTION_BREATH, ACTION_ROAR, ACTION_FIREBALL_BARRAGE -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ANIM_ROAR);
            }
            case ACTION_DASH -> {
                state.getController().setAnimationSpeed(1.65D);
                return state.setAndContinue(ANIM_RUN);
            }
            default -> {
                state.getController().setAnimationSpeed(1.0D);
                if (state.isMoving()) {
                    return state.setAndContinue(this.getTarget() != null ? ANIM_RUN : ANIM_WALK);
                }
                return state.setAndContinue(ANIM_IDLE);
            }
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== COMBAT AI GOAL (Constant Power & Frequency Across All 5 Phases) ====================
    static class TaionCombatGoal extends Goal {
        private final TaionEntity boss;
        private int activeMove = ACTION_NONE;
        private int timer = 0;
        private int cooldown = 18;
        private boolean hitDone = false;
        private boolean comboFollowup = false;
        private Vec3 dashDir = Vec3.ZERO;
        private final Set<UUID> hitTargetsThisDash = new HashSet<>();

        TaionCombatGoal(TaionEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = boss.getTarget();
            return target != null && target.isAlive()
                    && boss.phaseRoarTicks <= 0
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
            comboFollowup = false;
            hitTargetsThisDash.clear();
            boss.setAttackFacingLocked(false);
            if (boss.phaseRoarTicks <= 0) {
                boss.setActionState(ACTION_NONE);
            }
        }

        private void startMove(int move) {
            activeMove = move;
            timer = 0;
            hitDone = false;
            hitTargetsThisDash.clear();
            boss.getNavigation().stop();
            if (move == ACTION_DASH || move == ACTION_POUNCE) {
                boss.faceDirection(dashDir);
            }
            boss.setActionState(move);
        }

        private void finishMove(int cd) {
            activeMove = ACTION_NONE;
            timer = 0;
            hitDone = false;
            comboFollowup = false;
            hitTargetsThisDash.clear();
            cooldown = cd;
            boss.setActionState(ACTION_NONE);
        }

        private void aimDash(LivingEntity target) {
            Vec3 d = target.position().subtract(boss.position());
            Vec3 horiz = new Vec3(d.x, 0, d.z);
            dashDir = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive() || boss.phaseRoarTicks > 0 || boss.hasEffect(WolfBossMod.STUN.get())) {
                if (boss.phaseRoarTicks <= 0) finishMove(16);
                return;
            }
            double dist = boss.distanceTo(target);

            if (activeMove == ACTION_NONE) {
                if (dist > 4.6D) {
                    boss.getNavigation().moveTo(target, 1.25D);
                } else {
                    boss.getNavigation().stop();
                }
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                float roll = boss.getRandom().nextFloat();
                if (dist <= 6.2D && roll < 0.22F) {
                    startMove(ACTION_CLAW_RIGHT);
                } else if (dist <= 6.2D && roll < 0.42F) {
                    startMove(ACTION_CLAW_LEFT);
                } else if (dist <= 6.4D && roll < 0.56F) {
                    startMove(ACTION_BITE_LION);
                } else if (dist <= 6.4D && roll < 0.70F) {
                    startMove(ACTION_BITE_TIGER);
                } else if (dist <= 11.5D && roll < 0.77F) {
                    startMove(ACTION_BREATH);
                } else if (dist >= 4.5D && roll < 0.87F) {
                    startMove(ACTION_FIREBALL_BARRAGE);
                } else if (dist >= 5.5D && roll < 0.92F) {
                    aimDash(target);
                    startMove(ACTION_POUNCE);
                } else if (dist >= 6.0D && roll < 0.96F) {
                    aimDash(target);
                    startMove(ACTION_DASH);
                } else {
                    startMove(ACTION_ROAR);
                }
                return;
            }

            boss.getNavigation().stop();
            timer++;
            switch (activeMove) {
                case ACTION_CLAW_RIGHT, ACTION_CLAW_LEFT -> {
                    if (timer == 1 && dist > 3.6D && dist <= 7.5D) {
                        aimDash(target);
                        boss.setDeltaMovement(dashDir.x * 0.40D, boss.getDeltaMovement().y, dashDir.z * 0.40D);
                    }
                    if (timer >= 8) boss.setAttackFacingLocked(true);
                    // attack_claw_right/left (1.25s = 25t): paw swings down at 0.70s (tick 14)!
                    if (!hitDone && timer == 14) {
                        hitDone = true;
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(3.4D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaHit(hitPos, 5.0D, 28.0F, true, true);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.68F);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.8F, 0.85F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, hitPos.x, boss.getY() + 1.8D, hitPos.z, 8, 1.3D, 0.45D, 1.3D, 0.0D);
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 1.7D, hitPos.z, 22, 1.4D, 0.7D, 1.4D, 0.16D);
                            sl.sendParticles(ParticleTypes.FLAME, hitPos.x, boss.getY() + 1.6D, hitPos.z, 14, 1.1D, 0.5D, 1.1D, 0.06D);
                            WolfBossNetwork.sendShakeNearby(sl, hitPos, 24.0D, 0.9F, 6);
                        }
                    }
                    if (timer >= 25) finishMove(14);
                }
                case ACTION_BITE_LION -> {
                    if (timer == 1 && dist > 3.6D && dist <= 7.5D) {
                        aimDash(target);
                        boss.setDeltaMovement(dashDir.x * 0.38D, boss.getDeltaMovement().y, dashDir.z * 0.38D);
                    }
                    if (timer >= 6) boss.setAttackFacingLocked(true);
                    // attack_bite_lion (1.1s = 22t): jaw snaps shut at 0.50s (tick 10)!
                    if (!hitDone && timer == 10) {
                        hitDone = true;
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(3.5D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaHit(hitPos, 4.8D, 30.0F, true, false);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.3F, 0.72F);
                        boss.playSound(SoundEvents.GENERIC_EXPLODE, 1.0F, 1.35F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.FLAME, hitPos.x, boss.getY() + 1.8D, hitPos.z, 34, 1.2D, 0.8D, 1.2D, 0.10D);
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 1.8D, hitPos.z, 20, 1.1D, 0.7D, 1.1D, 0.15D);
                            WolfBossNetwork.sendShakeNearby(sl, hitPos, 24.0D, 1.0F, 7);
                        }
                    }
                    if (timer >= 22) finishMove(14);
                }
                case ACTION_BITE_TIGER -> {
                    if (timer == 1 && dist > 3.6D && dist <= 7.5D) {
                        aimDash(target);
                        boss.setDeltaMovement(dashDir.x * 0.38D, boss.getDeltaMovement().y, dashDir.z * 0.38D);
                    }
                    if (timer >= 6) boss.setAttackFacingLocked(true);
                    // attack_bite_tiger (1.1s = 22t): jaw snaps shut at 0.50s (tick 10)!
                    if (!hitDone && timer == 10) {
                        hitDone = true;
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(3.5D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.3F, 0.92F);
                        boss.playSound(SoundEvents.TRIDENT_THUNDER, 1.5F, 1.15F);
                        if (boss.level() instanceof ServerLevel sl) {
                            boss.strikeVisualLightning(sl, hitPos, 30.0F);
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 1.8D, hitPos.z, 22, 1.2D, 0.7D, 1.2D, 0.16D);
                            WolfBossNetwork.sendShakeNearby(sl, hitPos, 26.0D, 1.1F, 8);
                        }
                    }
                    if (timer >= 22) finishMove(14);
                }
                case ACTION_POUNCE -> {
                    // pounce (1.6s = 32t): crouch 0..10t, leap at tick 10 (vy=0.38 -> 11t air -> lands right at tick 21 = 1.05s!)
                    if (timer < 10) {
                        aimDash(target);
                        boss.faceDirection(dashDir);
                    } else if (timer == 10) {
                        aimDash(target);
                        boss.faceDirection(dashDir);
                        boss.playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 0.85F);
                        double hSpd = Mth.clamp(dist * 0.10D, 0.45D, 1.30D);
                        boss.setDeltaMovement(dashDir.x * hSpd, 0.38D, dashDir.z * hSpd);
                    }
                    if (!hitDone && ((timer >= 16 && boss.onGround()) || timer >= 22)) {
                        hitDone = true;
                        boss.playSound(SoundEvents.GENERIC_EXPLODE, 2.2F, 0.72F);
                        boss.playSound(SoundEvents.RAVAGER_STUNNED, 1.8F, 0.75F);
                        boss.dealAreaHit(boss.position(), 6.8D, 30.0F, true, true);
                        boss.triggerFiveBurstExplosion(boss.position());
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.getX(), boss.getY() + 0.6D, boss.getZ(), 1, 0, 0, 0, 0);
                            for (int i = 0; i < 24; i++) {
                                double a = (i / 24.0D) * Math.PI * 2.0D;
                                sl.sendParticles(ParticleTypes.FLAME, boss.getX() + Math.cos(a) * 4.5D, boss.getY() + 0.3D, boss.getZ() + Math.sin(a) * 4.5D, 2, 0.2D, 0.15D, 0.2D, 0.06D);
                            }
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 40.0D, 2.2F, 14);
                        }
                        comboFollowup = true;
                    }
                    if (hitDone && timer >= 32) {
                        if (comboFollowup && target.isAlive() && boss.distanceTo(target) <= 7.2D) {
                            comboFollowup = false;
                            startMove(boss.getRandom().nextBoolean() ? ACTION_CLAW_RIGHT : ACTION_CLAW_LEFT);
                        } else {
                            finishMove(20);
                        }
                    }
                }
                case ACTION_DASH -> {
                    boss.faceDirection(dashDir);
                    boss.setDeltaMovement(dashDir.x * 1.35D, boss.getDeltaMovement().y, dashDir.z * 1.35D);
                    if (timer % 2 == 0 && boss.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 0.8D, boss.getZ(), 8, 0.8D, 0.4D, 0.8D, 0.05D);
                    }
                    if (timer >= 2 && timer <= 17) {
                        Vec3 hitCenter = boss.position().add(dashDir.scale(2.0D));
                        int hits = boss.dealAreaHit(hitCenter, 4.2D, 26.0F, true, true, hitTargetsThisDash);
                        if (hits > 0) {
                            boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.0F, 0.85F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.FLAME, hitCenter.x, boss.getY() + 1.5D, hitCenter.z, 20, 1.0D, 0.6D, 1.0D, 0.10D);
                                WolfBossNetwork.sendShakeNearby(sl, hitCenter, 24.0D, 1.1F, 8);
                            }
                        }
                    }
                    if (!hitDone && timer == 16) {
                        hitDone = true;
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.65F);
                        if (boss.level() instanceof ServerLevel sl) {
                            WolfShockwaveEntity wave = WolfShockwaveEntity.create(sl, boss, dashDir, 28.0F, true);
                            sl.addFreshEntity(wave);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 26.0D, 1.1F, 8);
                        }
                    }
                    if (timer >= 18) {
                        finishMove(18);
                    }
                }
                case ACTION_BREATH -> {
                    // roar animation (3.0s = 60t): jaw opens wide 0.85s-2.30s (ticks 17..46)!
                    if (timer == 1) boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 2.2F, 0.75F);
                    if (timer >= 17 && timer <= 46 && (timer - 17) % 5 == 0 && boss.level() instanceof ServerLevel sl) {
                        boss.castScorchingBreath(sl);
                        boss.playSound(SoundEvents.BLAZE_SHOOT, 1.6F, 0.75F);
                    }
                    if (timer >= 60) finishMove(20);
                }
                case ACTION_FIREBALL_BARRAGE -> {
                    // 7-shot Power-12 non-griefing fireball barrage synced to roar open-jaw window (ticks 17..41)!
                    if (timer == 1) boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 2.4F, 0.85F);
                    if (timer < 17 && timer % 2 == 0 && boss.level() instanceof ServerLevel sl) {
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(2.2D);
                        sl.sendParticles(ParticleTypes.FLAME, boss.getX() + fwd.x, boss.getY() + 2.3D, boss.getZ() + fwd.z, 10, 0.8D, 0.4D, 0.8D, 0.05D);
                    }
                    if (timer >= 17 && timer <= 41 && (timer - 17) % 4 == 0 && boss.level() instanceof ServerLevel sl) {
                        int shotIdx = (timer - 17) / 4; // 0..6 = 7 consecutive shots!
                        boss.fireYokaiFireball(sl, target, shotIdx);
                    }
                    if (timer >= 60) finishMove(22);
                }
                case ACTION_ROAR -> {
                    // roar animation (3.0s = 60t): jaw throws wide open at 0.85s (tick 17)!
                    if (!hitDone && timer == 17) {
                        hitDone = true;
                        boss.playSound(SoundEvents.WARDEN_ROAR, 2.8F, 0.72F);
                        boss.dealAreaHit(boss.position(), 10.5D, 28.0F, true, true);
                        boss.triggerFiveBurstExplosion(boss.position());
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.getX(), boss.getY() + 1.5D, boss.getZ(), 1, 0, 0, 0, 0);
                            for (int i = 0; i < 4; i++) {
                                double a = (i / 4.0D) * Math.PI * 2.0D;
                                boss.strikeVisualLightning(sl, boss.position().add(Math.cos(a) * 6.0D, 0, Math.sin(a) * 6.0D), 24.0F);
                            }
                            boss.summonMinions(sl, 2);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 44.0D, 2.4F, 18);
                        }
                    }
                    if (timer >= 60) finishMove(24);
                }
                default -> finishMove(18);
            }
        }
    }
}
