package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Dual-mode non-griefing fireball for 地獄の森の王エリマキドラゴン & 地獄森の業火ブレイズ:
 * - Huge mode (dragon): Power-20 non-griefing, non-fire-spreading explosion!
 * - Small mode (blaze): Lightweight, short-lived rapid-fire firebolt (5 shots/sec x 10 blazes = smooth FPS).
 */
public class HellFireballEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_HUGE =
            SynchedEntityData.defineId(HellFireballEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid;
    private LivingEntity ownerCache;
    private float damage = 12.0F;
    private int maxLife = 60;

    public HellFireballEntity(EntityType<? extends HellFireballEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static HellFireballEntity createDragonPower20(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float damage) {
        HellFireballEntity fb = new HellFireballEntity(WolfBossMod.HELL_FIREBALL.get(), level);
        fb.ownerUuid = owner.getUUID();
        fb.ownerCache = owner;
        fb.damage = damage;
        fb.maxLife = 90;
        fb.setHuge(true);
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        fb.setPos(origin.x, origin.y, origin.z);
        fb.setDeltaMovement(norm.scale(1.35D));
        return fb;
    }

    public static HellFireballEntity createBlazeBolt(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float damage) {
        HellFireballEntity fb = new HellFireballEntity(WolfBossMod.HELL_FIREBALL.get(), level);
        fb.ownerUuid = owner.getUUID();
        fb.ownerCache = owner;
        fb.damage = damage;
        fb.maxLife = 40; // Short lifetime for smooth performance at 50 shots/sec
        fb.setHuge(false);
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        fb.setPos(origin.x, origin.y, origin.z);
        fb.setDeltaMovement(norm.scale(1.15D));
        return fb;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_HUGE, true);
    }

    public boolean isHuge() {
        return this.entityData.get(DATA_HUGE);
    }

    public void setHuge(boolean huge) {
        this.entityData.set(DATA_HUGE, huge);
    }

    private LivingEntity getOwner() {
        if (this.ownerCache != null && !this.ownerCache.isRemoved()) return this.ownerCache;
        if (this.ownerUuid != null && this.level() instanceof ServerLevel sl) {
            Entity e = sl.getEntity(this.ownerUuid);
            if (e instanceof LivingEntity le) {
                this.ownerCache = le;
                return le;
            }
        }
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 mov = this.getDeltaMovement();
        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);

        boolean huge = this.isHuge();
        if (this.level().isClientSide) {
            if (huge) {
                this.level().addParticle(ParticleTypes.FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.9D,
                        this.getY() + (this.random.nextDouble() - 0.5D) * 0.9D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.9D,
                        0, 0.03D, 0);
                if (this.tickCount % 2 == 0) {
                    this.level().addParticle(ParticleTypes.LAVA, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
                }
            } else if (this.tickCount % 3 == 0) {
                // Lightweight particle trail for 50/sec blaze firebolts
                this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
            }
            return;
        }

        LivingEntity owner = this.getOwner();
        double inflate = huge ? 0.95D : 0.35D;
        AABB box = this.getBoundingBox().inflate(inflate);

        List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e.isAlive() && e != owner && !(e instanceof ErimakiDragonEntity) && !(e instanceof HellBlazeEntity));

        if (!hits.isEmpty()) {
            if (huge) {
                detonatePower20(owner);
            } else {
                for (LivingEntity target : hits) {
                    if (!target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                        target.invulnerableTime = 0;
                        target.hurt(this.damageSources().onFire(), this.damage);
                        target.setSecondsOnFire(4);
                    }
                }
            }
            this.discard();
            return;
        }

        // Solid block impact (zero terrain destruction, zero fire!)
        if (!this.level().getBlockState(this.blockPosition()).isAir() && this.tickCount > 2) {
            if (huge) {
                detonatePower20(owner);
            }
            this.discard();
            return;
        }

        if (this.tickCount >= this.maxLife) {
            if (huge) {
                detonatePower20(owner);
            }
            this.discard();
        }
    }

    private void detonatePower20(LivingEntity owner) {
        // Power 20 visual & knockback explosion with ZERO terrain destruction and ZERO fire spread!
        this.level().explode(
                owner != null ? owner : this,
                this.damageSources().explosion(this, owner),
                null,
                this.getX(), this.getY(), this.getZ(),
                20.0F,
                false,
                Level.ExplosionInteraction.NONE
        );
        this.level().playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 3.2F, 0.55F);

        double radius = 14.0D;
        AABB blastBox = new AABB(
                this.getX() - radius, this.getY() - 5.0D, this.getZ() - radius,
                this.getX() + radius, this.getY() + 8.0D, this.getZ() + radius);
        List<LivingEntity> victims = this.level().getEntitiesOfClass(LivingEntity.class, blastBox, e ->
                e.isAlive() && e != owner && !(e instanceof ErimakiDragonEntity) && !(e instanceof HellBlazeEntity)
                        && e.distanceToSqr(this.position()) <= radius * radius);
        for (LivingEntity v : victims) {
            double dist = Math.sqrt(v.distanceToSqr(this.position()));
            float falloff = (float) Math.max(0.35D, 1.0D - (dist / radius) * 0.65D);
            v.hurt(this.damageSources().explosion(this, owner), this.damage * falloff);
            if (!v.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                v.setSecondsOnFire(6);
            }
        }
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 3, 2.2D, 1.5D, 2.2D, 0.0D);
            sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 70, 4.5D, 3.0D, 4.5D, 0.16D);
            sl.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(), this.getZ(), 35, 3.5D, 2.5D, 3.5D, 0.12D);
            WolfBossNetwork.sendShakeNearby(sl, this.position(), 56.0D, 3.4F, 20);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.contains("Huge")) this.setHuge(tag.getBoolean("Huge"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putFloat("Damage", this.damage);
        tag.putBoolean("Huge", this.isHuge());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
