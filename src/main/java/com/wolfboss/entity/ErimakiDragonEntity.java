package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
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

/**
 * 地獄の森の王エリマキドラゴン (King of the Hell Forest — Erimaki Dragon, 7th Boss, v8.0.0):
 * - 1.0x scale (~6.8B tall, 11.8B wingspan, 10.4B length)
 * - HP 1000, Armor 100, Toughness 60, Attack 70, Knockback Resistance 100%, NO permanent Resistance buff
 * - Immunities: Fire & Fall ONLY (+ own/minion friendly fire); ALL debuffs work
 * - Post-mitigation single-hit HP loss cap: 60.0F
 * - 12 Phases (HP < 200 triggers regen: 30s/+200/s -> +20s/+20/s per phase up to 230s/+400/s)
 * - Aggressive final-boss moveset: Bite, Charge, Frill Threat (50x*Lv Fire vuln for 1m up to Lv.7),
 *   Sky Launch (30x Fall vuln + Blindness 10s + ~20B launch), Flying 10-shot Power-20 Fireballs,
 *   10 Rapid-Fire Blazes (5 shots/sec each), and Hell Breath (1000 fire dmg/0.5s for 20s, chases target, no CD)
 * - Drops 7 Shulker Boxes (4 Red + 3 Black) packed 27x64 with 地獄森の王の至高クッキー
 */
public class ErimakiDragonEntity extends Monster implements GeoEntity {
    public static final float SINGLE_HIT_CAP = 60.0F;
    public static final float PHASE_TRIGGER_HP = 200.0F;
    public static final int MAX_PHASES = 12;
    public static final int MAX_MINIONS = 10;

    public static final int ACTION_NONE = 0;
    public static final int ACTION_BITE = 1;
    public static final int ACTION_CHARGE = 2;
    public static final int ACTION_FRILL_THREAT = 3;
    public static final int ACTION_SKY_LAUNCH = 4;
    public static final int ACTION_FLY_FIREBALLS = 5;
    public static final int ACTION_HELL_BREATH_WARN = 6;
    public static final int ACTION_HELL_BREATH_ACTIVE = 7;
    public static final int ACTION_TAIL_WHIP = 8;
    public static final int ACTION_WING_GUST = 9;

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.erimaki_dragon.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("animation.erimaki_dragon.walk");
    private static final RawAnimation CHARGE_ANIM = RawAnimation.begin().thenLoop("animation.erimaki_dragon.charge");
    private static final RawAnimation FLY_FIREBALL_ANIM = RawAnimation.begin().thenLoop("animation.erimaki_dragon.fly_fireball");
    private static final RawAnimation FRILL_ANIM = RawAnimation.begin().thenPlay("animation.erimaki_dragon.frill_threat");
    private static final RawAnimation BITE_ANIM = RawAnimation.begin().thenPlay("animation.erimaki_dragon.bite");
    private static final RawAnimation SKY_LAUNCH_ANIM = RawAnimation.begin().thenPlay("animation.erimaki_dragon.sky_launch");
    private static final RawAnimation TAIL_WHIP_ANIM = RawAnimation.begin().thenPlay("animation.erimaki_dragon.tail_whip");
    private static final RawAnimation WING_GUST_ANIM = RawAnimation.begin().thenPlay("animation.erimaki_dragon.wing_gust");
    private static final RawAnimation BREATH_CHARGE_ANIM = RawAnimation.begin().thenPlay("animation.erimaki_dragon.breath_charge");
    private static final RawAnimation BREATH_HOLD_LOOP_ANIM = RawAnimation.begin().thenLoop("animation.erimaki_dragon.fire_breath_hold");
    private static final RawAnimation BREATH_WALK_LOOP_ANIM = RawAnimation.begin().thenLoop("animation.erimaki_dragon.fire_breath_walk");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("animation.erimaki_dragon.death");

    // 12-Phase Frill & Eyes Glow RGB Palette (Phase 12 smoothly shifts rainbow!)
    private static final float[][] PHASE_RGB = {
            {1.00F, 0.48F, 0.08F}, // 1: Molten Orange
            {1.00F, 0.22F, 0.05F}, // 2: Crimson Flame
            {0.85F, 0.04F, 0.14F}, // 3: Deep Blood
            {1.00F, 0.78F, 0.12F}, // 4: Solar Gold
            {0.20F, 0.92F, 0.36F}, // 5: Emerald Wildfire
            {0.12F, 0.85F, 0.96F}, // 6: Hellfrost Cyan
            {0.25F, 0.45F, 1.00F}, // 7: Azure Inferno
            {0.72F, 0.20F, 1.00F}, // 8: Abyssal Violet
            {1.00F, 0.20F, 0.72F}, // 9: Magenta Flare
            {0.92F, 0.12F, 0.28F}, // 10: Obsidian Scarlet
            {0.95F, 0.97F, 1.00F}, // 11: Platinum White
            {1.00F, 0.90F, 0.40F}  // 12: Prismatic (animated dynamically)
    };

