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
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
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
import java.util.List;

/**
 * 冥府の四頭犬 (Gravehound):
 * - Max HP 1024, Armor 30, Single-Hit Damage Cap 40, Attack ~22-26
 * - 4 Phases triggered whenever HP drops below 200:
 *     Phase 1 -> Phase 2: 20s regen at +40 HP/sec (2.0/tick), glow shifts to Purple
 *     Phase 2 -> Phase 3: 20s regen at +80 HP/sec (4.0/tick), glow shifts to Crimson
 *     Phase 3 -> Phase 4: 20s regen at +120 HP/sec (6.0/tick), glow shifts to Pale Blue-White
 *   Still takes damage normally during the 20s regen; attack damage & frequency stay constant across phases.
 * - 6 Attacks: 4-Head Soul Fire Breath, Soul Bolt Volley, Dark Barrage, Chain Bind (SoulChainEntity HP 25),
 *   4-Head Bite, Underworld Roar + summons up to 7 Enhanced Wither Skeletons.
 * - Inflicts Wither V, 衰弱の腐敗 (Wither x5), 肉体腐敗 (-60% speed & attack), 猛回転 (rapid spin).
 * - Drops a Purple Shulker Box containing 20 x 冥府の霊薬.
 * - Zero terrain destruction / zero fire; full Mob Battle support.
 */
public class GravehoundEntity extends Monster implements GeoEntity {
    public static final int ACTION_NONE = 0;
    public static final int ACTION_BITE = 1;
    public static final int ACTION_BREATH = 2;
    public static final int ACTION_VOLLEY = 3;
    public static final int ACTION_DARK_BARRAGE = 4;
    public static final int ACTION_CHAIN = 5;
    public static final int ACTION_ROAR = 6;

