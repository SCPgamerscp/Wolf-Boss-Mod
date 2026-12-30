package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.WolfShockwaveEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class WolfKingGreatswordItem extends SwordItem {
    private static final Tier WOLF_KING_TIER = new Tier() {
        @Override public int getUses() { return 3200; }
        @Override public float getSpeed() { return 10.0F; }
        @Override public float getAttackDamageBonus() { return 9.0F; }
        @Override public int getLevel() { return 4; }
        @Override public int getEnchantmentValue() { return 20; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(WolfBossMod.WOLF_KING_FANG.get()); }
    };

    public WolfKingGreatswordItem(Properties props) {
        // Total displayed attack damage = 1 (base) + 9 (tier) + 20 (modifier) = 30
        super(WOLF_KING_TIER, 20, -2.6F, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(WolfBossMod.BLEEDING.get(), 100, 1));
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Vec3 look = player.getLookAngle().multiply(1.0D, 0.0D, 1.0D);
            if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
            level.addFreshEntity(WolfShockwaveEntity.create(level, player, look, 30.0F, false));
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.4F, 0.7F);
            player.getCooldowns().addCooldown(this, 40);
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.greatsword"));
    }
}
