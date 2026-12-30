package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class SanctuaryStaffItem extends Item {
    public SanctuaryStaffItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            double r = 9.0D;
            player.heal(8.0F);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));

            for (int i = 0; i < 32; i++) {
                double a = (i / 32.0D) * Math.PI * 2.0D;
                sl.sendParticles(ParticleTypes.END_ROD,
                        player.getX() + Math.cos(a) * r, player.getY() + 0.5D, player.getZ() + Math.sin(a) * r,
                        2, 0.1D, 0.2D, 0.1D, 0.02D);
            }

            AABB box = player.getBoundingBox().inflate(r, 4.0D, r);
            List<LivingEntity> entities = sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive());
            for (LivingEntity e : entities) {
                boolean isAlly = (e instanceof Player) || (e instanceof TamableAnimal ta && ta.isOwnedBy(player));
                if (isAlly) {
                    e.heal(8.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
                } else {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                    e.addEffect(new MobEffectInstance(WolfBossMod.FOREST_BIND.get(), 60, 0));
                    e.hurt(player.damageSources().indirectMagic(player, player), 16.0F);
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                    if (bolt != null) {
                        bolt.moveTo(e.position());
                        bolt.setVisualOnly(true);
                        sl.addFreshEntity(bolt);
                    }
                }
            }
            sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.8F, 1.3F);
            player.getCooldowns().addCooldown(this, 100); // 5s cooldown
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.sanctuary_staff"));
    }
}
