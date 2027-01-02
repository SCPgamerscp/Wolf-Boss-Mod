package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class TacticalElixirItem extends Item {
    public enum Kind { HEAL, MIST, STAMINA }

    private final Kind kind;

    public TacticalElixirItem(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            switch (this.kind) {
                case HEAL -> {
                    player.heal(12.0F);
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
                }
                case MIST -> {
                    player.addEffect(new MobEffectInstance(WolfBossMod.MIST_VEIL.get(), 160, 0));
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0));
                }
                case STAMINA -> {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                    player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1));
                    player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
                }
            }
            if (player instanceof ServerPlayer sp) {
                CriteriaTriggers.CONSUME_ITEM.trigger(sp, stack);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 1.0F, 1.1F);
            player.getCooldowns().addCooldown(this, 60);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
