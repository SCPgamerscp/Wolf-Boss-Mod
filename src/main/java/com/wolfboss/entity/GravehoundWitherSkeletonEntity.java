package com.wolfboss.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 冥府の従者ウィザースケルトン (Enhanced Wither Skeleton summoned by Gravehound):
 * - Equipped with Stone Sword
 * - Permanent Resistance IV (amp 3), Absorption X (amp 9), Strength III (amp 2)
 * - Friendly-fire immune to Gravehound and other Gravehound minions
 * - Syncs target with Gravehound for Mob Battles
 * - Automatically despawns when Gravehound dies
 */
public class GravehoundWitherSkeletonEntity extends WitherSkeleton {
    private UUID bossUuid;

    public GravehoundWitherSkeletonEntity(EntityType<? extends WitherSkeleton> type, Level level) {
        super(type, level);
        this.setCustomName(Component.translatable("entity.wolfboss.gravehound_wither_skeleton"));
        this.setCustomNameVisible(false);
    }

    public static AttributeSupplier.Builder createMinionAttributes() {
        return WitherSkeleton.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    public void setBossUuid(@Nullable UUID uuid) {
        this.bossUuid = uuid;
    }

    @Nullable
    public UUID getBossUuid() {
        return this.bossUuid;
    }

    @Override
    protected void populateDefaultEquipmentSlots(net.minecraft.util.RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData, @Nullable CompoundTag tag) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData, tag);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        applyPermanentBuffs(true);
        return data;
    }

    private void applyPermanentBuffs(boolean grantAbsorption) {
        // Resistance IV (amp 3), Strength III (amp 2), safe <100 tick refresh, visible=true
        MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (res == null || res.getDuration() < 100 || res.getAmplifier() < 3) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 3, false, true, true));
        }
        MobEffectInstance str = this.getEffect(MobEffects.DAMAGE_BOOST);
        if (str == null || str.getDuration() < 100 || str.getAmplifier() < 2) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 300, 2, false, true, true));
        }
        if (grantAbsorption) {
            // Absorption X (amp 9 -> +40 absorption HP!)
            this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 6000, 9, false, true, true));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;

        if (this.getMainHandItem().isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }

        if (this.tickCount == 1) {
            applyPermanentBuffs(true);
        } else if (this.tickCount % 40 == 0) {
            applyPermanentBuffs(false);
        }

        // Sync target with Gravehound and auto-despawn if Gravehound dies
        if (this.bossUuid != null && this.level() instanceof ServerLevel sl) {
            Entity bossEnt = sl.getEntity(this.bossUuid);
            if (!(bossEnt instanceof GravehoundEntity boss) || !boss.isAlive()) {
                sl.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0D, this.getZ(), 14, 0.4D, 0.7D, 0.4D, 0.04D);
                this.discard();
                return;
            }
            LivingEntity bossTarget = boss.getTarget();
            if (bossTarget != null && bossTarget.isAlive()
                    && !(bossTarget instanceof GravehoundEntity)
                    && !(bossTarget instanceof GravehoundWitherSkeletonEntity)) {
                if (this.getTarget() != bossTarget) {
                    this.setTarget(bossTarget);
                }
            }
        }

        if (this.getTarget() instanceof GravehoundEntity || this.getTarget() instanceof GravehoundWitherSkeletonEntity) {
            this.setTarget(null);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof GravehoundEntity || attacker instanceof GravehoundWitherSkeletonEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof GravehoundEntity || entity instanceof GravehoundWitherSkeletonEntity || entity instanceof SoulChainEntity) {
            return true;
        }
        return super.isAlliedTo(entity);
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
}
