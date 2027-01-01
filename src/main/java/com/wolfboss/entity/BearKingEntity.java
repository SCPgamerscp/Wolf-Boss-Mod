package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.effect.StunEffect;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 森の豊王 (Forest Harvest King — 6th Boss, v7.0.0):
 * - ~7 blocks tall (render scale 1.75F, hitbox 5.2 x 6.8)
 * - HP 1000, Armor 60, Toughness 30, Attack 32, Knockback Resistance 100%, Permanent Resistance II
 * - Post-mitigation single-hit HP loss cap: 60.0F
 * - 7 Phases (HP < 200 triggers regen: 30s/+200/s -> +20s/+20/s per phase up to 130s/+300/s)
 * - Susceptible to all debuffs (Slowness, Stun, Wither, etc.)
 * - Lethal Bleeding (15 * level magic dmg/sec) on ALL attacks (Lv.1 -> Lv.3 by phase, Lv.5 for 30s on Rage Ultimate)
 * - Drops 5 Shulker Boxes completely packed (27 x 64) with 森の豊王の至高ケーキ
 */
public class BearKingEntity extends Monster implements GeoEntity {
    public static final float SINGLE_HIT_CAP = 60.0F;
    public static final float PHASE_TRIGGER_HP = 200.0F;
    public static final int MAX_PHASES = 7;
    public static final int MAX_MINIONS = 4;

    public static final int ACTION_NONE = 0;
    public static final int ACTION_SLAP = 1;
    public static final int ACTION_CLAW_COMBO = 2;
    public static final int ACTION_SLAM = 3;
    public static final int ACTION_GRAB_SLAM = 4;
    public static final int ACTION_CHARGE = 5;
    public static final int ACTION_BOULDER_THROW = 6;
    public static final int ACTION_ROAR = 7;
    public static final int ACTION_RAGE_SLASH = 8;
    public static final int ACTION_RAGE_FRENZY = 9;

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.higuma_boss.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("animation.higuma_boss.walk");
    private static final RawAnimation SWIPE_ANIM = RawAnimation.begin().thenPlay("animation.higuma_boss.attack_swipe");
    private static final RawAnimation SLAM_ANIM = RawAnimation.begin().thenPlay("animation.higuma_boss.attack_slam");
    private static final RawAnimation ROAR_ANIM = RawAnimation.begin().thenPlay("animation.higuma_boss.roar");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("animation.higuma_boss.death");

    // 7-Phase Glow & Aura RGB Colors:
    // 1: Deep Green, 2: Amber Gold, 3: Orange Flame, 4: Blood Crimson, 5: Thunder Blue, 6: Yokai Purple, 7: Silver White
    private static final float[][] PHASE_RGB = {
            {0.12F, 0.62F, 0.27F}, // Phase 1: #1E9E45
            {0.96F, 0.65F, 0.14F}, // Phase 2: #F5A623
            {1.00F, 0.33F, 0.00F}, // Phase 3: #FF5500
            {0.85F, 0.02F, 0.16F}, // Phase 4: #D90429
            {0.16F, 0.71F, 0.96F}, // Phase 5: #29B6F6
            {0.66F, 0.20F, 1.00F}, // Phase 6: #A832FF
            {0.91F, 0.96F, 1.00F}  // Phase 7: #E8F4FF
    };

