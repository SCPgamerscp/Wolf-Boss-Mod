package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 地獄森の王の至高クッキー (Supreme Cookie of the Hell Forest King):
 * - Stackable to 64, 0.8s fast eat (16 ticks), always edible
 * - Restores full hunger & saturation
 * - Grants 地獄森の王の加護 for 2 hours (144,000 ticks):
 *   99.99% damage reduction + 10x attack + 10x healing (stacks multiplicatively!)
 */
public class HellDragonCookieItem extends Item {
    public static final int DURATION_TICKS = 2 * 60 * 60 * 20; // 2 hours = 144,000 ticks

    public HellDragonCookieItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer sp) {
            CriteriaTriggers.CONSUME_ITEM.trigger(sp, stack);
            sp.awardStat(Stats.ITEM_USED.get(this));
        }
        if (!level.isClientSide) {
            if (entity instanceof Player player) {
                player.getFoodData().eat(20, 1.0F);
                player.getFoodData().setSaturation(20.0F);
            }
            entity.addEffect(new MobEffectInstance(
                    WolfBossMod.HELL_DRAGON_BLESSING.get(), DURATION_TICKS, 0, false, true, true));
        }
        entity.playSound(SoundEvents.PLAYER_BURP, 0.7F, 1.15F);
        entity.playSound(SoundEvents.TOTEM_USE, 0.7F, 1.2F);
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 16; // 0.8s fast eat
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.hell_dragon_cookie").withStyle(ChatFormatting.RED));
    }
}
