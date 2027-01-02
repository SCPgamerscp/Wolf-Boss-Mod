package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.BearKingEntity;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import org.joml.Vector3f;

import java.util.List;

/**
 * 豊王の黄金供物 (Golden Offering of the Harvest King):
 * Right-click on the ground (or in air) to summon 森の豊王 immediately with
 * camera shake, deep roar, gold + deep green particles, and broadcast message.
 */
public class BearKingOfferingItem extends Item {
    private static final DustParticleOptions DEEP_GREEN_DUST =
            new DustParticleOptions(new Vector3f(0.12F, 0.62F, 0.27F), 2.2F);
    private static final DustParticleOptions GOLD_DUST =
            new DustParticleOptions(new Vector3f(0.98F, 0.78F, 0.16F), 2.0F);

    public BearKingOfferingItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        Vec3 spawnPos = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            summonBearKing(sl, player, context.getItemInHand(), spawnPos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 look = player.getLookAngle();
            Vec3 spawnPos = player.position().add(look.x * 8.5D, 0.5D, look.z * 8.5D);
            summonBearKing(sl, player, stack, spawnPos);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private void summonBearKing(ServerLevel sl, Player player, ItemStack stack, Vec3 spawnPos) {
        BearKingEntity boss = WolfBossMod.BEAR_KING.get().create(sl);
        if (boss == null) return;
        boss.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot() + 180.0F, 0.0F);
        sl.addFreshEntity(boss);

        // Camera shake + deep roar + gold & deep green particle burst
        WolfBossNetwork.sendShakeNearby(sl, spawnPos, 52.0D, 3.4F, 34);
        sl.playSound(null, boss.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.2F, 0.52F);
        sl.playSound(null, boss.blockPosition(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.HOSTILE, 2.8F, 0.48F);
        sl.sendParticles(DEEP_GREEN_DUST, spawnPos.x, spawnPos.y + 3.0D, spawnPos.z, 95, 3.2D, 3.0D, 3.2D, 0.08D);
        sl.sendParticles(GOLD_DUST, spawnPos.x, spawnPos.y + 3.2D, spawnPos.z, 85, 3.0D, 2.8D, 3.0D, 0.09D);
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, spawnPos.x, spawnPos.y + 2.5D, spawnPos.z, 60, 2.6D, 2.5D, 2.6D, 0.14D);

        Component msg = Component.translatable("message.wolfboss.bear_king_summon")
                .withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);
        for (ServerPlayer sp : sl.players()) {
            if (sp.distanceToSqr(spawnPos) <= 72.0D * 72.0D) {
                sp.displayClientMessage(msg, true);
                sp.sendSystemMessage(msg);
            }
        }

        BossAdvancementHelper.grant(player, "summon_bear_king");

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
        tooltip.add(Component.translatable("tooltip.wolfboss.bear_king_offering").withStyle(ChatFormatting.GOLD));
    }
}
