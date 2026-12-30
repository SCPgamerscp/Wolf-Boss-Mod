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

import java.util.List;
import java.util.UUID;

/**
 * 妖弾 (Touhou-style Lightweight Danmaku Orb):
 * - Dodgeable Touhou-style speed (~0.52 blocks/tick)
 * - 18-24 damage per hit with vanilla i-frames preserved
 * - Inflicts 大妖怪の毒 (8-12s) and 出血 (5s)
 * - Zero terrain destruction / zero fire; ultra-lightweight for 20 bullets/sec!
 */
public class YokaiDanmakuEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(YokaiDanmakuEntity.class, EntityDataSerializers.INT);

    private UUID ownerUuid;
    private float damage = 20.0F;
    private int life = 0;

    public YokaiDanmakuEntity(EntityType<? extends YokaiDanmakuEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static YokaiDanmakuEntity create(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float damage, int colorIndex) {
        YokaiDanmakuEntity orb = new YokaiDanmakuEntity(WolfBossMod.YOKAI_DANMAKU.get(), level);
        orb.setPos(origin.x, origin.y, origin.z);
        orb.ownerUuid = owner.getUUID();
        orb.damage = damage;
        orb.setColorIndex(colorIndex);
        // Dodgeable Touhou-style steady velocity (~0.52 blocks/tick)
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        orb.setDeltaMovement(norm.scale(0.52D));
        return orb;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_COLOR, 0);
    }

    public int getColorIndex() {
        return this.entityData.get(DATA_COLOR);
    }

    public void setColorIndex(int idx) {
        this.entityData.set(DATA_COLOR, Math.floorMod(idx, 5));
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 90) { // 4.5s lifetime keeps entity count super smooth
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);

        if (this.level().isClientSide) {
            if (this.tickCount % 4 == 0) {
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX(), this.getY() + 0.2D, this.getZ(), 0, 0, 0);
            }
            return;
        }

        // Stop cleanly on solid blocks (zero terrain destruction!)
        if (!this.level().getBlockState(this.blockPosition()).isAir()
                && this.level().getBlockState(this.blockPosition()).isSolidRender(this.level(), this.blockPosition())) {
            this.discard();
            return;
        }

        // Small Touhou-style hitbox for fair dodging!
        AABB hitBox = this.getBoundingBox().inflate(0.22D);
        List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, hitBox, e ->
                e.isAlive()
                        && !(e instanceof TaionEntity)
                        && !(e instanceof TaionMinionEntity)
                        && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID())));

        if (!hits.isEmpty()) {
            LivingEntity target = hits.get(0);
            LivingEntity owner = null;
            if (this.ownerUuid != null && this.level() instanceof ServerLevel sl) {
                Entity oe = sl.getEntity(this.ownerUuid);
                if (oe instanceof LivingEntity le) owner = le;
            }
            // Vanilla i-frames preserved!
            if (target.hurt(owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().magic(), this.damage)) {
                int poisonDur = 160 + this.random.nextInt(81); // 8-12s 大妖怪の毒
                target.addEffect(new MobEffectInstance(WolfBossMod.YOKAI_POISON.get(), poisonDur, 0, false, true, true));
                target.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 100, 1, false, true, true));
            }
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        this.setColorIndex(tag.getInt("Color"));
        this.life = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putFloat("Damage", this.damage);
        tag.putInt("Color", this.getColorIndex());
        tag.putInt("Life", this.life);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
