package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;
import java.util.UUID;

/**
 * 冥府弾 / 暗黒弾幕 (Soul Bolt / Dark Barrage projectile):
 * Zero terrain destruction, zero fire. Inflicts Wither V + Wither Rot / Flesh Decay / Violent Spin.
 */
public class SoulBoltEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_DARK =
            SynchedEntityData.defineId(SoulBoltEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(SoulBoltEntity.class, EntityDataSerializers.INT);

    private UUID ownerUuid;
    private float damage = 22.0F;
    private int life = 0;

    public SoulBoltEntity(EntityType<? extends SoulBoltEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    public static SoulBoltEntity create(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float damage, boolean dark, int phase) {
        SoulBoltEntity bolt = new SoulBoltEntity(WolfBossMod.SOUL_BOLT.get(), level);
        bolt.setPos(origin.x, origin.y, origin.z);
        bolt.ownerUuid = owner.getUUID();
        bolt.damage = damage;
        bolt.setDark(dark);
        bolt.setPhase(phase);
        double speed = dark ? 0.95D : 1.35D;
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        bolt.setDeltaMovement(norm.scale(speed));
        return bolt;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_DARK, false);
        this.entityData.define(DATA_PHASE, 1);
    }

    public boolean isDark() {
        return this.entityData.get(DATA_DARK);
    }

    public void setDark(boolean dark) {
        this.entityData.set(DATA_DARK, dark);
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, phase);
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 90) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);

        if (this.level().isClientSide) {
            this.level().addParticle(this.isDark() ? ParticleTypes.SMOKE : ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 0.3D, this.getZ(), 0.0D, 0.01D, 0.0D);
            return;
        }

        // Block collision check (zero terrain destruction!)
        if (!this.level().getBlockState(this.blockPosition()).isAir()
                && this.level().getBlockState(this.blockPosition()).isSolidRender(this.level(), this.blockPosition())) {
            impactParticles();
            this.discard();
            return;
        }

        LivingEntity owner = null;
        if (this.ownerUuid != null && this.level() instanceof ServerLevel sl) {
            Entity e = sl.getEntity(this.ownerUuid);
            if (e instanceof LivingEntity le) owner = le;
        }

        AABB hitBox = this.getBoundingBox().inflate(0.55D);
        List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, hitBox, e ->
                e.isAlive()
                        && !(e instanceof GravehoundEntity)
                        && !(e instanceof GravehoundWitherSkeletonEntity)
                        && !(e instanceof SoulChainEntity)
                        && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID())));

        if (!hits.isEmpty()) {
            LivingEntity target = hits.get(0);
            if (target.hurt(owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().magic(), this.damage)) {
                // Wither V (amp 4, 6s)
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 4, false, true, true));
                if (this.isDark()) {
                    // 暗黒弾幕: 猛回転 (6s) + 衰弱の腐敗 (7s)
                    target.addEffect(new MobEffectInstance(WolfBossMod.VIOLENT_SPIN.get(), 120, 0, false, true, true));
                    target.addEffect(new MobEffectInstance(WolfBossMod.WITHER_ROT.get(), 140, 0, false, true, true));
                } else {
                    // 冥府弾: 肉体腐敗 (7s) + 衰弱の腐敗 (7s)
                    target.addEffect(new MobEffectInstance(WolfBossMod.FLESH_DECAY.get(), 140, 0, false, true, true));
                    target.addEffect(new MobEffectInstance(WolfBossMod.WITHER_ROT.get(), 140, 0, false, true, true));
                }
            }
            impactParticles();
            this.discard();
        }
    }

    private void impactParticles() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(this.isDark() ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 0.3D, this.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.04D);
            this.playSound(SoundEvents.SOUL_ESCAPE, 1.0F, this.isDark() ? 0.65F : 1.1F);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        this.setDark(tag.getBoolean("Dark"));
        this.setPhase(Math.max(1, tag.getInt("Phase")));
        this.life = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putFloat("Damage", this.damage);
        tag.putBoolean("Dark", this.isDark());
        tag.putInt("Phase", this.getPhase());
        tag.putInt("Life", this.life);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
