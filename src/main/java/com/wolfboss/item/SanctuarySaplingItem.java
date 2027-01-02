package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.DeerKingEntity;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SanctuarySaplingItem extends Item {
    public SanctuarySaplingItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 ahead = player.position().add(player.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize().scale(9.0D));
            DeerKingEntity deer = WolfBossMod.DEER_KING.get().create(sl);
            if (deer != null) {
                deer.moveTo(ahead.x, player.getY() + 1.0D, ahead.z, player.getYRot() + 180.0F, 0.0F);
                sl.addFreshEntity(deer);

                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) {
                    bolt.moveTo(ahead.x, player.getY() + 1.0D, ahead.z);
                    bolt.setVisualOnly(true);
                    sl.addFreshEntity(bolt);
                }
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, ahead.x, player.getY() + 2.0D, ahead.z, 45, 2.2D, 2.0D, 2.2D, 0.1D);
                sl.sendParticles(ParticleTypes.END_ROD, ahead.x, player.getY() + 2.5D, ahead.z, 35, 1.8D, 2.2D, 1.8D, 0.08D);
                sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.5F, 1.1F);
                WolfBossNetwork.sendShakeNearby(sl, ahead, 42.0D, 1.6F, 22);
                player.displayClientMessage(Component.translatable("message.wolfboss.deer_summon"), true);
                BossAdvancementHelper.grant(player, "summon_deer_king");
            }
            player.getCooldowns().addCooldown(this, 100);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.sanctuary_sapling"));
    }
}
