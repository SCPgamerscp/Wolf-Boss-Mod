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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;
import java.util.UUID;

public class HolyOrbEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_GOLDEN =
            SynchedEntityData.defineId(HolyOrbEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid;
    private UUID targetUuid;
    private LivingEntity ownerCache;
    private float damage = 18.0F;
    private int maxLife = 65;

    public HolyOrbEntity(EntityType<? extends HolyOrbEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static HolyOrbEntity create(Level level, LivingEntity owner, LivingEntity target, Vec3 dir, float damage, boolean golden) {
        HolyOrbEntity orb = new HolyOrbEntity(WolfBossMod.HOLY_ORB.get(), level);
        orb.ownerUuid = owner.getUUID();
        orb.ownerCache = owner;
        orb.targetUuid = target != null ? target.getUUID() : null;
        orb.damage = damage;
        orb.setGolden(golden);
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        orb.setPos(owner.getX() + norm.x * 1.6D, owner.getY() + owner.getBbHeight() * 0.72D, owner.getZ() + norm.z * 1.6D);
        orb.setDeltaMovement(norm.scale(0.92D));
        return orb;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_GOLDEN, false);
    }

    public boolean isGolden() {
        return this.entityData.get(DATA_GOLDEN);
    }

    public void setGolden(boolean golden) {
        this.entityData.set(DATA_GOLDEN, golden);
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
        if (!this.level().isClientSide && this.targetUuid != null && this.level() instanceof ServerLevel sl) {
            Entity t = sl.getEntity(this.targetUuid);
            if (t instanceof LivingEntity le && le.isAlive()) {
                Vec3 desired = le.position().add(0, le.getBbHeight() * 0.5D, 0).subtract(this.position()).normalize().scale(0.95D);
                Vec3 cur = this.getDeltaMovement();
                this.setDeltaMovement(cur.scale(0.84D).add(desired.scale(0.16D)));
            }
        }

        Vec3 mov = this.getDeltaMovement();
        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);

        if (this.level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                this.level().addParticle(
                        this.isGolden() ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.6D,
                        this.getY() + (this.random.nextDouble() - 0.5D) * 0.6D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.6D,
                        0.0D, 0.02D, 0.0D);
            }
        } else {
            LivingEntity owner = this.getOwner();
            AABB box = this.getBoundingBox().inflate(0.55D);
            List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, box, e -> {
                if (!e.isAlive() || e == owner) return false;
                if (owner instanceof DeerKingEntity && e instanceof DeerMinionEntity) return false;
                return true;
            });
            if (!hits.isEmpty()) {
                for (LivingEntity target : hits) {
                    target.hurt(owner != null ? this.damageSources().indirectMagic(this, owner) : this.damageSources().magic(), this.damage);
                }
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 1, 0, 0, 0, 0);
                }
                this.discard();
                return;
            }
            if (this.tickCount >= this.maxLife) {
                this.discard();
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.hasUUID("Target")) this.targetUuid = tag.getUUID("Target");
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.contains("Golden")) this.setGolden(tag.getBoolean("Golden"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        if (this.targetUuid != null) tag.putUUID("Target", this.targetUuid);
        tag.putFloat("Damage", this.damage);
        tag.putBoolean("Golden", this.isGolden());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
