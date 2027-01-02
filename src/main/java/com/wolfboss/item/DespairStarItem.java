package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.ErimakiDragonEntity;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 絶望の星 (Star of Despair):
 * Crafted from 2 Nether Stars. Right-click to immediately summon 地獄の森の王エリマキドラゴン
 * with camera shake, deep dragon roar, lava & flame particles, and broadcast message.
 */
public class DespairStarItem extends Item {
    public DespairStarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        Vec3 spawnPos = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.2D, pos.getZ() + 0.5D);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            summonDragon(sl, player, context.getItemInHand(), spawnPos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 look = player.getLookAngle();
            Vec3 spawnPos = player.position().add(look.x * 10.0D, 0.5D, look.z * 10.0D);
            summonDragon(sl, player, stack, spawnPos);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private void summonDragon(ServerLevel sl, Player player, ItemStack stack, Vec3 spawnPos) {
        ErimakiDragonEntity boss = WolfBossMod.ERIMAKI_DRAGON.get().create(sl);
        if (boss == null) return;
        boss.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot() + 180.0F, 0.0F);
        sl.addFreshEntity(boss);

        WolfBossNetwork.sendShakeNearby(sl, spawnPos, 64.0D, 4.0F, 40);
        sl.playSound(null, boss.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.6F, 0.48F);
        sl.playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.8F, 0.55F);
        sl.sendParticles(ParticleTypes.LAVA, spawnPos.x, spawnPos.y + 3.0D, spawnPos.z, 90, 4.0D, 3.2D, 4.0D, 0.12D);
        sl.sendParticles(ParticleTypes.FLAME, spawnPos.x, spawnPos.y + 3.2D, spawnPos.z, 130, 4.2D, 3.5D, 4.2D, 0.14D);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, spawnPos.x, spawnPos.y + 2.5D, spawnPos.z, 2, 1.5D, 1.0D, 1.5D, 0.0D);

        Component msg = Component.translatable("message.wolfboss.erimaki_dragon_summon")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        for (ServerPlayer sp : sl.players()) {
            if (sp.distanceToSqr(spawnPos) <= 84.0D * 84.0D) {
                sp.displayClientMessage(msg, true);
                sp.sendSystemMessage(msg);
            }
        }

        BossAdvancementHelper.grant(player, "summon_erimaki_dragon");

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.getCooldowns().addCooldown(this, 60);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.despair_star").withStyle(ChatFormatting.RED));
    }
}
