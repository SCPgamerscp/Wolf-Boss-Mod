package com.wolfboss.effect;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.BoarKingEntity;
import com.wolfboss.entity.DeerKingEntity;
import com.wolfboss.entity.GravehoundEntity;
import com.wolfboss.entity.TaionEntity;
import com.wolfboss.entity.WolfBossEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;

public class StunEffect extends MobEffect {
    private static final String IMMUNE_TAG = "WolfBossStunImmuneUntil";

    public StunEffect() {
        super(MobEffectCategory.HARMFUL, 0xFFD93D);
    }

    public static boolean isBossEntity(LivingEntity entity) {
        return entity instanceof WolfBossEntity
                || entity instanceof DeerKingEntity
                || entity instanceof BoarKingEntity
                || entity instanceof GravehoundEntity
                || entity instanceof TaionEntity
                || entity instanceof WitherBoss
                || entity instanceof EnderDragon
                || entity.getMaxHealth() >= 300.0F;
    }

    /**
     * Applies Stun to target. If respectBossCooldown is true, Boss entities gain 5s (100 ticks)
     * stun immunity after being stunned so high attack-speed weapons cannot stunlock bosses.
     */
    public static boolean applyStun(LivingEntity target, int durationTicks, boolean respectBossCooldown) {
        if (target == null || !target.isAlive() || target.level().isClientSide) {
            return false;
        }
        long now = target.level().getGameTime();
        if (respectBossCooldown && isBossEntity(target)) {
            long immuneUntil = target.getPersistentData().getLong(IMMUNE_TAG);
            if (now < immuneUntil) {
                return false;
            }
            target.getPersistentData().putLong(IMMUNE_TAG, now + durationTicks + 100L);
        }
        target.addEffect(new MobEffectInstance(WolfBossMod.STUN.get(), durationTicks, 0, false, true, true));
        return true;
    }
}
