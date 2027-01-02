package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.TaionEntity;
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

public class TaionSealItem extends Item {
    public TaionSealItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 look = player.getLookAngle();
            Vec3 spawnPos = player.position().add(look.x * 7.5D, 0.5D, look.z * 7.5D);
            TaionEntity boss = WolfBossMod.TAION.get().create(sl);
            if (boss != null) {
                boss.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot() + 180.0F, 0.0F);
                sl.addFreshEntity(boss);
                sl.playSound(null, boss.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.5F, 0.65F);
                sl.sendParticles(ParticleTypes.FLAME, spawnPos.x, spawnPos.y + 1.8D, spawnPos.z, 80, 2.5D, 2.0D, 2.5D, 0.09D);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, spawnPos.x, spawnPos.y + 2.0D, spawnPos.z, 50, 2.2D, 1.8D, 2.2D, 0.08D);
                player.displayClientMessage(Component.translatable("message.wolfboss.taion_summon")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                BossAdvancementHelper.grant(player, "summon_taion");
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
        tooltip.add(Component.translatable("tooltip.wolfboss.taion_seal").withStyle(ChatFormatting.GOLD));
    }
}
