package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.effect.StunEffect;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;
import java.util.UUID;

public class StormBoulderEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_PARRIED =
            SynchedEntityData.defineId(StormBoulderEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_STORMY =
            SynchedEntityData.defineId(StormBoulderEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid;
    private LivingEntity ownerCache;
    private float damage = 20.0F;
    private int maxLife = 80;

    public StormBoulderEntity(EntityType<? extends StormBoulderEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static StormBoulderEntity create(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float damage, boolean stormy) {
        StormBoulderEntity b = new StormBoulderEntity(WolfBossMod.STORM_BOULDER.get(), level);
        b.ownerUuid = owner.getUUID();
        b.ownerCache = owner;
        b.damage = damage;
        b.setStormy(stormy);
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        b.setPos(origin.x, origin.y, origin.z);
        b.setDeltaMovement(norm.scale(1.05D));
        return b;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PARRIED, false);
        this.entityData.define(DATA_STORMY, false);
    }

    public boolean isParried() {
        return this.entityData.get(DATA_PARRIED);
    }

    public void setParried(boolean parried) {
        this.entityData.set(DATA_PARRIED, parried);
    }

    public boolean isStormy() {
        return this.entityData.get(DATA_STORMY);
    }

    public void setStormy(boolean stormy) {
        this.entityData.set(DATA_STORMY, stormy);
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

        // If parried, home smoothly back toward BoarKing owner!
        if (!this.level().isClientSide && this.isParried()) {
            LivingEntity owner = this.getOwner();
            if (owner != null && owner.isAlive()) {
                Vec3 desired = owner.position().add(0, owner.getBbHeight() * 0.55D, 0)
                        .subtract(this.position()).normalize().scale(1.45D);
                mov = mov.scale(0.55D).add(desired.scale(0.45D));
                this.setDeltaMovement(mov);
            }
        } else {
            // Subtle gravity arc
            mov = mov.add(0, -0.012D, 0);
            this.setDeltaMovement(mov);
        }

        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);

        if (this.level().isClientSide) {
            this.level().addParticle(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                    this.getX() + (this.random.nextDouble() - 0.5D) * 0.9D,
                    this.getY() + (this.random.nextDouble() - 0.5D) * 0.9D,
                    this.getZ() + (this.random.nextDouble() - 0.5D) * 0.9D,
                    0, 0.03D, 0);
            if (this.isStormy() || this.isParried()) {
                this.level().addParticle(
                        this.isParried() ? ParticleTypes.CRIT : ParticleTypes.ELECTRIC_SPARK,
                        this.getX(), this.getY(), this.getZ(),
                        (this.random.nextDouble() - 0.5D) * 0.2D, 0.08D, (this.random.nextDouble() - 0.5D) * 0.2D);
            }
            return;
        }

        LivingEntity owner = this.getOwner();
        AABB box = this.getBoundingBox().inflate(0.65D);

        // If parried, check hit against BoarKing owner!
        if (this.isParried() && owner instanceof BoarKingEntity boar && boar.isAlive()) {
            if (boar.getBoundingBox().inflate(0.9D).intersects(box)) {
                boar.triggerParryStun();
                boar.hurt(this.damageSources().magic(), 45.0F);
                this.shatterParticles();
                this.discard();
                return;
            }
        }

        // Normal collision check against non-allied targets
        List<LivingEntity> hits = this.level().getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (!e.isAlive() || e == owner) return false;
            if (owner instanceof BoarKingEntity && e instanceof GuardHoglinEntity) return false;
            if (owner instanceof BearKingEntity && e instanceof BearKingPolarBearEntity) return false;
            return true;
        });

        if (!hits.isEmpty()) {
            for (LivingEntity target : hits) {
                // Shield Parry check! (Only when thrown by BoarKing and not yet parried)
                if (!this.isParried() && owner instanceof BoarKingEntity && target instanceof Player player && player.isBlocking()) {
                    this.setParried(true);
                    this.tickCount = 0; // Reset lifetime for return flight
                    Vec3 reflect = owner.position().add(0, owner.getBbHeight() * 0.55D, 0)
                            .subtract(this.position()).normalize().scale(1.45D);
                    this.setDeltaMovement(reflect);
                    this.level().playSound(null, player.blockPosition(), WolfBossMod.PARRY_CLANG.get(), SoundSource.PLAYERS, 2.0F, 1.0F);
                    BossAdvancementHelper.grant(player, "parry_storm_boulder");
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 1, 0, 0, 0, 0);
                        sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 18, 0.5D, 0.5D, 0.5D, 0.2D);
                    }
                    return;
                }

                // Direct hit
                if (target.hurt(owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().magic(), this.damage)) {
                    Vec3 push = mov.multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize().scale(0.45D);
                        target.push(push.x, 0.22D, push.z);
                    }
                    // Hammer rock-throw inflicts 1.5s stun; BoarKing boulder inflicts 1.0s stun
                    if (owner instanceof Player) {
                        StunEffect.applyStun(target, 30, true);
                    } else if (owner instanceof BoarKingEntity) {
                        StunEffect.applyStun(target, 20, false);
                    } else if (owner instanceof BearKingEntity bear) {
                        bear.applyLethalBleeding(target);
                    }
                }
            }
            if (owner instanceof BearKingEntity bear) {
                bear.dealAreaHit(this.position(), 4.8D, this.damage * 0.75F, false, false, null);
            }
            this.shatterParticles();
            this.discard();
            return;
        }

        // Ground impact (zero terrain destruction!)
        if (!this.level().getBlockState(this.blockPosition()).isAir() && this.tickCount > 4) {
            if (owner instanceof BearKingEntity bear) {
                bear.dealAreaHit(this.position(), 4.8D, this.damage * 0.85F, false, false, null);
            }
            this.shatterParticles();
            this.discard();
            return;
        }

        if (this.tickCount >= this.maxLife) {
            this.discard();
        }
    }

    private void shatterParticles() {
        this.level().playSound(null, this.blockPosition(), WolfBossMod.ROCK_SMASH.get(), SoundSource.HOSTILE, 1.4F, 0.95F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                    this.getX(), this.getY(), this.getZ(), 24, 0.6D, 0.6D, 0.6D, 0.15D);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.contains("Parried")) this.setParried(tag.getBoolean("Parried"));
        if (tag.contains("Stormy")) this.setStormy(tag.getBoolean("Stormy"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putFloat("Damage", this.damage);
        tag.putBoolean("Parried", this.isParried());
        tag.putBoolean("Stormy", this.isStormy());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
