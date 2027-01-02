package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.GravehoundEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class UnderworldOfferingItem extends Item {
    public UnderworldOfferingItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 look = player.getLookAngle();
            Vec3 spawnPos = player.position().add(look.x * 7.0D, 0.5D, look.z * 7.0D);
            GravehoundEntity boss = WolfBossMod.GRAVEHOUND.get().create(sl);
            if (boss != null) {
                boss.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot() + 180.0F, 0.0F);
                sl.addFreshEntity(boss);
                sl.playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.2F, 0.7F);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spawnPos.x, spawnPos.y + 1.5D, spawnPos.z, 70, 2.5D, 2.0D, 2.5D, 0.08D);
                sl.sendParticles(ParticleTypes.SOUL, spawnPos.x, spawnPos.y + 1.8D, spawnPos.z, 40, 2.0D, 1.5D, 2.0D, 0.05D);
                player.displayClientMessage(Component.translatable("message.wolfboss.gravehound_summon")
                        .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD), true);
                BossAdvancementHelper.grant(player, "summon_gravehound");
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                player.getCooldowns().addCooldown(this, 60);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.underworld_offering").withStyle(ChatFormatting.AQUA));
    }
}
