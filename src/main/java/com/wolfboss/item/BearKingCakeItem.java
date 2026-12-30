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
 * 森の豊王の至高ケーキ (Supreme Cake of the Forest Harvest King):
 * - Stackable to 64, fast eat (16 ticks = 0.8s), edible even when full
 * - Fully restores hunger & saturation
 * - Grants 森の豊王の加護 for 20 minutes (24000 ticks):
 *   99.5% damage reduction + 4x attack + 4x healing (stacks with Underworld & Yokai Elixirs)
 */
public class BearKingCakeItem extends Item {
    public static final int DURATION_TICKS = 20 * 60 * 20; // 20 minutes = 24000 ticks

    public BearKingCakeItem(Properties properties) {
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
                // Fully restore hunger (20) and saturation (20.0F)
                player.getFoodData().eat(20, 1.0F);
                player.getFoodData().setSaturation(20.0F);
            }
            entity.addEffect(new MobEffectInstance(
                    WolfBossMod.BEAR_KING_BLESSING.get(), DURATION_TICKS, 0, false, true, true));
        }
        entity.playSound(SoundEvents.PLAYER_BURP, 0.7F, 1.1F);
        entity.playSound(SoundEvents.TOTEM_USE, 0.65F, 1.35F);
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 16; // 0.8 seconds (half of vanilla 32 ticks)
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // Always edible even when full
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.bear_king_cake").withStyle(ChatFormatting.GREEN));
    }
}