    private static final int MAX_WITHER_SKELETONS = 7;
    private static final float SINGLE_HIT_CAP = 40.0F;
    private static final float PHASE_TRIGGER_HP = 200.0F;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(GravehoundEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(GravehoundEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_TICKS =
            SynchedEntityData.defineId(GravehoundEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_SEQ =
            SynchedEntityData.defineId(GravehoundEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.gravehound.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.gravehound.walk");
    private static final RawAnimation ANIM_BITE = RawAnimation.begin().thenPlayAndHold("animation.gravehound.bite");
    private static final RawAnimation ANIM_BREATH = RawAnimation.begin().thenPlayAndHold("animation.gravehound.breath");
    private static final RawAnimation ANIM_VOLLEY = RawAnimation.begin().thenPlayAndHold("animation.gravehound.volley");
    private static final RawAnimation ANIM_CHAIN = RawAnimation.begin().thenPlayAndHold("animation.gravehound.chain");
    private static final RawAnimation ANIM_ROAR = RawAnimation.begin().thenPlayAndHold("animation.gravehound.roar");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.gravehound.death");
    private int phaseRoarTicks = 0;
    private int lastClientAnimSeq = -1;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.wolfboss.gravehound"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private int summonCooldown = 220;

    public GravehoundEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 240;
        this.setMaxUpStep(1.6F);
        this.setPersistenceRequired();
        this.bossEvent.setDarkenScreen(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024.0D)
                .add(Attributes.ARMOR, 30.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 12.0D)
                .add(Attributes.ATTACK_DAMAGE, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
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
        this.entityData.set(DATA_PHASE, Math.max(1, Math.min(4, phase)));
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
        this.goalSelector.addGoal(1, new GravehoundCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, GravehoundWitherSkeletonEntity.class, SoulChainEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }


    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.WITHER) || source.is(DamageTypes.FALL)) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof GravehoundWitherSkeletonEntity || attacker instanceof SoulChainEntity) {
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
    public MobType getMobType() {
        return MobType.UNDEAD;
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
        if (entity instanceof GravehoundWitherSkeletonEntity || entity instanceof SoulChainEntity) {
            return true;
        }
        return super.isAlliedTo(entity);
    }

    private void checkPhaseTransition() {
        int curPhase = this.getPhase();
        if (curPhase < 4 && this.getHealth() < PHASE_TRIGGER_HP && this.getPhaseRegenTicks() <= 0) {
            int nextPhase = curPhase + 1;
            this.setPhase(nextPhase);
            this.setPhaseRegenTicks(400); // 20 seconds = 400 ticks!
            this.setActionState(ACTION_ROAR);
            this.phaseRoarTicks = 38; // Exact 1.9s roar length!
            this.getNavigation().stop();
            updateBossBarForPhase(nextPhase);

            this.playSound(SoundEvents.WITHER_SPAWN, 2.6F, 0.72F + (nextPhase - 2) * 0.08F);
            if (this.level() instanceof ServerLevel sl) {
                String msgKey = "message.wolfboss.gravehound_phase" + nextPhase;
                ChatFormatting color = nextPhase == 2 ? ChatFormatting.LIGHT_PURPLE
                        : (nextPhase == 3 ? ChatFormatting.DARK_RED : ChatFormatting.AQUA);
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(this) <= 64.0D * 64.0D) {
                        sp.displayClientMessage(Component.translatable(msgKey).withStyle(color, ChatFormatting.BOLD), true);
                    }
                }
            }
        }
    }

    private void updateBossBarForPhase(int phase) {
        switch (phase) {
            case 2 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.gravehound.phase2"));
            }
            case 3 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.gravehound.phase3"));
            }
            case 4 -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.WHITE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.gravehound.phase4"));
            }
            default -> {
                this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
                this.bossEvent.setName(Component.translatable("entity.wolfboss.gravehound"));
            }
        }
    }


    private void faceCurrentTarget() {
        if (!this.isAlive() || this.hasEffect(WolfBossMod.STUN.get()) || this.attackFacingLocked) return;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4D) return;
        boolean breath = this.getActionState() == ACTION_BREATH;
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

        // Check phase trigger if HP is below 200 and not currently regenerating
        if (this.isAlive()) {
            checkPhaseTransition();
        }

        if (this.phaseRoarTicks > 0 && this.isAlive()) {
            this.phaseRoarTicks--;
            this.getNavigation().stop();
            // Tick 12 of 38-tick roar (phaseRoarTicks == 26): exact 0.60s rear-up & 4-jaw wide open peak!
            if (this.phaseRoarTicks == 26) {
                this.playSound(SoundEvents.WARDEN_ROAR, 2.6F, 0.82F);
                this.dealAreaAttack(this.position(), 10.0D, 24.0F, true, true, true);
                if (this.level() instanceof ServerLevel sl) {
                    WolfBossNetwork.sendShakeNearby(sl, this.position(), 48.0D, 2.4F, 24);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 2.0D, this.getZ(), 80, 2.5D, 2.0D, 2.5D, 0.10D);
                    sl.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 2.2D, this.getZ(), 50, 2.2D, 1.8D, 2.2D, 0.06D);
                    this.summonWitherSkeletons(sl, 2);
                }
            }
            if (this.phaseRoarTicks == 0 && this.getActionState() == ACTION_ROAR) {
                this.setActionState(ACTION_NONE);
            }
        }

        // 20-second phase resurrection regeneration (still damageable normally!)
        int regen = this.getPhaseRegenTicks();
        if (regen > 0 && this.isAlive()) {
            this.setPhaseRegenTicks(regen - 1);
            int p = this.getPhase();
            float healPerTick = (p == 2) ? 2.0F : (p == 3 ? 4.0F : 6.0F); // 40 / 80 / 120 HP per second
            this.heal(healPerTick);
            if (this.tickCount % 3 == 0 && this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX(), this.getY() + 1.8D, this.getZ(),
                        8, 1.8D, 1.4D, 1.8D, 0.04D);
                sl.sendParticles(ParticleTypes.HEART,
                        this.getX(), this.getY() + 3.2D, this.getZ(),
                        2, 1.2D, 0.5D, 1.2D, 0.02D);
            }
        }

        // Periodic Wither Skeleton summoning (up to 7 simultaneous)
        if (this.getTarget() != null && this.isAlive()) {
            if (this.summonCooldown > 0) {
                this.summonCooldown--;
            } else {
                this.summonCooldown = 340;
                if (this.level() instanceof ServerLevel sl) {
                    this.summonWitherSkeletons(sl, 2);
                }
            }
        }

        // Ambient underworld aura particles
        if (this.tickCount % 5 == 0 && this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SOUL,
                    this.getX(), this.getY() + 1.6D, this.getZ(),
                    3, 1.6D, 1.2D, 1.6D, 0.02D);
        }
    }

    public void summonWitherSkeletons(ServerLevel sl, int count) {
        List<GravehoundWitherSkeletonEntity> existing = sl.getEntitiesOfClass(
                GravehoundWitherSkeletonEntity.class, this.getBoundingBox().inflate(60.0D),
                w -> this.getUUID().equals(w.getBossUuid()) && w.isAlive());
        int toSpawn = Math.min(count, MAX_WITHER_SKELETONS - existing.size());
        for (int i = 0; i < toSpawn; i++) {
            double a = (i / (double) Math.max(1, toSpawn)) * Math.PI * 2.0D + this.random.nextDouble();
            double sx = this.getX() + Math.cos(a) * 5.0D;
            double sz = this.getZ() + Math.sin(a) * 5.0D;
            GravehoundWitherSkeletonEntity skel = WolfBossMod.GRAVEHOUND_WITHER_SKELETON.get().create(sl);
            if (skel != null) {
                skel.moveTo(sx, this.getY() + 0.4D, sz, this.getYRot(), 0.0F);
                skel.setBossUuid(this.getUUID());
                skel.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
                skel.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0.0F);
                skel.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 3, false, true, true));
                skel.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 300, 2, false, true, true));
                skel.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 6000, 9, false, true, true));
                if (this.getTarget() != null) {
                    skel.setTarget(this.getTarget());
                }
                sl.addFreshEntity(skel);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sx, this.getY() + 1.0D, sz, 18, 0.4D, 0.8D, 0.4D, 0.05D);
            }
        }
    }

    public void fireFourHeadVolley(LivingEntity target) {
        if (this.level().isClientSide) return;
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        double[][] offsets = {
                {-1.0, 2.8, 2.2},
                {1.0, 2.8, 2.2},
                {-1.3, 1.7, 2.4},
                {1.3, 1.7, 2.4}
        };
        for (double[] off : offsets) {
            Vec3 origin = this.position().add(right.scale(off[0])).add(0, off[1], 0).add(forward.scale(off[2]));
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5D, 0).subtract(origin)
                    .add((this.random.nextDouble() - 0.5D) * 0.6D, 0.0D, (this.random.nextDouble() - 0.5D) * 0.6D);
            this.level().addFreshEntity(SoulBoltEntity.create(this.level(), this, origin, aim, 22.0F, false, this.getPhase()));
        }
        this.playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.65F);
    }

    public void fireDarkBarrage() {
        if (this.level().isClientSide) return;
        int count = 12;
        for (int i = 0; i < count; i++) {
            double a = (i / (double) count) * Math.PI * 2.0D;
            Vec3 dir = new Vec3(Math.cos(a), -0.04D, Math.sin(a));
            Vec3 origin = this.position().add(Math.cos(a) * 2.2D, 2.1D, Math.sin(a) * 2.2D);
            this.level().addFreshEntity(SoulBoltEntity.create(this.level(), this, origin, dir, 22.0F, true, this.getPhase()));
        }
        this.playSound(SoundEvents.WITHER_SHOOT, 2.4F, 0.65F);
    }

    public void castSoulFlameBreath(ServerLevel sl) {
        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        // 4 heads spray soul fire flames forward in a cone up to 11 blocks!
        for (int h = 0; h < 4; h++) {
            double lat = (h % 2 == 0 ? -1.0D : 1.0D) * (h < 2 ? 0.9D : 1.2D);
            double yOff = h < 2 ? 2.7D : 1.7D;
            Vec3 headPos = this.position().add(right.scale(lat)).add(0, yOff, 0).add(forward.scale(2.3D));
            for (int step = 1; step <= 10; step++) {
                Vec3 p = headPos.add(forward.scale(step * 0.95D))
                        .add(right.scale((this.random.nextDouble() - 0.5D) * step * 0.35D));
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y - step * 0.10D, p.z, 2, 0.25D, 0.25D, 0.25D, 0.03D);
            }
        }
        AABB coneBox = this.getBoundingBox().inflate(11.0D, 4.0D, 11.0D);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, coneBox, e ->
                e != this && !(e instanceof GravehoundWitherSkeletonEntity) && !(e instanceof SoulChainEntity) && e.isAlive());
        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(this.position());
            double dist = toTarget.horizontalDistance();
            if (dist > 11.0D) continue;
            boolean pointBlank = dist <= 3.0D;
            Vec3 horiz = new Vec3(toTarget.x, 0, toTarget.z);
            boolean inCone = pointBlank || (horiz.lengthSqr() > 1.0e-4D && horiz.normalize().dot(forward) >= 0.42D);
            if (inCone) {
                if (target.hurt(this.damageSources().mobAttack(this), 24.0F)) {
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER, 140, 4, false, true, true));
                    target.addEffect(new MobEffectInstance(WolfBossMod.WITHER_ROT.get(), 160, 0, false, true, true));
                }
            }
        }
    }

    public void castChainBind(ServerLevel sl, LivingEntity target) {
        // Spawn a breakable SoulChainEntity (25 HP, 4.5s) at target's feet
        SoulChainEntity chain = WolfBossMod.SOUL_CHAIN.get().create(sl);
        if (chain != null) {
            chain.moveTo(target.getX(), target.getY(), target.getZ(), 0.0F, 0.0F);
            chain.bindTarget(target, this);
            sl.addFreshEntity(chain);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + 1.0D, target.getZ(), 26, 0.6D, 0.8D, 0.6D, 0.06D);
            this.playSound(SoundEvents.CHAIN_PLACE, 2.2F, 0.75F);
        }
        if (target.hurt(this.damageSources().mobAttack(this), 22.0F)) {
            target.addEffect(new MobEffectInstance(WolfBossMod.FLESH_DECAY.get(), 140, 0, false, true, true));
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 4, false, true, true));
        }
    }

    public void dealAreaAttack(Vec3 center, double radius, float damage, boolean applySpin, boolean applyDecay, boolean applyWitherRot) {
        AABB box = new AABB(
                center.x - radius, center.y - 2.0D, center.z - radius,
                center.x + radius, center.y + 5.0D, center.z + radius);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e != this && !(e instanceof GravehoundWitherSkeletonEntity) && !(e instanceof SoulChainEntity)
                        && e.isAlive() && e.distanceToSqr(center) <= radius * radius);
        for (LivingEntity target : targets) {
            if (target.hurt(this.damageSources().mobAttack(this), damage)) {
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 140, 4, false, true, true));
                if (applyWitherRot) {
                    target.addEffect(new MobEffectInstance(WolfBossMod.WITHER_ROT.get(), 160, 0, false, true, true));
                }
                if (applyDecay) {
                    target.addEffect(new MobEffectInstance(WolfBossMod.FLESH_DECAY.get(), 160, 0, false, true, true));
                }
                if (applySpin) {
                    target.addEffect(new MobEffectInstance(WolfBossMod.VIOLENT_SPIN.get(), 140, 0, false, true, true));
                }
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            // Auto-despawn all summoned Wither Skeletons and active Soul Chains
            List<GravehoundWitherSkeletonEntity> skels = sl.getEntitiesOfClass(
                    GravehoundWitherSkeletonEntity.class, this.getBoundingBox().inflate(80.0D),
                    w -> this.getUUID().equals(w.getBossUuid()) && w.isAlive());
            for (GravehoundWitherSkeletonEntity skel : skels) {
                sl.sendParticles(ParticleTypes.SOUL, skel.getX(), skel.getY() + 1.0D, skel.getZ(), 14, 0.4D, 0.7D, 0.4D, 0.04D);
                skel.discard();
            }
            // Drop Purple Shulker Box pre-filled with 20 x 冥府の霊薬!
            ItemStack shulker = createRewardShulkerBox();
            this.spawnAtLocation(shulker);
        }
    }

    private ItemStack createRewardShulkerBox() {
        ItemStack shulker = new ItemStack(Items.PURPLE_SHULKER_BOX);
        shulker.setHoverName(Component.translatable("item.wolfboss.underworld_elixir_box")
                .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        CompoundTag blockEntityTag = new CompoundTag();
        ListTag items = new ListTag();
        for (int slot = 0; slot < 20; slot++) {
            CompoundTag slotTag = new CompoundTag();
            slotTag.putByte("Slot", (byte) slot);
            new ItemStack(WolfBossMod.UNDERWORLD_ELIXIR.get(), 1).save(slotTag);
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
        int p = Math.max(1, Math.min(4, tag.getInt("Phase")));
        this.setPhase(p);
        this.setPhaseRegenTicks(tag.getInt("PhaseRegenTicks"));
        this.summonCooldown = tag.getInt("SummonCooldown");
        updateBossBarForPhase(p);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 1, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<GravehoundEntity> state) {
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
            case ACTION_BREATH -> state.setAndContinue(ANIM_BREATH);
            case ACTION_VOLLEY, ACTION_DARK_BARRAGE -> state.setAndContinue(ANIM_VOLLEY);
            case ACTION_CHAIN -> state.setAndContinue(ANIM_CHAIN);
            case ACTION_ROAR -> state.setAndContinue(ANIM_ROAR);
            default -> state.setAndContinue(state.isMoving() ? ANIM_WALK : ANIM_IDLE);
        };
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== COMBAT AI GOAL (Constant Power & Frequency Across Phases) ====================
    static class GravehoundCombatGoal extends Goal {
        private final GravehoundEntity boss;
        private int activeMove = ACTION_NONE;
        private int timer = 0;
        private int cooldown = 20;
        private boolean hitDone = false;

        GravehoundCombatGoal(GravehoundEntity boss) {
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
            boss.setAttackFacingLocked(false);
            if (boss.phaseRoarTicks <= 0) boss.setActionState(ACTION_NONE);
        }

        private void startMove(int move) {
            activeMove = move;
            timer = 0;
            hitDone = false;
            boss.getNavigation().stop();
            boss.setActionState(move);
        }

        private void finishMove(int cd) {
            activeMove = ACTION_NONE;
            timer = 0;
            hitDone = false;
            cooldown = cd;
            boss.setActionState(ACTION_NONE);
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive() || boss.phaseRoarTicks > 0 || boss.hasEffect(WolfBossMod.STUN.get())) {
                if (boss.phaseRoarTicks <= 0) finishMove(16);
                return;
            }
            if (!boss.isAttackFacingLocked() && activeMove != ACTION_BREATH) {
                boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            double dist = boss.distanceTo(target);

            if (activeMove == ACTION_NONE) {
                if (dist > 5.0D) {
                    boss.getNavigation().moveTo(target, 1.15D);
                } else {
                    boss.getNavigation().stop();
                }
                if (cooldown > 0) {
                    cooldown--;
                    return;
                }
                float roll = boss.getRandom().nextFloat();
                if (dist <= 6.2D && roll < 0.34F) {
                    startMove(ACTION_BITE);
                } else if (dist <= 11.0D && roll < 0.56F) {
                    startMove(ACTION_BREATH);
                } else if (roll < 0.72F) {
                    startMove(ACTION_VOLLEY);
                } else if (roll < 0.84F) {
                    startMove(ACTION_CHAIN);
                } else if (roll < 0.93F) {
                    startMove(ACTION_DARK_BARRAGE);
                } else {
                    startMove(ACTION_ROAR);
                }
                return;
            }

            boss.getNavigation().stop();
            timer++;
            switch (activeMove) {
                case ACTION_BITE -> {
                    if (timer == 1 && dist > 3.8D && dist <= 7.5D) {
                        Vec3 diff = target.position().subtract(boss.position()).multiply(1, 0, 1);
                        if (diff.lengthSqr() > 1.0e-4D) {
                            Vec3 step = diff.normalize().scale(0.38D);
                            boss.setDeltaMovement(step.x, boss.getDeltaMovement().y, step.z);
                        }
                    }
                    if (timer >= 5) boss.setAttackFacingLocked(true);
                    // bite (0.8s = 16t): max forward lunge at 0.40s (tick 8)!
                    if (!hitDone && timer == 8) {
                        hitDone = true;
                        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot()).scale(3.4D);
                        Vec3 hitPos = boss.position().add(fwd);
                        boss.dealAreaAttack(hitPos, 4.8D, 26.0F, false, false, true);
                        boss.playSound(SoundEvents.RAVAGER_ATTACK, 2.1F, 0.75F);
                        boss.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.6F, 0.85F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.CRIT, hitPos.x, boss.getY() + 1.8D, hitPos.z, 20, 1.1D, 0.7D, 1.1D, 0.14D);
                            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hitPos.x, boss.getY() + 1.7D, hitPos.z, 18, 1.0D, 0.6D, 1.0D, 0.08D);
                            WolfBossNetwork.sendShakeNearby(sl, hitPos, 24.0D, 0.9F, 6);
                        }
                    }
                    if (timer >= 16) finishMove(16);
                }
                case ACTION_BREATH -> {
                    // breath (1.7s = 34t): head sweeps 0.30s..1.40s (ticks 6..28)!
                    if (timer == 1) {
                        boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 2.0F, 0.65F);
                    }
                    if (timer >= 6 && timer <= 28 && (timer - 6) % 5 == 0 && boss.level() instanceof ServerLevel sl) {
                        boss.castSoulFlameBreath(sl);
                    }
                    if (timer >= 34) finishMove(22);
                }
                case ACTION_VOLLEY -> {
                    // volley (1.6s = 32t): recoil peaks at 0.50s (tick 10) & 1.10s (tick 22)!
                    if (timer == 10 || timer == 22) {
                        boss.fireFourHeadVolley(target);
                    }
                    if (timer >= 32) finishMove(20);
                }
                case ACTION_DARK_BARRAGE -> {
                    // volley (1.6s = 32t): recoil peaks at 0.50s (tick 10) & 1.10s (tick 22)!
                    if (timer == 10 || timer == 22) {
                        boss.fireDarkBarrage();
                    }
                    if (timer >= 32) finishMove(22);
                }
                case ACTION_CHAIN -> {
                    if (timer >= 7) boss.setAttackFacingLocked(true);
                    // chain (1.2s = 24t): ground slam at 0.60s (tick 12)!
                    if (!hitDone && timer == 12 && boss.level() instanceof ServerLevel sl) {
                        hitDone = true;
                        boss.castChainBind(sl, target);
                        boss.playSound(SoundEvents.ANVIL_LAND, 1.4F, 0.68F);
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 0.5D, boss.getZ(), 28, 2.0D, 0.3D, 2.0D, 0.08D);
                        WolfBossNetwork.sendShakeNearby(sl, boss.position(), 28.0D, 1.2F, 10);
                    }
                    if (timer >= 24) finishMove(20);
                }
                case ACTION_ROAR -> {
                    // roar (1.9s = 38t): rear-up & 4-jaw wide open peak at 0.60s (tick 12)!
                    if (!hitDone && timer == 12) {
                        hitDone = true;
                        boss.playSound(SoundEvents.WARDEN_ROAR, 2.6F, 0.75F);
                        boss.dealAreaAttack(boss.position(), 10.0D, 24.0F, true, true, true);
                        if (boss.level() instanceof ServerLevel sl) {
                            WolfBossNetwork.sendShakeNearby(sl, boss.position(), 40.0D, 1.8F, 18);
                            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 2.0D, boss.getZ(), 56, 3.0D, 1.8D, 3.0D, 0.09D);
                            boss.summonWitherSkeletons(sl, 2);
                        }
                    }
                    if (timer >= 38) finishMove(24);
                }
                default -> finishMove(18);
            }
        }
    }
}