    private static final DustParticleOptions VIOLET_CURSE_DUST =
            new DustParticleOptions(new Vector3f(0.62F, 0.18F, 0.95F), 2.2F);

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(ErimakiDragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(ErimakiDragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_TICKS =
            SynchedEntityData.defineId(ErimakiDragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(ErimakiDragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BREATH_WALKING =
            SynchedEntityData.defineId(ErimakiDragonEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.erimaki_dragon"),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_12);

    private int phaseRoarTicks = 0;
    private int summonCooldown = 100;
    private boolean attackFacingLocked = false;
    private int lastClientAnimSeq = -1;

    public ErimakiDragonEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 3500;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ARMOR, 100.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 60.0D)
                .add(Attributes.ATTACK_DAMAGE, 70.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.31D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 72.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_REGEN_TICKS, 0);
        this.entityData.define(DATA_ANIM_SEQ, 0);
        this.entityData.define(DATA_BREATH_WALKING, false);
    }

    public int getPhase() {
        return Mth.clamp(this.entityData.get(DATA_PHASE), 1, MAX_PHASES);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, Mth.clamp(phase, 1, MAX_PHASES));
    }

    public float[] getPhaseRgb(float animTime) {
        int p = getPhase();
        if (p == MAX_PHASES) {
            float hue = (animTime * 0.018F) % 1.0F;
            int rgb = Mth.hsvToRgb(hue, 0.72F, 1.0F);
            return new float[]{
                    ((rgb >> 16) & 0xFF) / 255.0F,
                    ((rgb >> 8) & 0xFF) / 255.0F,
                    (rgb & 0xFF) / 255.0F
            };
        }
        return PHASE_RGB[p - 1];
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

    public boolean isBreathWalking() {
        return this.entityData.get(DATA_BREATH_WALKING);
    }

    public void setBreathWalking(boolean walking) {
        if (this.entityData.get(DATA_BREATH_WALKING) != walking) {
            this.entityData.set(DATA_BREATH_WALKING, walking);
        }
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
        this.goalSelector.addGoal(1, new ErimakiCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, HellBlazeEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Immunities: ONLY Fire & Fall (+ own/minion friendly fire); NO Resistance buff, ALL debuffs work!
        if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.LAVA) || source.is(DamageTypes.FALL)) {
            return false;
        }
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (attacker == this || attacker instanceof HellBlazeEntity || attacker instanceof HellFireballEntity || direct instanceof HellFireballEntity) {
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
        // Post-mitigation single-hit HP loss cap: max 60 HP lost per hit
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
        if (entity instanceof HellBlazeEntity) return true;
        return super.isAlliedTo(entity);
    }

    private void checkPhaseTransition() {
        int curPhase = this.getPhase();
        if (curPhase < MAX_PHASES && this.getHealth() < PHASE_TRIGGER_HP && this.getPhaseRegenTicks() <= 0) {
            int nextPhase = curPhase + 1;
            this.setPhase(nextPhase);
            // Phase 2: 30s (600t), +20s per phase -> Phase 12: 230s (4600t)
            int regenSeconds = 30 + (nextPhase - 2) * 20;
            this.setPhaseRegenTicks(regenSeconds * 20);
            this.setNoGravity(false);
            this.setActionState(ACTION_FRILL_THREAT);
            this.phaseRoarTicks = 60;
            this.getNavigation().stop();
            updateBossBarForPhase(nextPhase);

            this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.6F, 0.50F + (nextPhase - 2) * 0.03F);
            if (this.level() instanceof ServerLevel sl) {
                WolfBossNetwork.sendShakeNearby(sl, this.position(), 64.0D, 3.4F, 30);
                float[] rgb = getPhaseRgb(this.tickCount);
                DustParticleOptions phaseDust = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 2.6F);
                sl.sendParticles(phaseDust, this.getX(), this.getY() + 3.4D, this.getZ(), 100, 4.0D, 3.2D, 4.0D, 0.10D);
                sl.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 3.2D, this.getZ(), 50, 3.5D, 2.8D, 3.5D, 0.08D);

                int healPerSec = 200 + (nextPhase - 2) * 20;
                Component msg = Component.translatable("message.wolfboss.erimaki_dragon_phase",
                                nextPhase, regenSeconds, healPerSec)
                        .withStyle(nextPhase >= 11 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED, ChatFormatting.BOLD);
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 84.0D * 84.0D) {
                        sp.displayClientMessage(msg, true);
                    }
                }
            }
        }
    }

    private void updateBossBarForPhase(int phase) {
        BossEvent.BossBarColor color = switch (phase) {
            case 1, 2, 3, 10 -> BossEvent.BossBarColor.RED;
            case 4 -> BossEvent.BossBarColor.YELLOW;
            case 5 -> BossEvent.BossBarColor.GREEN;
            case 6, 7 -> BossEvent.BossBarColor.BLUE;
            case 8, 9 -> BossEvent.BossBarColor.PURPLE;
            default -> BossEvent.BossBarColor.WHITE;
        };
        this.bossEvent.setColor(color);
        if (phase == 1) {
            this.bossEvent.setName(Component.translatable("entity.wolfboss.erimaki_dragon"));
        } else {
            this.bossEvent.setName(Component.translatable("entity.wolfboss.erimaki_dragon.phase", phase));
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
        if (!this.isAlive() || this.hasEffect(WolfBossMod.STUN.get())) return;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4D) return;
        float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float nextYaw = Mth.approachDegrees(this.getYRot(), desiredYaw, 50.0F);
        this.setYRot(nextYaw);
        this.yBodyRot = nextYaw;
        this.setYHeadRot(nextYaw);
        this.getLookControl().setLookAt(target, 90.0F, 90.0F);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            this.faceCurrentTarget();
        } else if (this.isAlive()) {
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.faceCurrentTarget();

        if (!this.isAlive()) return;

        checkPhaseTransition();

        // Phase transition frill flare
        if (this.phaseRoarTicks > 0) {
            this.phaseRoarTicks--;
            this.getNavigation().stop();
            // Tick 21 of 60t frill_threat (phaseRoarTicks == 39): exact frill flare peak!
            if (this.phaseRoarTicks == 39 && this.level() instanceof ServerLevel sl) {
                unleashFrillCurse(sl);
                summonHellBlazes(sl, MAX_MINIONS);
            }
            if (this.phaseRoarTicks == 0) {
                this.setActionState(ACTION_NONE);
            }
        }

        // Phase 2..12 continuous regen: 200/s (+20/s per phase) -> 10.0F + (phase-2)*1.0F per tick
        int regen = this.getPhaseRegenTicks();
        if (regen > 0) {
            this.setPhaseRegenTicks(regen - 1);
            int p = this.getPhase();
            float healPerTick = 10.0F + Math.max(0, p - 2) * 1.0F;
            if (this.getHealth() < this.getMaxHealth()) {
                this.heal(healPerTick);
            }
            if (this.tickCount % 3 == 0 && this.level() instanceof ServerLevel sl) {
                float[] rgb = getPhaseRgb(this.tickCount);
                DustParticleOptions aura = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 2.2F);
                sl.sendParticles(aura, this.getX(), this.getY() + 3.4D, this.getZ(), 20, 3.6D, 3.0D, 3.6D, 0.05D);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 3.6D, this.getZ(), 6, 3.0D, 2.4D, 3.0D, 0.05D);
                if (this.tickCount % 12 == 0) {
                    sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 6.2D, this.getZ(), 4, 2.4D, 0.8D, 2.4D, 0.03D);
                }
            }
        } else if (this.getPhase() >= 2 && this.tickCount % 6 == 0 && this.level() instanceof ServerLevel sl) {
            float[] rgb = getPhaseRgb(this.tickCount);
            DustParticleOptions aura = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 1.7F);
            sl.sendParticles(aura, this.getX(), this.getY() + 3.2D, this.getZ(), 7, 3.2D, 2.6D, 3.2D, 0.03D);
        }

        if (this.summonCooldown > 0) {
            this.summonCooldown--;
        }
    }

    /**
     * 業火の呪印 (50x * level fire damage vulnerability, 1 minute = 1200 ticks, scales Lv.1 -> Lv.7 across 12 phases).
     */
    public void applyHellfireMark(LivingEntity target) {
        int p = this.getPhase();
        int amp = Mth.clamp((p - 1) * 6 / 11, 0, 6); // Lv.1 .. Lv.7
        MobEffectInstance cur = target.getEffect(WolfBossMod.HELLFIRE_MARK.get());
        if (cur != null && cur.getAmplifier() > amp) {
            return;
        }
        target.addEffect(new MobEffectInstance(WolfBossMod.HELLFIRE_MARK.get(), 1200, amp, false, true, true));
    }

    public void unleashFrillCurse(ServerLevel sl) {
        this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.2F, 0.56F);
        this.playSound(SoundEvents.BLAZE_SHOOT, 2.4F, 0.55F);
        WolfBossNetwork.sendShakeNearby(sl, this.position(), 56.0D, 2.8F, 22);
        float[] rgb = getPhaseRgb(this.tickCount);
        DustParticleOptions frillDust = new DustParticleOptions(new Vector3f(rgb[0], rgb[1], rgb[2]), 2.5F);
        for (int i = 0; i < 40; i++) {
            double a = (i / 40.0D) * Math.PI * 2.0D;
            double rx = this.getX() + Math.cos(a) * 14.0D;
            double rz = this.getZ() + Math.sin(a) * 14.0D;
            sl.sendParticles(frillDust, rx, this.getY() + 2.5D, rz, 3, 0.5D, 1.2D, 0.5D, 0.06D);
            sl.sendParticles(ParticleTypes.FLAME, rx, this.getY() + 1.5D, rz, 3, 0.4D, 0.8D, 0.4D, 0.08D);
        }
        AABB box = this.getBoundingBox().inflate(16.0D, 8.0D, 16.0D);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box, e ->
                e != this && !(e instanceof HellBlazeEntity) && e.isAlive());
        for (LivingEntity t : targets) {
            applyHellfireMark(t);
            t.hurt(this.damageSources().mobAttack(this), 35.0F);
        }
    }

    public void unleashSkyLaunch(ServerLevel sl) {
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot()).normalize();
        Vec3 center = this.position().add(forward.scale(4.5D));
        this.playSound(SoundEvents.WITHER_SHOOT, 2.6F, 0.55F);
        this.playSound(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.65F);
        WolfBossNetwork.sendShakeNearby(sl, center, 48.0D, 2.6F, 18);

        AABB box = new AABB(center.x - 10.0D, center.y - 3.0D, center.z - 10.0D,
                center.x + 10.0D, center.y + 8.0D, center.z + 10.0D);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box, e ->
                e != this && !(e instanceof HellBlazeEntity) && e.isAlive());
        for (LivingEntity t : targets) {
            // 墜落の呪い (30x fall damage) + Blindness for 10s (200t) + ~20-block upward launch!
            t.addEffect(new MobEffectInstance(WolfBossMod.FALL_CURSE.get(), 200, 0, false, true, true));
            t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200, 0, false, true, true));
            t.hurt(this.damageSources().mobAttack(this), 45.0F);
            // vy = 2.05D lifts players & mobs roughly ~20 blocks vertically!
            t.setDeltaMovement(t.getDeltaMovement().x * 0.3D, 2.05D, t.getDeltaMovement().z * 0.3D);
            t.hurtMarked = true;
            sl.sendParticles(VIOLET_CURSE_DUST, t.getX(), t.getY() + 1.0D, t.getZ(), 30, 0.9D, 2.5D, 0.9D, 0.12D);
            sl.sendParticles(ParticleTypes.FLAME, t.getX(), t.getY() + 0.5D, t.getZ(), 20, 0.8D, 1.8D, 0.8D, 0.10D);
        }
    }

    public void castHellBreathTick(ServerLevel sl, boolean dealDamage) {
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot()).normalize();
        Vec3 mouth = this.position().add(forward.scale(5.0D)).add(0, 4.2D, 0);

        // Full 3D anti-air aiming toward current target (hits flying bosses & flying players!)
        Vec3 aimDir = forward.add(0, -0.14D, 0).normalize();
        LivingEntity curTarget = this.getTarget();
        if (curTarget != null && curTarget.isAlive()) {
            Vec3 targetCenter = curTarget.position().add(0, curTarget.getBbHeight() * 0.5D, 0);
            Vec3 toCur = targetCenter.subtract(mouth);
            if (toCur.lengthSqr() > 1.0e-4D) {
                aimDir = toCur.normalize();
            }
        }
        Vec3 worldUp = Math.abs(aimDir.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = aimDir.cross(worldUp).normalize();
        Vec3 up = right.cross(aimDir).normalize();

        // 3x ultra-dense 3D roaring inferno cone visuals (aims straight into the sky for flying foes!)
        for (int step = 1; step <= 20; step++) {
            double dist = step * 1.15D;
            double spread = 0.55D + step * 0.34D;
            for (int stream = 0; stream < 3; stream++) {
                Vec3 p = mouth.add(aimDir.scale(dist))
                        .add(right.scale((this.random.nextDouble() - 0.5D) * 2.0D * spread))
                        .add(up.scale((this.random.nextDouble() - 0.5D) * 1.6D * spread));
                sl.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 3, 0.45D, 0.45D, 0.45D, 0.10D);
            }
            if (step % 2 == 0) {
                Vec3 lp = mouth.add(aimDir.scale(dist))
                        .add(right.scale((this.random.nextDouble() - 0.5D) * 1.8D * spread))
                        .add(up.scale((this.random.nextDouble() - 0.5D) * 1.4D * spread));
                sl.sendParticles(ParticleTypes.LAVA, lp.x, lp.y, lp.z, 4, 0.55D, 0.55D, 0.55D, 0.06D);
                if (step % 4 == 0) {
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, lp.x, lp.y + 0.4D, lp.z, 2, 0.6D, 0.6D, 0.6D, 0.04D);
                }
            }
        }

        if (!dealDamage) return;

        this.playSound(SoundEvents.BLAZE_SHOOT, 2.4F, 0.52F);
        AABB coneBox = this.getBoundingBox().inflate(28.0D, 28.0D, 28.0D);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, coneBox, e ->
                e != this && !(e instanceof HellBlazeEntity) && e.isAlive());
        for (LivingEntity t : targets) {
            Vec3 tCenter = t.position().add(0, t.getBbHeight() * 0.5D, 0);
            Vec3 toFromMouth = tCenter.subtract(mouth);
            double dist3d = toFromMouth.length();
            if (dist3d > 24.5D) continue;
            boolean closeBody = t.distanceToSqr(this) <= 6.0D * 6.0D;
            boolean in3dCone = closeBody || dist3d <= 5.0D
                    || (dist3d > 1.0e-4D && toFromMouth.normalize().dot(aimDir) >= 0.45D);
            if (in3dCone) {
                // Vanilla Fire Resistance cleanly negates Hell Breath (creating a counter-attack opening!)
                if (!t.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                    t.invulnerableTime = 0;
                    t.hurt(this.damageSources().onFire(), 1000.0F);
                    t.setSecondsOnFire(8);
                }
            }
        }
    }

    public int dealAreaHit(Vec3 center, double radius, float damage, @Nullable Set<UUID> alreadyHit) {
        AABB box = new AABB(
                center.x - radius, center.y - 3.0D, center.z - radius,
                center.x + radius, center.y + 6.5D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e != this && !(e instanceof HellBlazeEntity) && e.isAlive()
                        && (alreadyHit == null || !alreadyHit.contains(e.getUUID()))
                        && e.distanceToSqr(center) <= radius * radius);
        int hitCount = 0;
        for (LivingEntity target : targets) {
            if (target.hurt(this.damageSources().mobAttack(this), damage)) {
                hitCount++;
                if (alreadyHit != null) alreadyHit.add(target.getUUID());
                if (!target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                    target.setSecondsOnFire(5);
                }
                Vec3 push = target.position().subtract(this.position());
                push = new Vec3(push.x, 0, push.z);
                if (push.lengthSqr() > 1.0e-4D) {
                    push = push.normalize().scale(0.9D);
                    target.push(push.x, 0.38D, push.z);
                }
            }
        }
        return hitCount;
    }

    public void summonHellBlazes(ServerLevel sl, int count) {
        List<HellBlazeEntity> existing = sl.getEntitiesOfClass(
                HellBlazeEntity.class, this.getBoundingBox().inflate(84.0D),
                m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
        int toSpawn = Math.min(count, MAX_MINIONS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double a = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(a) * 7.5D;
            double sz = this.getZ() + Math.sin(a) * 7.5D;
            HellBlazeEntity blaze = WolfBossMod.HELL_BLAZE.get().create(sl);
            if (blaze != null) {
                blaze.moveTo(sx, this.getY() + 2.5D, sz, this.getYRot(), 0.0F);
                blaze.setBossUuid(this.getUUID());
                if (this.getTarget() != null) {
                    blaze.setTarget(this.getTarget());
                }
                sl.addFreshEntity(blaze);
                sl.sendParticles(ParticleTypes.FLAME, sx, this.getY() + 2.5D, sz, 18, 0.6D, 0.6D, 0.6D, 0.06D);
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        this.setNoGravity(false);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            List<HellBlazeEntity> minions = sl.getEntitiesOfClass(
                    HellBlazeEntity.class, this.getBoundingBox().inflate(110.0D),
                    m -> this.getUUID().equals(m.getBossUuid()) && m.isAlive());
            for (HellBlazeEntity m : minions) {
                sl.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + 1.0D, m.getZ(), 14, 0.5D, 0.6D, 0.5D, 0.05D);
                m.discard();
            }
            // Drop 7 Shulker Boxes (4 Red + 3 Black) packed 27 x 64 with 地獄森の王の至高クッキー!
            for (int i = 0; i < 7; i++) {
                this.spawnAtLocation(createFullCookieShulkerBox(i < 4));
            }
        }
    }

    private ItemStack createFullCookieShulkerBox(boolean red) {
        ItemStack shulker = new ItemStack(red ? Items.RED_SHULKER_BOX : Items.BLACK_SHULKER_BOX);
        shulker.setHoverName(Component.translatable("item.wolfboss.hell_dragon_cookie_box")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        CompoundTag blockEntityTag = new CompoundTag();
        ListTag items = new ListTag();
        for (int slot = 0; slot < 27; slot++) {
            CompoundTag slotTag = new CompoundTag();
            slotTag.putByte("Slot", (byte) slot);
            new ItemStack(WolfBossMod.HELL_DRAGON_COOKIE.get(), 64).save(slotTag);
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
        return SoundEvents.ENDER_DRAGON_GROWL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.56F;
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

    private PlayState animationPredicate(AnimationState<ErimakiDragonEntity> state) {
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
            case ACTION_BITE -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(BITE_ANIM);
            }
            case ACTION_SKY_LAUNCH -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(SKY_LAUNCH_ANIM);
            }
            case ACTION_TAIL_WHIP -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(TAIL_WHIP_ANIM);
            }
            case ACTION_WING_GUST -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(WING_GUST_ANIM);
            }
            case ACTION_FRILL_THREAT -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(FRILL_ANIM);
            }
            case ACTION_HELL_BREATH_WARN -> {
                state.getController().setAnimationSpeed(1.0D);
                return state.setAndContinue(BREATH_CHARGE_ANIM);
            }
            case ACTION_FLY_FIREBALLS -> {
                state.getController().setAnimationSpeed(1.15D);
                return state.setAndContinue(FLY_FIREBALL_ANIM);
            }
            case ACTION_HELL_BREATH_ACTIVE -> {
                state.getController().setAnimationSpeed(1.0D);
                if (this.isBreathWalking() || state.isMoving()) {
                    return state.setAndContinue(BREATH_WALK_LOOP_ANIM);
                }
                return state.setAndContinue(BREATH_HOLD_LOOP_ANIM);
            }
            case ACTION_CHARGE -> {
                state.getController().setAnimationSpeed(1.15D);
                return state.setAndContinue(CHARGE_ANIM);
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

    // ==================== AGGRESSIVE FINAL-BOSS COMBAT AI ====================
    private static class ErimakiCombatGoal extends Goal {
        private final ErimakiDragonEntity boss;
        private int currentAction = ACTION_NONE;
        private int actionTimer = 0;
        private int actionDuration = 0;
        private int cooldown = 8;
        private double baseGroundY = 0.0D;
        private Vec3 chargeDir = Vec3.ZERO;
        private final Set<UUID> hitSet = new HashSet<>();

        public ErimakiCombatGoal(ErimakiDragonEntity boss) {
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
            boss.setNoGravity(false);
            boss.setActionState(ACTION_NONE);
            boss.setBreathWalking(false);
            boss.setAttackFacingLocked(false);
            boss.getNavigation().stop();
        }

        private void startAction(int action, int duration) {
            this.currentAction = action;
            this.actionTimer = 0;
            this.actionDuration = duration;
            this.hitSet.clear();
            boss.setActionState(action);
        }

        private void finishAction(int nextCooldown) {
            this.currentAction = ACTION_NONE;
            this.actionTimer = 0;
            this.actionDuration = 0;
            this.cooldown = nextCooldown;
            boss.setNoGravity(false);
            boss.setActionState(ACTION_NONE);
            boss.setBreathWalking(false);
            boss.setAttackFacingLocked(false);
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
            if (dist > 7.0D) {
                boss.getNavigation().moveTo(target, 1.18D);
            } else {
                boss.getNavigation().stop();
            }

            if (this.cooldown <= 0) {
                pickNextAction(sl, target, dist);
            }
        }

        private void pickNextAction(ServerLevel sl, LivingEntity target, double dist) {
            // Summon up to 10 rapid-fire Blazes when low
            if (boss.summonCooldown <= 0) {
                List<HellBlazeEntity> blazes = sl.getEntitiesOfClass(
                        HellBlazeEntity.class, boss.getBoundingBox().inflate(84.0D),
                        m -> boss.getUUID().equals(m.getBossUuid()) && m.isAlive());
                if (blazes.size() < 4 && boss.random.nextFloat() < 0.45F) {
                    startAction(ACTION_FRILL_THREAT, 60);
                    boss.summonCooldown = 300;
                    return;
                }
            }

            float roll = boss.random.nextFloat();

            // Hell Breath (no special cooldown! Intense final-boss pressure)
            if (roll < 0.16F) {
                startAction(ACTION_HELL_BREATH_WARN, 480); // 80t warn + 400t (20s) breath
                return;
            }

            // Fly up & launch 10 Power-20 Fireballs!
            if (roll < 0.34F) {
                this.baseGroundY = boss.getY();
                boss.setNoGravity(true);
                startAction(ACTION_FLY_FIREBALLS, 150);
                boss.playSound(SoundEvents.ENDER_DRAGON_FLAP, 2.8F, 0.75F);
                return;
            }

            // Sky Launch (30x fall damage + Blindness 10s + ~20B upward launch)
            if (dist <= 13.0D && roll < 0.46F) {
                startAction(ACTION_SKY_LAUNCH, 30);
                return;
            }

            // Tail Whip (360-degree sweeping fire tail attack!)
            if (dist <= 10.5D && roll < 0.58F) {
                startAction(ACTION_TAIL_WHIP, 30);
                return;
            }

            // Wing Gust (fiery shockwave cone from giant wings!)
            if (dist <= 14.0D && roll < 0.70F) {
                startAction(ACTION_WING_GUST, 30);
                return;
            }

            // Frill Threat (50x*Lv fire vulnerability for 1m)
            if (roll < 0.80F) {
                startAction(ACTION_FRILL_THREAT, 60);
                return;
            }

            // Ferocious Charge (distance closer or fierce ram)
            if (dist > 9.5D || roll < 0.90F) {
                startAction(ACTION_CHARGE, 38);
                Vec3 d = target.position().subtract(boss.position());
                d = new Vec3(d.x, 0, d.z);
                this.chargeDir = d.lengthSqr() > 1.0e-4D ? d.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
                boss.faceDirection(this.chargeDir);
                boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 2.6F, 0.62F);
                return;
            }

            // Fierce Bite (70 base dmg)
            startAction(ACTION_BITE, 30);
        }

        private void tickCurrentAction(ServerLevel sl, LivingEntity target) {
            this.actionTimer++;
            Vec3 forward = Vec3.directionFromRotation(0, boss.getYRot()).normalize();

            switch (this.currentAction) {
                case ACTION_BITE -> {
                    if (boss.distanceTo(target) > 6.5D) {
                        boss.getNavigation().moveTo(target, 1.1D);
                    } else {
                        boss.getNavigation().stop();
                    }
                                        // bite (30t): jaw snaps shut at tick 12..14 -> hit at tick 12!
                    if (this.actionTimer == 12) {
                        Vec3 hitPos = boss.position().add(forward.scale(5.2D)).add(0, 2.4D, 0);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.6F, 0.58F);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 2.0F, 0.72F);
                        sl.sendParticles(ParticleTypes.FLAME, hitPos.x, hitPos.y, hitPos.z, 35, 1.6D, 1.0D, 1.6D, 0.12D);
                        sl.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 26, 1.5D, 1.0D, 1.5D, 0.16D);
                        WolfBossNetwork.sendShakeNearby(sl, hitPos, 32.0D, 1.6F, 8);
                        boss.dealAreaHit(hitPos, 6.2D, 70.0F, null);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(8);
                }

                case ACTION_CHARGE -> {
                    boss.getNavigation().stop();
                    if (this.actionTimer <= 16) {
                        Vec3 toT = target.position().subtract(boss.position());
                        toT = new Vec3(toT.x, 0, toT.z);
                        if (toT.lengthSqr() > 1.0e-4D) {
                            this.chargeDir = this.chargeDir.scale(0.80D).add(toT.normalize().scale(0.20D)).normalize();
                        }
                    }
                    boss.faceDirection(this.chargeDir);
                    boss.setDeltaMovement(this.chargeDir.x * 0.95D, boss.getDeltaMovement().y, this.chargeDir.z * 0.95D);
                    if (this.actionTimer % 2 == 0) {
                        sl.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 1.4D, boss.getZ(), 14, 2.2D, 0.8D, 2.2D, 0.08D);
                    }
                    int hits = boss.dealAreaHit(boss.position().add(this.chargeDir.scale(3.4D)), 5.6D, 70.0F, this.hitSet);
                    if (hits > 0) {
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.6F, 0.60F);
                        WolfBossNetwork.sendShakeNearby(sl, boss.position(), 40.0D, 2.4F, 12);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(10);
                }

                case ACTION_FRILL_THREAT -> {
                    boss.getNavigation().stop();
                    // frill_threat (60t): frill flares wide open at tick 21!
                    if (this.actionTimer == 21) {
                        boss.unleashFrillCurse(sl);
                        boss.summonHellBlazes(sl, MAX_MINIONS);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(10);
                }

                case ACTION_SKY_LAUNCH -> {
                    boss.getNavigation().stop();
                    if (this.actionTimer == 12) {
                        boss.unleashSkyLaunch(sl);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(10);
                }

                case ACTION_FLY_FIREBALLS -> {
                    boss.getNavigation().stop();
                    boss.setNoGravity(true);
                    if (this.actionTimer % 16 == 0) {
                        boss.playSound(SoundEvents.ENDER_DRAGON_FLAP, 2.6F, 0.78F);
                    }
                    double desiredY = Math.max(this.baseGroundY, target.getY()) + 9.0D;
                    if (this.actionTimer <= 25) {
                        // Ascend to ~9 blocks in the air
                        double dy = Mth.clamp((desiredY - boss.getY()) * 0.16D, 0.15D, 0.65D);
                        boss.setDeltaMovement(0, dy, 0);
                    } else if (this.actionTimer <= 125) {
                        // Hover & fire 10 Power-20 non-griefing Fireballs (every 10 ticks!)
                        double dy = Mth.clamp((desiredY - boss.getY()) * 0.12D, -0.25D, 0.25D);
                        boss.setDeltaMovement(0, dy, 0);
                        if ((this.actionTimer - 26) % 10 == 0) {
                            Vec3 origin = boss.position().add(forward.scale(4.8D)).add(0, 3.6D, 0);
                            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5D, 0).subtract(origin);
                            if (aim.lengthSqr() < 1.0e-4D) aim = forward;
                            sl.addFreshEntity(HellFireballEntity.createDragonPower20(sl, boss, origin, aim, 70.0F));
                            boss.playSound(SoundEvents.GHAST_SHOOT, 3.0F, 0.58F);
                            boss.playSound(SoundEvents.BLAZE_SHOOT, 2.4F, 0.52F);
                            sl.sendParticles(ParticleTypes.FLAME, origin.x, origin.y, origin.z, 26, 0.8D, 0.8D, 0.8D, 0.10D);
                        }
                    } else {
                        // Descend cleanly back to ground
                        boss.setNoGravity(false);
                        boss.setDeltaMovement(0, -0.45D, 0);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(10);
                }

                case ACTION_HELL_BREATH_WARN -> {
                    // 4.0s (80t) telegraph -> 20.0s (400t) chasing Hell Breath (1000 fire dmg / 0.5s)!
                    if (this.actionTimer <= 80) {
                        boss.getNavigation().stop();
                        sl.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 3.6D, boss.getZ(), 90, 4.2D, 3.0D, 4.2D, 0.12D);
                        sl.sendParticles(ParticleTypes.LAVA, boss.getX(), boss.getY() + 3.8D, boss.getZ(), 30, 3.4D, 2.4D, 3.4D, 0.08D);
                        if (this.actionTimer == 1 || this.actionTimer == 40) {
                            boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.6F, 0.48F);
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 64.0D, 2.4F, 16);
                        }
                        if (this.actionTimer == 1 || this.actionTimer % 20 == 0) {
                            int sec = Math.max(1, (80 - this.actionTimer + 19) / 20);
                            Component warn = Component.translatable("message.wolfboss.erimaki_breath_warning", sec)
                                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
                            for (ServerPlayer sp : sl.players()) {
                                if (sp.distanceToSqr(boss) <= 68.0D * 68.0D) {
                                    sp.displayClientMessage(warn, true);
                                }
                            }
                        }
                    } else {
                        if (this.actionTimer == 81) {
                            boss.setActionState(ACTION_HELL_BREATH_ACTIVE);
                            boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.8F, 0.45F);
                        }
                        // Chase target while breathing!
                        double dist = boss.distanceTo(target);
                        boolean walking = dist > 5.5D;
                        boss.setBreathWalking(walking);
                        if (walking) {
                            boss.getNavigation().moveTo(target, 1.12D);
                        } else {
                            boss.getNavigation().stop();
                        }
                        boolean dealDmg = ((this.actionTimer - 81) % 10 == 0); // Every 0.5s (10 ticks) = 1000 fire dmg!
                        boss.castHellBreathTick(sl, dealDmg);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(8);
                }

                case ACTION_TAIL_WHIP -> {
                    boss.getNavigation().stop();
                    if (this.actionTimer == 13) {
                        boss.playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 0.55F);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.6F, 0.55F);
                        WolfBossNetwork.sendShakeNearby(sl, boss.position(), 40.0D, 2.2F, 12);
                        for (int i = 0; i < 36; i++) {
                            double a = (i / 36.0D) * Math.PI * 2.0D;
                            double rx = boss.getX() + Math.cos(a) * 8.5D;
                            double rz = boss.getZ() + Math.sin(a) * 8.5D;
                            sl.sendParticles(ParticleTypes.FLAME, rx, boss.getY() + 1.6D, rz, 4, 0.5D, 0.5D, 0.5D, 0.10D);
                            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, rx, boss.getY() + 1.8D, rz, 1, 0.2D, 0.2D, 0.2D, 0.0D);
                        }
                        boss.dealAreaHit(boss.position(), 9.2D, 70.0F, null);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(8);
                }

                case ACTION_WING_GUST -> {
                    boss.getNavigation().stop();
                    if (this.actionTimer == 13) {
                        Vec3 blastPos = boss.position().add(forward.scale(6.0D)).add(0, 2.2D, 0);
                        boss.playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.4F, 0.48F);
                        boss.playSound(SoundEvents.BLAZE_SHOOT, 2.6F, 0.50F);
                        WolfBossNetwork.sendShakeNearby(sl, blastPos, 48.0D, 2.6F, 14);
                        sl.sendParticles(ParticleTypes.FLAME, blastPos.x, blastPos.y, blastPos.z, 90, 4.5D, 2.0D, 4.5D, 0.18D);
                        sl.sendParticles(ParticleTypes.LAVA, blastPos.x, blastPos.y, blastPos.z, 30, 3.8D, 1.8D, 3.8D, 0.12D);
                        sl.sendParticles(ParticleTypes.CLOUD, blastPos.x, blastPos.y, blastPos.z, 40, 4.2D, 1.5D, 4.2D, 0.15D);
                        boss.dealAreaHit(blastPos, 8.8D, 70.0F, null);
                    }
                    if (this.actionTimer >= this.actionDuration) finishAction(8);
                }

                default -> finishAction(10);
            }
        }
    }
}
