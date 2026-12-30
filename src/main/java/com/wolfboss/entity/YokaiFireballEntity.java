package com.wolfboss.entity;

import com.wolfboss.WolfBossMod;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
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
 * 妖炎火球 (Daiyokai Taion's Power-12 Non-Griefing Fireball):
 * - Fired in a 7-shot rapid barrage during Taion's open-jaw roar animation
 * - Explodes with Power 12.0F, fire=false, ExplosionInteraction.NONE (zero terrain destruction!)
 * - Friendly-fire safe for Taion & TaionMinionEntity
 * - Direct hit also applies 大妖怪の毒 (8-12s) and 4s burning
 */
public class YokaiFireballEntity extends Entity {
    private UUID ownerUuid;
    private float directDamage = 28.0F;
    private int life = 0;

    public YokaiFireballEntity(EntityType<? extends YokaiFireballEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static YokaiFireballEntity create(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float directDamage) {
        YokaiFireballEntity fb = new YokaiFireballEntity(WolfBossMod.YOKAI_FIREBALL.get(), level);
        fb.setPos(origin.x, origin.y, origin.z);
        fb.ownerUuid = owner.getUUID();
        fb.directDamage = directDamage;
        Vec3 norm = dir.lengthSqr() > 1.0e-4D ? dir.normalize() : Vec3.directionFromRotation(0, owner.getYRot());
        fb.setDeltaMovement(norm.scale(1.08D));
        return fb;
    }

    @Override
    protected void defineSynchedData() {
    }

    private void detonate(ServerLevel sl, LivingEntity directTarget) {
        LivingEntity owner = null;
        if (this.ownerUuid != null) {
            Entity oe = sl.getEntity(this.ownerUuid);
            if (oe instanceof LivingEntity le) owner = le;
        }

        if (directTarget != null && directTarget.isAlive()) {
            if (directTarget.hurt(owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().onFire(), this.directDamage)) {
                int poisonDur = 160 + this.random.nextInt(81); // 8-12s 大妖怪の毒
                directTarget.addEffect(new MobEffectInstance(WolfBossMod.YOKAI_POISON.get(), poisonDur, 0, false, true, true));
                directTarget.setSecondsOnFire(4);
            }
        }

        // Power 12 explosion, zero fire spread, zero terrain destruction!
        sl.explode(owner != null ? owner : this, this.getX(), this.getY() + 0.5D, this.getZ(),
                12.0F, false, Level.ExplosionInteraction.NONE);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.5D, this.getZ(), 1, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.6D, this.getZ(), 36, 2.2D, 1.6D, 2.2D, 0.14D);
        sl.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.6D, this.getZ(), 12, 1.4D, 1.0D, 1.4D, 0.08D);
        WolfBossNetwork.sendShakeNearby(sl, this.position(), 40.0D, 1.8F, 10);
        this.discard();
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);

        if (this.level().isClientSide) {
            for (int i = 0; i < 3; i++) {
                this.level().addParticle(ParticleTypes.FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.6D,
                        this.getY() + 0.5D + (this.random.nextDouble() - 0.5D) * 0.6D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.6D,
                        -vel.x * 0.15D, 0.02D, -vel.z * 0.15D);
            }
            if (this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.LARGE_SMOKE,
                        this.getX(), this.getY() + 0.5D, this.getZ(), 0, 0.03D, 0);
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel sl)) return;

        if (this.life > 80) {
            detonate(sl, null);
            return;
        }

        // Detonate on hitting any solid block (zero terrain destruction!)
        if (!sl.getBlockState(this.blockPosition()).isAir()
                && sl.getBlockState(this.blockPosition()).isSolidRender(sl, this.blockPosition())) {
            detonate(sl, null);
            return;
        }

        // Detonate on hitting any non-allied living entity
        AABB hitBox = this.getBoundingBox().inflate(0.55D);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, hitBox, e ->
                e.isAlive()
                        && !(e instanceof TaionEntity)
                        && !(e instanceof TaionMinionEntity)
                        && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID())));
        if (!hits.isEmpty()) {
            detonate(sl, hits.get(0));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.contains("Damage")) this.directDamage = tag.getFloat("Damage");
        this.life = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        tag.putFloat("Damage", this.directDamage);
        tag.putInt("Life", this.life);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
