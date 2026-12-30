package com.wolfboss.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 冥府の鎖 (Soul Chain Entity):
 * Binds a target entity in place for up to 4.5s (90 ticks).
 * Has 25 HP so players or mobs can attack and shatter it to break free early!
 */
public class SoulChainEntity extends Mob {
    private static final EntityDataAccessor<Integer> DATA_TARGET_ID =
            SynchedEntityData.defineId(SoulChainEntity.class, EntityDataSerializers.INT);

    private UUID targetUuid;
    private UUID bossUuid;
    private int lifeTicks = 0;
    private static final int MAX_LIFE_TICKS = 90; // 4.5 seconds

    public SoulChainEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 25.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, 0.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_TARGET_ID, -1);
    }

    public void bindTarget(LivingEntity target, @Nullable LivingEntity boss) {
        this.targetUuid = target.getUUID();
        this.entityData.set(DATA_TARGET_ID, target.getId());
        if (boss != null) {
            this.bossUuid = boss.getUUID();
        }
    }

    public int getBoundTargetId() {
        return this.entityData.get(DATA_TARGET_ID);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Immune to owner Gravehound and its Wither Skeletons so they don't break their own chain
        Entity attacker = source.getEntity();
        if (attacker instanceof GravehoundEntity || attacker instanceof GravehoundWitherSkeletonEntity) {
            return false;
        }
        boolean res = super.hurt(source, amount);
        if (res && this.level() instanceof ServerLevel sl) {
            this.playSound(SoundEvents.CHAIN_BREAK, 1.2F, 1.1F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0D, this.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.03D);
        }
        return res;
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.level().isClientSide) return;

        this.lifeTicks++;
        if (this.lifeTicks >= MAX_LIFE_TICKS) {
            shatter();
            return;
        }

        if (this.level() instanceof ServerLevel sl) {
            // Check if owner boss died
            if (this.bossUuid != null) {
                Entity b = sl.getEntity(this.bossUuid);
                if (b == null || !b.isAlive()) {
                    shatter();
                    return;
                }
            }
            // Tether the bound target
            Entity targetEnt = this.targetUuid != null ? sl.getEntity(this.targetUuid) : null;
            if (!(targetEnt instanceof LivingEntity target) || !target.isAlive()) {
                shatter();
                return;
            }
            this.entityData.set(DATA_TARGET_ID, target.getId());

            Vec3 anchor = this.position();
            Vec3 diff = anchor.subtract(target.position());
            double horizDist = Math.hypot(diff.x, diff.z);
            if (horizDist > 1.0D) {
                Vec3 pull = new Vec3(diff.x, 0.0D, diff.z).normalize().scale(Math.min(0.65D, horizDist * 0.38D));
                target.setDeltaMovement(pull.x, Math.min(0.05D, target.getDeltaMovement().y), pull.z);
                target.hurtMarked = true;
            } else {
                target.setDeltaMovement(target.getDeltaMovement().x * 0.2D, target.getDeltaMovement().y, target.getDeltaMovement().z * 0.2D);
                target.hurtMarked = true;
            }

            // Soul chain particles connecting anchor and target
            if (this.tickCount % 3 == 0) {
                Vec3 start = anchor.add(0, 1.1D, 0);
                Vec3 end = target.position().add(0, target.getBbHeight() * 0.5D, 0);
                for (int i = 0; i <= 5; i++) {
                    double t = i / 5.0D;
                    Vec3 p = start.lerp(end, t);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
                }
            }
        }
    }

    private void shatter() {
        if (this.level() instanceof ServerLevel sl) {
            this.playSound(SoundEvents.CHAIN_BREAK, 1.4F, 0.85F);
            sl.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0D, this.getZ(), 18, 0.5D, 0.7D, 0.5D, 0.05D);
        }
        this.discard();
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel sl) {
            this.playSound(SoundEvents.CHAIN_BREAK, 1.5F, 1.2F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0D, this.getZ(), 24, 0.5D, 0.7D, 0.5D, 0.08D);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("LifeTicks", this.lifeTicks);
        if (this.targetUuid != null) tag.putUUID("TargetUuid", this.targetUuid);
        if (this.bossUuid != null) tag.putUUID("BossUuid", this.bossUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.lifeTicks = tag.getInt("LifeTicks");
        if (tag.hasUUID("TargetUuid")) this.targetUuid = tag.getUUID("TargetUuid");
        if (tag.hasUUID("BossUuid")) this.bossUuid = tag.getUUID("BossUuid");
    }
}
