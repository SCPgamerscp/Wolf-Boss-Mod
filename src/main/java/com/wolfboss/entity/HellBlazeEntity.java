package com.wolfboss.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * 地獄森の業火ブレイズ (Inferno Blaze summoned by 地獄の森の王エリマキドラゴン):
 * - Rapid-fires 5 lightweight, non-griefing firebolts per second (every 4 ticks!)
 * - Permanent Resistance IV (amp 3)
 * - Friendly-fire immune with Erimaki Dragon & sibling Blazes
 * - Mob Battle target synced with Erimaki Dragon
 * - Auto-despawns when Erimaki Dragon dies
 */
public class HellBlazeEntity extends Blaze {
    private UUID bossUuid;

    public HellBlazeEntity(EntityType<? extends Blaze> type, Level level) {
        super(type, level);
        this.setCustomName(Component.translatable("entity.wolfboss.hell_blaze"));
        this.setCustomNameVisible(false);
    }

    public static AttributeSupplier.Builder createMinionAttributes() {
        return Blaze.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.FOLLOW_RANGE, 56.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new RapidFireGoal(this));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0D));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D, 0.0F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, ErimakiDragonEntity.class, HellBlazeEntity.class));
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
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;

        // Permanent Resistance IV (amp 3), <100 tick refresh, visible=true
        if (this.tickCount == 1 || this.tickCount % 40 == 0) {
            MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
            if (res == null || res.getDuration() < 100 || res.getAmplifier() < 3) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 3, false, true, true));
            }
        }

        // Sync target with Erimaki Dragon & auto-despawn when dragon dies
        if (this.bossUuid != null && this.level() instanceof ServerLevel sl) {
            Entity bossEnt = sl.getEntity(this.bossUuid);
            if (!(bossEnt instanceof ErimakiDragonEntity boss) || !boss.isAlive()) {
                sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 1.0D, this.getZ(), 14, 0.4D, 0.6D, 0.4D, 0.05D);
                this.discard();
                return;
            }
            LivingEntity bossTarget = boss.getTarget();
            if (bossTarget != null && bossTarget.isAlive()
                    && !(bossTarget instanceof ErimakiDragonEntity)
                    && !(bossTarget instanceof HellBlazeEntity)) {
                if (this.getTarget() != bossTarget) {
                    this.setTarget(bossTarget);
                }
            }
        }

        if (this.getTarget() instanceof ErimakiDragonEntity || this.getTarget() instanceof HellBlazeEntity) {
            this.setTarget(null);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            return false;
        }
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (attacker instanceof ErimakiDragonEntity || attacker instanceof HellBlazeEntity
                || attacker instanceof HellFireballEntity
                || direct instanceof ErimakiDragonEntity || direct instanceof HellBlazeEntity
                || direct instanceof HellFireballEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof ErimakiDragonEntity || entity instanceof HellBlazeEntity) {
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

    /**
     * Fires 5 lightweight non-griefing firebolts per second (every 4 ticks)!
     */
    private static class RapidFireGoal extends Goal {
        private final HellBlazeEntity blaze;
        private int fireTick = 0;

        public RapidFireGoal(HellBlazeEntity blaze) {
            this.blaze = blaze;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = blaze.getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = blaze.getTarget();
            if (target == null || !target.isAlive()) return;

            blaze.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double distSq = blaze.distanceToSqr(target);
            if (distSq > 256.0D) {
                blaze.getMoveControl().setWantedPosition(target.getX(), target.getY() + 2.5D, target.getZ(), 1.2D);
            }

            this.fireTick++;
            // 5 shots/sec = 1 shot every 4 ticks!
            if (this.fireTick % 4 == 0 && distSq <= 48.0D * 48.0D && blaze.level() instanceof ServerLevel sl) {
                Vec3 origin = blaze.position().add(0, blaze.getBbHeight() * 0.65D, 0);
                Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5D, 0).subtract(origin);
                if (aim.lengthSqr() > 1.0e-4D) {
                    aim = aim.normalize().add(
                            (blaze.random.nextDouble() - 0.5D) * 0.08D,
                            (blaze.random.nextDouble() - 0.5D) * 0.06D,
                            (blaze.random.nextDouble() - 0.5D) * 0.08D);
                    sl.addFreshEntity(HellFireballEntity.createBlazeBolt(sl, blaze, origin, aim, 6.0F));
                    if (this.fireTick % 12 == 0) {
                        blaze.playSound(SoundEvents.BLAZE_SHOOT, 0.55F, 1.15F + blaze.random.nextFloat() * 0.25F);
                    }
                }
            }
        }
    }
}
