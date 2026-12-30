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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class WolfShockwaveEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_CRIMSON =
            SynchedEntityData.defineId(WolfShockwaveEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid;
    private LivingEntity ownerCache;
    private float damage = 18.0F;
    private int maxLife = 36;
    private final Set<UUID> hitEntities = new HashSet<>();

    public WolfShockwaveEntity(EntityType<? extends WolfShockwaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static WolfShockwaveEntity create(Level level, LivingEntity owner, Vec3 dir, float damage, boolean crimson) {
        WolfShockwaveEntity wave = new WolfShockwaveEntity(WolfBossMod.WOLF_SHOCKWAVE.get(), level);
        wave.ownerUuid = owner.getUUID();
        wave.ownerCache = owner;
        wave.damage = damage;
        wave.setCrimson(crimson);
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        wave.setPos(owner.getX() + norm.x * 1.6D, owner.getY() + 0.6D, owner.getZ() + norm.z * 1.6D);
        wave.setDeltaMovement(norm.scale(1.15D));
        return wave;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_CRIMSON, true);
    }

    public boolean isCrimson() {
        return this.entityData.get(DATA_CRIMSON);
    }

    public void setCrimson(boolean crimson) {
        this.entityData.set(DATA_CRIMSON, crimson);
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

        if (this.level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                this.level().addParticle(
                        this.isCrimson() ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 1.4D,
                        this.getY() + this.random.nextDouble() * 0.8D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 1.4D,
                        0.0D, 0.04D, 0.0D);
            }
        } else {
            LivingEntity owner = this.getOwner();
            AABB box = this.getBoundingBox().inflate(0.6D);
            List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, box, e -> {
                if (!e.isAlive() || e == owner || this.hitEntities.contains(e.getUUID())) return false;
                if (owner instanceof WolfBossEntity && e instanceof PackWolfEntity) return false;
                if (owner instanceof TaionEntity && e instanceof TaionMinionEntity) return false;
                return true;
            });
            for (LivingEntity target : hits) {
                this.hitEntities.add(target.getUUID());
                if (target.hurt(owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().magic(), this.damage)) {
                    target.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 80, 0));
                    Vec3 push = mov.lengthSqr() > 1.0e-4D ? mov.normalize().scale(0.28D) : Vec3.ZERO;
                    target.push(push.x, 0.08D, push.z);
                }
            }
            if (this.tickCount >= this.maxLife) {
                this.discard();
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.contains("Crimson")) this.setCrimson(tag.getBoolean("Crimson"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putFloat("Damage", this.damage);
        tag.putBoolean("Crimson", this.isCrimson());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