    private static final DustParticleOptions BLOOD_SLASH_DUST =
            new DustParticleOptions(new Vector3f(0.85F, 0.04F, 0.08F), 1.8F);

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(BearKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(BearKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_TICKS =
            SynchedEntityData.defineId(BearKingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RAGING =
            SynchedEntityData.defineId(BearKingEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(BearKingEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.bear_king"),
            BossEvent.BossBarColor.GREEN,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private int phaseRoarTicks = 0;
    private int summonCooldown = 140;
    private boolean attackFacingLocked = false;
    private UUID grabbedTargetUuid = null;
    private int lastClientAnimSeq = -1;

    public BearKingEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 2000;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ARMOR, 60.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 30.0D)
                .add(Attributes.ATTACK_DAMAGE, 32.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_REGEN_TICKS, 0);
        this.entityData.define(DATA_RAGING, false);
        this.entityData.define(DATA_ANIM_SEQ, 0);
    }

    public int getPhase() {
        return Mth.clamp(this.entityData.get(DATA_PHASE), 1, MAX_PHASES);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, Mth.clamp(phase, 1, MAX_PHASES));
    }

    public float[] getPhaseRgb() {
        return PHASE_RGB[getPhase() - 1];
    }

    public int getActionState() {
        return this.entityData.get(DATA_ACTION);
    }

    public void setActionState(int state) {
        this.attackFacingLocked = false;
        this.entityData.set(DATA_ACTION, state);
        if (state != ACTION_NONE) {
            bumpAnimSeq();
        }
    }

    public int getAnimSeq() {
        return this.entityData.get(DATA_ANIM_SEQ);
    }

    public void bumpAnimSeq() {
        this.entityData.set(DATA_ANIM_SEQ, this.entityData.get(DATA_ANIM_SEQ) + 1);
    }

    public boolean isRaging() {
        return this.entityData.get(DATA_RAGING);
    }

    public void setRaging(boolean raging) {
        this.entityData.set(DATA_RAGING, raging);
    }

    public int getPhaseRegenTicks() {
        return this.entityData.get(DATA_REGEN_TICKS);
    }

    public void setPhaseRegenTicks(int ticks) {
        this.entityData.set(DATA_REGEN_TICKS, Math.max(0, ticks));
    }

    public void setAttackFacingLocked(boolean locked) {
        this.attackFacingLocked = locked;
    }

    @Override
    public float maxUpStep() {
        return 2.5F;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BearKingCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 28.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, BearKingPolarBearEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.LIGHTNING_BOLT) || source.is(DamageTypes.FALL)) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof BearKingPolarBearEntity || attacker == this) {
            return false;
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive()) {
            checkPhaseTransition();
        }
        return damaged;
    }

    @Override
    protected void actuallyHurt(DamageSource source, float damageAmount) {
        float hpBefore = this.getHealth();
        super.actuallyHurt(source, damageAmount);
        // Post-mitigation single-hit HP loss cap: max 60 HP lost per hit regardless of Resistance II / Armor
        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL)) {
            float hpAfter = this.getHealth();
            if (hpBefore - hpAfter > SINGLE_HIT_CAP) {
                this.setHealth(Math.max(0.0F, hpBefore - SINGLE_HIT_CAP));
            }
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof BearKingPolarBearEntity) return true;
        return super.isAlliedTo(entity);
    }

    private void checkPhaseTransition() {
        int curPhase = this.getPhase();
        if (curPhase < MAX_PHASES && this.getHealth() < PHASE_TRIGGER_HP && this.getPhaseRegenTicks() <= 0) {
            int nextPhase = curPhase + 1;
            this.setPhase(nextPhase);
            // Phase 2: 30s (600t), +20s per phase -> Phase 7: 130s (2600t)
            int regenSeconds = 30 + (nextPhase - 2) * 20;
            this.setPhaseRegenTicks(regenSeconds * 20);
            this.setActionState(ACTION_ROAR);
            this.setRaging(false);
            this.grabbedTargetUuid = null;
            this.phaseRoarTicks = 60;
            this.getNavigation().stop();
            updateBossBarForPhase(nextPhase);

            this.playSound(SoundEvents.WARDEN_ROAR, 3.2F, 0.56F + (nextPhase - 2) * 0.04F);
            this.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.8F, 0.52F);
            if (this.level() instanceof ServerLevel sl) {
                WolfBossNetwork.sendShakeNearby(sl, this.position(), 52.0D, 3.0F, 28);
                float[] rgb = getPhaseRgb();
                DustParticleOptions phaseDust = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 2.4F);
                sl.sendParticles(phaseDust, this.getX(), this.getY() + 3.2D, this.getZ(), 85, 3.2D, 3.0D, 3.2D, 0.08D);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 3.0D, this.getZ(), 40, 2.6D, 2.4D, 2.6D, 0.06D);

                ChatFormatting col = switch (nextPhase) {
                    case 2 -> ChatFormatting.GOLD;
                    case 3 -> ChatFormatting.RED;
                    case 4 -> ChatFormatting.DARK_RED;
                    case 5 -> ChatFormatting.AQUA;
                    case 6 -> ChatFormatting.LIGHT_PURPLE;
                    default -> ChatFormatting.WHITE;
                };
                Component msg = Component.translatable("message.wolfboss.bear_king_phase" + nextPhase)
                        .withStyle(col, ChatFormatting.BOLD);
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 72.0D * 72.0D) {
                        sp.displayClientMessage(msg, true);
                    }
                }
            }
        }
    }

    private void updateBossBarForPhase(int phase) {
        BossEvent.BossBarColor color = switch (phase) {
            case 2 -> BossEvent.BossBarColor.YELLOW;
            case 3, 4 -> BossEvent.BossBarColor.RED;
            case 5 -> BossEvent.BossBarColor.BLUE;
            case 6 -> BossEvent.BossBarColor.PURPLE;
            case 7 -> BossEvent.BossBarColor.WHITE;
            default -> BossEvent.BossBarColor.GREEN;
        };
        this.bossEvent.setColor(color);
        if (phase == 1) {
            this.bossEvent.setName(Component.translatable("entity.wolfboss.bear_king"));
        } else {
            this.bossEvent.setName(Component.translatable("entity.wolfboss.bear_king.phase" + phase));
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
        if (act == ACTION_CHARGE) return;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4D) return;
        float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float nextYaw = Mth.approachDegrees(this.getYRot(), desiredYaw, 24.0F);
        this.setYRot(nextYaw);
        this.yBodyRot = nextYaw;
        this.setYHeadRot(nextYaw);
        this.getLookControl().setLookAt(target, 45.0F, 45.0F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.faceCurrentTarget();

        if (!this.isAlive()) return;

        // Permanent Resistance II (amp 1), safe <100 tick refresh, visible=true
        if (this.tickCount == 1 || this.tickCount % 40 == 0) {
            MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
            if (res == null || res.getDuration() < 100 || res.getAmplifier() < 1) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 1, false, true, true));
            }
        }

        checkPhaseTransition();

        // Phase transition roar
        if (this.phaseRoarTicks > 0) {
            this.phaseRoarTicks--;
            this.getNavigation().stop();
            // Tick 22 of 60-tick roar (phaseRoarTicks == 38): exact wide-open jaw peak!
            if (this.phaseRoarTicks == 38 && this.level() instanceof ServerLevel sl) {
                this.playSound(SoundEvents.WARDEN_ROAR, 3.0F, 0.58F);
                WolfBossNetwork.sendShakeNearby(sl, this.position(), 44.0D, 2.2F, 18);
                dealAreaHit(this.position(), 10.5D, 26.0F, true, false, null);
                summonPolarBears(sl, 4);
            }
            if (this.phaseRoarTicks == 0) {
                this.setActionState(ACTION_NONE);
            }
        }

        // Phase 2..7 continuous regeneration: 200/s (+20/s per phase) -> 10.0F + (phase-2)*1.0F per tick
        int regen = this.getPhaseRegenTicks();
        if (regen > 0) {
            this.setPhaseRegenTicks(regen - 1);
            int p = this.getPhase();
            float healPerTick = 10.0F + Math.max(0, p - 2) * 1.0F;
            if (this.getHealth() < this.getMaxHealth()) {
                this.heal(healPerTick);
            }
            if (this.tickCount % 3 == 0 && this.level() instanceof ServerLevel sl) {
                float[] rgb = getPhaseRgb();
                DustParticleOptions aura = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 2.1F);
                sl.sendParticles(aura, this.getX(), this.getY() + 3.2D, this.getZ(), 18, 2.8D, 2.8D, 2.8D, 0.04D);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 3.4D, this.getZ(), 6, 2.4D, 2.4D, 2.4D, 0.05D);
                if (this.tickCount % 12 == 0) {
                    sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 5.8D, this.getZ(), 4, 2.0D, 0.8D, 2.0D, 0.03D);
                }
            }
        } else if (this.getPhase() >= 2 && this.tickCount % 6 == 0 && this.level() instanceof ServerLevel sl) {
            // Subtle phase-colored aura particles in Phase 2+
            float[] rgb = getPhaseRgb();
            DustParticleOptions aura = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 1.6F);
            sl.sendParticles(aura, this.getX(), this.getY() + 3.0D, this.getZ(), 6, 2.5D, 2.4D, 2.5D, 0.02D);
        }

        if (this.summonCooldown > 0) {
            this.summonCooldown--;
        }
    }

    /**
     * Applies 致死的出血 (Lethal Bleeding) for 10-15s (200-300t).
     * Level scales with phase: Phase 1-2 = Lv.1, Phase 3-4 = Lv.2, Phase 5-7 = Lv.3.
     * Never downgrades an existing stronger Lethal Bleeding (e.g. Lv.5 from Rage Ultimate).
     */
    public void applyLethalBleeding(LivingEntity target) {
        int p = this.getPhase();
        int amp = (p <= 2) ? 0 : (p <= 4 ? 1 : 2); // Lv.1, Lv.2, Lv.3
        int dur = 200 + this.random.nextInt(101); // 10 to 15 seconds
        applyLethalBleeding(target, dur, amp);
    }

    public void applyLethalBleeding(LivingEntity target, int durationTicks, int amplifier) {
        MobEffectInstance cur = target.getEffect(WolfBossMod.LETHAL_BLEEDING.get());
        if (cur != null && cur.getAmplifier() > amplifier) {
            return; // Keep stronger active bleeding (e.g. Rage Ultimate Lv.5)
        }
        int finalDur = (cur != null && cur.getAmplifier() == amplifier)
                ? Math.max(cur.getDuration(), durationTicks) : durationTicks;
        target.addEffect(new MobEffectInstance(WolfBossMod.LETHAL_BLEEDING.get(), finalDur, amplifier, false, true, true));
    }

    public int dealAreaHit(Vec3 center, double radius, float damage, boolean applyStun, boolean isRageUlt,
                           @Nullable Set<UUID> alreadyHit) {
        AABB box = new AABB(
                center.x - radius, center.y - 2.5D, center.z - radius,
                center.x + radius, center.y + 6.5D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e != this && !(e instanceof BearKingPolarBearEntity) && e.isAlive()
                        && (alreadyHit == null || !alreadyHit.contains(e.getUUID()))
                        && e.distanceToSqr(center) <= radius * radius);
        int hitCount = 0;
        for (LivingEntity target : targets) {
            if (target.hurt(this.damageSources().mobAttack(this), damage)) {
                hitCount++;
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                if (isRageUlt) {
                    applyLethalBleeding(target, 600, 4); // Lv.5 for 30s!
                } else {
                    applyLethalBleeding(target);
                }
                if (applyStun) {
                    StunEffect.applyStun(target, 16, false); // 0.8s stun
                }
                Vec3 push = target.position().subtract(this.position());
                push = new Vec3(push.x, 0, push.z);
                if (push.lengthSqr() > 1.0e-4D) {
                    push = push.normalize().scale(isRageUlt ? 1.1D : 0.75D);
                    target.push(push.x, 0.35D, push.z);
                }
            }
        }
        return hitCount;
    }

    public void summonPolarBears(ServerLevel sl, int count) {
        List<BearKingPolarBearEntity> existing = sl.getEntitiesOfClass(
                BearKingPolarBearEntity.class, this.getBoundingBox().inflate(72.0D),
                m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
        int toSpawn = Math.min(count, MAX_MINIONS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double a = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(a) * 6.0D;
            double sz = this.getZ() + Math.sin(a) * 6.0D;
            BearKingPolarBearEntity bear = WolfBossMod.BEAR_KING_POLAR_BEAR.get().create(sl);
            if (bear != null) {
                bear.moveTo(sx, this.getY() + 0.4D, sz, this.getYRot(), 0.0F);
                bear.setBossUuid(this.getUUID());
                bear.setBaby(false);
                if (this.getTarget() != null) {
                    bear.setTarget(this.getTarget());
                }
                sl.addFreshEntity(bear);
                sl.sendParticles(ParticleTypes.SNOWFLAKE, sx, this.getY() + 1.0D, sz, 20, 0.6D, 0.7D, 0.6D, 0.06D);
            }
        }
    }

    public void throwBoulder(ServerLevel sl, LivingEntity target, boolean tripleFan) {
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot()).normalize();
        Vec3 origin = this.position().add(forward.scale(3.6D)).add(0, 4.2D, 0);
        Vec3 baseDir;
        if (target != null && target.isAlive()) {
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.45D, 0).subtract(origin);
            baseDir = aim.lengthSqr() > 1.0e-4D ? aim.normalize() : forward;
        } else {
            baseDir = forward;
        }
        int shots = tripleFan ? 3 : 1;
        for (int i = 0; i < shots; i++) {
            double angle = tripleFan ? (i - 1) * 0.22D : 0.0D;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            Vec3 dir = new Vec3(baseDir.x * cos - baseDir.z * sin, baseDir.y + 0.06D, baseDir.x * sin + baseDir.z * cos);
            StormBoulderEntity boulder = StormBoulderEntity.create(sl, this, origin, dir, 32.0F, false);
            sl.addFreshEntity(boulder);
        }
        this.playSound(WolfBossMod.ROCK_THROW.get(), 2.4F, 0.72F);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                origin.x, origin.y, origin.z, 24, 0.8D, 0.8D, 0.8D, 0.12D);
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        this.grabbedTargetUuid = null;
        this.setRaging(false);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            // Auto-despawn all Bear King polar bear minions
            List<BearKingPolarBearEntity> minions = sl.getEntitiesOfClass(
                    BearKingPolarBearEntity.class, this.getBoundingBox().inflate(96.0D),
                    m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
            for (BearKingPolarBearEntity m : minions) {
                sl.sendParticles(ParticleTypes.SNOWFLAKE, m.getX(), m.getY() + 1.0D, m.getZ(), 18, 0.5D, 0.6D, 0.5D, 0.05D);
                m.discard();
            }
            // Drop 5 Shulker Boxes (3 Green + 2 Brown) completely packed (27 slots x 64 cakes each!)
            for (int i = 0; i < 5; i++) {
                this.spawnAtLocation(createFullCakeShulkerBox(i < 3));
            }
        }
    }

    private ItemStack createFullCakeShulkerBox(boolean green) {
        ItemStack shulker = new ItemStack(green ? Items.GREEN_SHULKER_BOX : Items.BROWN_SHULKER_BOX);
        shulker.setHoverName(Component.translatable("item.wolfboss.bear_king_cake_box")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        CompoundTag blockEntityTag = new CompoundTag();
        ListTag items = new ListTag();
        for (int slot = 0; slot < 27; slot++) {
            CompoundTag slotTag = new CompoundTag();
            slotTag.putByte("Slot", (byte) slot);
            new ItemStack(WolfBossMod.BEAR_KING_CAKE.get(), 64).save(slotTag);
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
        int p = Mth.clamp(tag.getInt("Phase"), 1, MAX_PHASES);
        this.setPhase(p);
        this.setPhaseRegenTicks(tag.getInt("PhaseRegenTicks"));
        this.summonCooldown = tag.getInt("SummonCooldown");
        updateBossBarForPhase(p);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.POLAR_BEAR_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.POLAR_BEAR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.52F;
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
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(software.bernie.geckolib.core.animation.AnimationState<BearKingEntity> state) {
        if (!this.isAlive() || this.isDeadOrDying()) {
            state.getController().setAnimationSpeed(1.0D);
            return state.setAndContinue(DEATH_ANIM);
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
            case ACTION_SLAP, ACTION_BOULDER_THROW -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(SWIPE_ANIM);
            }
            case ACTION_CLAW_COMBO, ACTION_RAGE_FRENZY -> {
                state.getController().setAnimationSpeed(1.25D);
                return state.setAndContinue(SWIPE_ANIM);
            }
            case ACTION_SLAM, ACTION_GRAB_SLAM -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(SLAM_ANIM);
            }
            case ACTION_ROAR, ACTION_RAGE_SLASH -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(ROAR_ANIM);
            }
            case ACTION_CHARGE -> {
                state.getController().setAnimationSpeed(1.85D);
                return state.setAndContinue(WALK_ANIM);
            }
            default -> {
                state.getController().setAnimationSpeed(1.0D);
                if (state.isMoving()) {
                    return state.setAndContinue(WALK_ANIM);
                }
                return state.setAndContinue(IDLE_ANIM);
            }
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== COMBAT AI GOAL ====================
    private static class BearKingCombatGoal extends Goal {
        private final BearKingEntity boss;
        private int actionTimer = 0;
        private int actionDuration = 0;
        private int currentAction = ACTION_NONE;
        private int cooldown = 10;
        private Vec3 chargeDir = Vec3.ZERO;
        private final Set<UUID> hitSet = new HashSet<>();

        public BearKingCombatGoal(BearKingEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && boss.phaseRoarTicks <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && boss.phaseRoarTicks <= 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.currentAction = ACTION_NONE;
            this.actionTimer = 0;
            this.actionDuration = 0;
            this.hitSet.clear();
            boss.grabbedTargetUuid = null;
            boss.setRaging(false);
            boss.setActionState(ACTION_NONE);
            boss.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (boss.hasEffect(WolfBossMod.STUN.get())) {
                boss.getNavigation().stop();
                return;
            }
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive()) return;
            if (!(boss.level() instanceof ServerLevel sl)) return;

            if (this.currentAction != ACTION_NONE) {
                tickCurrentAction(sl, target);
                return;
            }

            if (this.cooldown > 0) {
                this.cooldown--;
            }

            double dist = boss.distanceTo(target);
            // Chase target with heavy imposing stride
            if (dist > 6.2D) {
                boss.getNavigation().moveTo(target, 1.05D);
            } else {
                boss.getNavigation().stop();
            }

            if (this.cooldown <= 0) {
                pickNextAction(sl, target, dist);
            }
        }

        private void pickNextAction(ServerLevel sl, LivingEntity target, double dist) {
            this.hitSet.clear();
            this.actionTimer = 0;
            boss.grabbedTargetUuid = null;
            boss.setRaging(false);

            // Check minion summon opportunity
            if (boss.summonCooldown <= 0) {
                List<BearKingPolarBearEntity> minions = sl.getEntitiesOfClass(
                        BearKingPolarBearEntity.class, boss.getBoundingBox().inflate(72.0D),
                        m -> boss.getUUID().equals(m.getBossUuid()) && m.isAlive());
                if (minions.size() < 2 && boss.random.nextFloat() < 0.35F) {
                    startAction(ACTION_ROAR, 60);
                    boss.summonCooldown = 360;
                    return;
                }
            }

            float roll = boss.random.nextFloat();

            // Rage Ultimate (random move, no special cooldown!)
            if (dist <= 16.0D && roll < 0.13F) {
                startAction(ACTION_RAGE_SLASH, 145);
                boss.setRaging(true);
                boss.getNavigation().stop();
                return;
            }

            if (dist > 11.5D) {
                // Far range: Boulder throw or Ferocious Charge
                if (roll < 0.52F) {
                    startAction(ACTION_BOULDER_THROW, 28);
                } else {
                    startAction(ACTION_CHARGE, 42);
                    Vec3 d = target.position().subtract(boss.position());
                    d = new Vec3(d.x, 0, d.z);
                    this.chargeDir = d.lengthSqr() > 1.0e-4D ? d.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
                    boss.faceDirection(this.chargeDir);
                    boss.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.4F, 0.55F);
                }
                return;
            }

            // Close/mid range melee power kit
            if (roll < 0.25F) {
                startAction(ACTION_SLAP, 28);
            } else if (roll < 0.48F) {
                startAction(ACTION_CLAW_COMBO, 44);
            } else if (roll < 0.68F) {
                startAction(ACTION_SLAM, 44);
            } else if (roll < 0.85F && dist <= 9.0D) {
                startAction(ACTION_GRAB_SLAM, 44);
                boss.grabbedTargetUuid = target.getUUID();
                boss.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.2F, 0.55F);
            } else if (roll < 0.94F) {
                startAction(ACTION_BOULDER_THROW, 28);
            } else {
                startAction(ACTION_ROAR, 60);
            }
        }

        private void startAction(int action, int duration) {
            this.currentAction = action;
            this.actionDuration = duration;
            this.actionTimer = 0;
            boss.setActionState(action);
        }

        private void finishAction(int nextCooldown) {
            this.currentAction = ACTION_NONE;
            this.actionTimer = 0;
            this.actionDuration = 0;
            this.cooldown = nextCooldown;
            boss.grabbedTargetUuid = null;
            boss.setRaging(false);
            boss.setActionState(ACTION_NONE);
            boss.setAttackFacingLocked(false);
        }

        private void tickCurrentAction(ServerLevel sl, LivingEntity target) {
            this.actionTimer++;
            Vec3 forward = Vec3.directionFromRotation(0, boss.getYRot()).normalize();

            switch (this.currentAction) {
                case ACTION_SLAP -> {
                    if (boss.distanceTo(target) > 5.2D) {
                        boss.getNavigation().moveTo(target, 0.95D);
                    } else {
                        boss.getNavigation().stop();
                    }
                    if (this.actionTimer >= 8) boss.setAttackFacingLocked(true);
                    // attack_swipe (1.4s = 28t): wind-up 0..9t, paw sweeps through center at 0.55s (tick 11)!
                    if (this.actionTimer == 11) {
                        Vec3 hitCenter = boss.position().add(forward.scale(4.2D)).add(0, 2.2D, 0);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.58F);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 1.8F, 0.65F);
                        spawnSlashArc(sl, hitCenter, forward, 3.6D, false);
                        boss.dealAreaHit(hitCenter, 5.2D, 32.0F, false, false, null);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(14);
                }

                case ACTION_CLAW_COMBO -> {
                    if (boss.distanceTo(target) > 5.0D) {
                        boss.getNavigation().moveTo(target, 1.02D);
                    } else {
                        boss.getNavigation().stop();
                    }
                    // 1.25x speed attack_swipe (22t each): paw sweeps through center at tick 9 and tick 31!
                    if (this.actionTimer == 9) {
                        Vec3 hitCenter = boss.position().add(forward.scale(4.2D)).add(0, 2.2D, 0);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.62F);
                        spawnSlashArc(sl, hitCenter, forward, 3.8D, false);
                        boss.dealAreaHit(hitCenter, 5.2D, 28.0F, false, false, null);
                    }
                    if (this.actionTimer == 22) {
                        boss.setAttackFacingLocked(false);
                        boss.bumpAnimSeq(); // Immediately replay 2nd swipe from frame 0!
                    }
                    if (this.actionTimer == 31) {
                        Vec3 hitCenter = boss.position().add(forward.scale(4.4D)).add(0, 2.2D, 0);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.4F, 0.55F);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.0F, 0.60F);
                        spawnSlashArc(sl, hitCenter, forward, 4.2D, true);
                        boss.dealAreaHit(hitCenter, 5.6D, 34.0F, false, false, null);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(16);
                }

                case ACTION_SLAM -> {
                    boss.getNavigation().stop();
                    if (this.actionTimer == 18) {
                        boss.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.2F, 0.52F);
                    }
                    if (this.actionTimer >= 24) boss.setAttackFacingLocked(true);
                    // attack_slam (2.2s = 44t): slams down 1.20s..1.50s (24..30t) -> hit at tick 28 (1.40s) for crisp impact!
                    if (this.actionTimer == 28) {
                        Vec3 impactPos = boss.position().add(forward.scale(3.2D));
                        boss.playSound(WolfBossMod.BOAR_STOMP.get(), 2.8F, 0.62F);
                        boss.playSound(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.58F);
                        WolfBossNetwork.sendShakeNearby(sl, impactPos, 48.0D, 3.2F, 24);
                        spawnShockwaveRing(sl, impactPos, 9.5D);
                        // Omnidirectional shockwave + 0.8s Stun (16t) + Lethal Bleeding
                        boss.dealAreaHit(impactPos, 9.5D, 42.0F, true, false, null);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(18);
                }

                case ACTION_GRAB_SLAM -> {
                    boss.getNavigation().stop();
                    Entity grabbedEnt = boss.grabbedTargetUuid != null ? sl.getEntity(boss.grabbedTargetUuid) : null;
                    LivingEntity grabbed = (grabbedEnt instanceof LivingEntity le && le.isAlive()) ? le : null;

                    if (this.actionTimer < 28 && grabbed != null) {
                        // Hold target in front of the bear (~1.4s), rising as bear rears up!
                        double liftProgress = Mth.clamp(this.actionTimer / 22.0D, 0.0D, 1.0D);
                        double holdY = boss.getY() + 2.2D + liftProgress * 3.4D;
                        Vec3 holdPos = boss.position().add(forward.scale(4.0D));
                        grabbed.teleportTo(holdPos.x, holdY, holdPos.z);
                        grabbed.setDeltaMovement(Vec3.ZERO);
                        grabbed.hurtMarked = true;
                        grabbed.fallDistance = 0.0F;
                        if (this.actionTimer % 5 == 0) {
                            sl.sendParticles(ParticleTypes.CRIT, holdPos.x, holdY + 0.5D, holdPos.z, 6, 0.5D, 0.5D, 0.5D, 0.06D);
                        }
                    } else if (this.actionTimer == 28) {
                        // Violent ground slam synced to attack_slam impact!
                        Vec3 slamPos = boss.position().add(forward.scale(4.2D));
                        boss.playSound(WolfBossMod.BOAR_STOMP.get(), 3.0F, 0.55F);
                        boss.playSound(SoundEvents.GENERIC_EXPLODE, 2.2F, 0.55F);
                        WolfBossNetwork.sendShakeNearby(sl, slamPos, 48.0D, 3.6F, 26);
                        spawnShockwaveRing(sl, slamPos, 8.0D);
                        if (grabbed != null) {
                            grabbed.teleportTo(slamPos.x, boss.getY() + 0.2D, slamPos.z);
                            grabbed.setDeltaMovement(forward.x * 0.65D, -1.2D, forward.z * 0.65D);
                            grabbed.hurtMarked = true;
                            if (grabbed.hurt(boss.damageSources().mobAttack(boss), 48.0F)) {
                                boss.applyLethalBleeding(grabbed);
                                StunEffect.applyStun(grabbed, 16, false);
                            }
                            this.hitSet.add(grabbed.getUUID());
                        }
                        boss.dealAreaHit(slamPos, 8.0D, 32.0F, true, false, this.hitSet);
                        boss.grabbedTargetUuid = null;
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(20);
                }

                case ACTION_CHARGE -> {
                    boss.getNavigation().stop();
                    if (this.actionTimer <= 18) {
                        Vec3 toT = target.position().subtract(boss.position());
                        toT = new Vec3(toT.x, 0, toT.z);
                        if (toT.lengthSqr() > 1.0e-4D) {
                            this.chargeDir = this.chargeDir.scale(0.82D).add(toT.normalize().scale(0.18D)).normalize();
                        }
                    }
                    boss.faceDirection(this.chargeDir);
                    double speed = 0.78D;
                    boss.setDeltaMovement(this.chargeDir.x * speed, boss.getDeltaMovement().y, this.chargeDir.z * speed);
                    if (this.actionTimer % 2 == 0) {
                        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()),
                                boss.getX(), boss.getY() + 0.4D, boss.getZ(), 10, 1.8D, 0.3D, 1.8D, 0.1D);
                    }
                    if (this.actionTimer % 6 == 0) {
                        boss.playSound(SoundEvents.RAVAGER_STEP, 1.8F, 0.65F);
                    }
                    int hits = boss.dealAreaHit(boss.position().add(this.chargeDir.scale(2.6D)), 4.6D, 38.0F, false, false, this.hitSet);
                    if (hits > 0) {
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.2F, 0.62F);
                        WolfBossNetwork.sendShakeNearby(sl, boss.position(), 36.0D, 2.0F, 12);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(16);
                }

                case ACTION_BOULDER_THROW -> {
                    boss.getNavigation().stop();
                    // Launch boulder right on paw swing (tick 11 = 0.55s)
                    if (this.actionTimer == 11) {
                        boolean triple = boss.random.nextFloat() < 0.35F;
                        boss.throwBoulder(sl, target, triple);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(18);
                }

                case ACTION_ROAR -> {
                    boss.getNavigation().stop();
                    // Roar jaw snaps wide open at 1.00s-1.10s (tick 20)
                    if (this.actionTimer == 20) {
                        boss.playSound(SoundEvents.WARDEN_ROAR, 3.0F, 0.54F);
                        boss.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.6F, 0.50F);
                        WolfBossNetwork.sendShakeNearby(sl, boss.position(), 48.0D, 2.5F, 22);
                        spawnShockwaveRing(sl, boss.position(), 10.5D);
                        boss.dealAreaHit(boss.position(), 10.5D, 24.0F, false, false, null);
                        boss.summonPolarBears(sl, 4);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(22);
                }

                case ACTION_RAGE_SLASH -> {
                    boss.getNavigation().stop();
                    // 5.0-second (100 ticks) standing telegraph: Action Bar warning + deep roar + massive flames!
                    if (this.actionTimer <= 100) {
                        sl.sendParticles(ParticleTypes.FLAME,
                                boss.getX(), boss.getY() + 2.8D, boss.getZ(),
                                28, 3.4D, 2.8D, 3.4D, 0.08D);
                        if (this.actionTimer % 2 == 0) {
                            sl.sendParticles(BLOOD_SLASH_DUST,
                                    boss.getX(), boss.getY() + 3.2D, boss.getZ(),
                                    16, 3.8D, 2.6D, 3.8D, 0.06D);
                        }
                        if (this.actionTimer % 6 == 0) {
                            for (int i = 0; i < 24; i++) {
                                double a = (i / 24.0D) * Math.PI * 2.0D;
                                sl.sendParticles(ParticleTypes.FLAME,
                                        boss.getX() + Math.cos(a) * 10.0D, boss.getY() + 0.3D,
                                        boss.getZ() + Math.sin(a) * 10.0D,
                                        1, 0.05D, 0.1D, 0.05D, 0.02D);
                            }
                        }
                        if (this.actionTimer == 1 || this.actionTimer == 40 || this.actionTimer == 80) {
                            boss.playSound(SoundEvents.WARDEN_ROAR, 3.4F, 0.50F);
                            boss.playSound(SoundEvents.POLAR_BEAR_WARNING, 3.0F, 0.45F);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 52.0D, 2.0F, 14);
                        }
                        if (this.actionTimer == 55) {
                            boss.bumpAnimSeq(); // Replay roar cleanly for second half of 5s telegraph
                        }
                        if (this.actionTimer == 1 || this.actionTimer % 20 == 0) {
                            int secLeft = Math.max(1, (100 - this.actionTimer + 19) / 20);
                            Component warn = Component.translatable("message.wolfboss.bear_king_rage_warning", secLeft)
                                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
                            for (ServerPlayer sp : sl.players()) {
                                if (sp.distanceToSqr(boss) <= 52.0D * 52.0D) {
                                    sp.displayClientMessage(warn, true);
                                }
                            }
                        }
                    } else {
                        // Two 1.25x frenzy swipes (tick 101..122, tick 123..144) -> hits synced at 110 & 132!
                        if (this.actionTimer == 101) {
                            boss.setActionState(ACTION_RAGE_FRENZY);
                        } else if (this.actionTimer == 123) {
                            boss.bumpAnimSeq();
                        }
                        if (this.actionTimer == 110 || this.actionTimer == 132) {
                            boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3.0F, 0.52F);
                            boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.6F, 0.55F);
                            boss.playSound(SoundEvents.GENERIC_EXPLODE, 1.8F, 0.65F);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 52.0D, 3.8F, 16);
                            for (int i = 0; i < 36; i++) {
                                double a = (i / 36.0D) * Math.PI * 2.0D;
                                for (double r = 3.0D; r <= 10.0D; r += 2.3D) {
                                    double px = boss.getX() + Math.cos(a) * r;
                                    double pz = boss.getZ() + Math.sin(a) * r;
                                    double py = boss.getY() + 1.2D + boss.random.nextDouble() * 3.8D;
                                    sl.sendParticles(ParticleTypes.SWEEP_ATTACK, px, py, pz, 1, 0, 0, 0, 0);
                                }
                                double ex = boss.getX() + Math.cos(a) * 10.0D;
                                double ez = boss.getZ() + Math.sin(a) * 10.0D;
                                sl.sendParticles(ParticleTypes.FLAME, ex, boss.getY() + 2.0D, ez, 4, 0.4D, 1.0D, 0.4D, 0.08D);
                                sl.sendParticles(BLOOD_SLASH_DUST, ex, boss.getY() + 2.2D, ez, 4, 0.5D, 1.0D, 0.5D, 0.05D);
                            }
                            boss.dealAreaHit(boss.position(), 10.2D, 45.0F, false, true, null);
                        }
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(22);
                }

                default -> finishAction(12);
            }
        }

        private void spawnSlashArc(ServerLevel sl, Vec3 center, Vec3 forward, double radius, boolean crimson) {
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            for (int i = -4; i <= 4; i++) {
                double frac = i / 4.0D;
                Vec3 p = center.add(right.scale(frac * radius)).add(forward.scale((1.0D - Math.abs(frac)) * 1.4D));
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                sl.sendParticles(crimson ? BLOOD_SLASH_DUST : ParticleTypes.CRIT, p.x, p.y, p.z, 4, 0.3D, 0.3D, 0.3D, 0.06D);
            }
        }

        private void spawnShockwaveRing(ServerLevel sl, Vec3 center, double radius) {
            BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());
            for (int i = 0; i < 32; i++) {
                double a = (i / 32.0D) * Math.PI * 2.0D;
                double rx = center.x + Math.cos(a) * radius;
                double rz = center.z + Math.sin(a) * radius;
                sl.sendParticles(dirt, rx, center.y + 0.3D, rz, 4, 0.4D, 0.3D, 0.4D, 0.14D);
                sl.sendParticles(ParticleTypes.CLOUD, rx, center.y + 0.5D, rz, 2, 0.2D, 0.2D, 0.2D, 0.08D);
            }
        }
    }
}
