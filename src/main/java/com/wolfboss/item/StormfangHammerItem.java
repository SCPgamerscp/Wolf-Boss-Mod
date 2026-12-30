package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.effect.StunEffect;
import com.wolfboss.entity.StormBoulderEntity;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class StormfangHammerItem extends SwordItem {
    private static final Tier STORMFANG_TIER = new Tier() {
        @Override public int getUses() { return 5000; }
        @Override public float getSpeed() { return 12.0F; }
        @Override public float getAttackDamageBonus() { return 9.0F; }
        @Override public int getLevel() { return 4; }
        @Override public int getEnchantmentValue() { return 22; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(WolfBossMod.STORMFANG_TUSK.get()); }
    };

    public StormfangHammerItem(Properties props) {
        // Total Attack Damage = 1 (base) + 9 (tier) + 30 (modifier) = 40
        // Total Attack Speed  = 4.0 (base) - 1.0 = 3.0
        super(STORMFANG_TIER, 30, -1.0F, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // Always applies 1.5s Stun (boss entities get 5s stun-immunity cooldown)
        StunEffect.applyStun(target, 30, true);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            if (player.isShiftKeyDown()) {
                // Sneak + Right-click: Throw a Storm Boulder!
                Vec3 origin = player.getEyePosition().add(player.getLookAngle().scale(1.2D));
                Vec3 dir = player.getLookAngle();
                sl.addFreshEntity(StormBoulderEntity.create(sl, player, origin, dir, 30.0F, true));
                sl.playSound(null, player.blockPosition(), WolfBossMod.ROCK_THROW.get(), SoundSource.PLAYERS, 1.8F, 1.05F);
            } else {
                // Normal Right-click: Ground Slam Shockwave + Visual Lightning + Stun!
                Vec3 center = player.position();
                sl.playSound(null, player.blockPosition(), WolfBossMod.ROCK_SMASH.get(), SoundSource.PLAYERS, 2.0F, 0.9F);
                sl.playSound(null, player.blockPosition(), WolfBossMod.BOAR_THUNDER.get(), SoundSource.PLAYERS, 1.6F, 1.15F);
                for (int i = 0; i < 24; i++) {
                    double a = (i / 24.0D) * Math.PI * 2.0D;
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            center.x + Math.cos(a) * 5.0D, center.y + 0.5D, center.z + Math.sin(a) * 5.0D,
                            2, 0.2D, 0.25D, 0.2D, 0.05D);
                }
                AABB box = new AABB(center.x - 6.0D, center.y - 2.0D, center.z - 6.0D,
                        center.x + 6.0D, center.y + 4.0D, center.z + 6.0D);
                List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e != player && e.isAlive() && e.distanceToSqr(center) <= 36.0D);
                for (LivingEntity target : targets) {
                    target.hurt(player.damageSources().playerAttack(player), 32.0F);
                    StunEffect.applyStun(target, 30, true);
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                    if (bolt != null) {
                        bolt.moveTo(target.position());
                        bolt.setVisualOnly(true);
                        sl.addFreshEntity(bolt);
                    }
                    Vec3 push = target.position().subtract(center);
                    if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
                    push = push.normalize().scale(0.55D);
                    target.push(push.x, 0.25D, push.z);
                }
                WolfBossNetwork.sendShakeNearby(sl, center, 24.0D, 1.4F, 12);
            }
            player.getCooldowns().addCooldown(this, 60); // 3s cooldown
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.stormfang_hammer"));
    }
}
