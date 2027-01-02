package com.wolfboss.block;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.WolfBossEntity;
import com.wolfboss.network.WolfBossNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class WolfAltarBlock extends Block {
    public WolfAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(WolfBossMod.WOLF_KING_HORN.get())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        ServerLevel sl = (ServerLevel) level;
        if (player.isShiftKeyDown()) {
            buildRuinsArenaRing(sl, pos);
            player.displayClientMessage(Component.translatable("message.wolfboss.arena_built"), true);
            BossAdvancementHelper.grant(player, "unfold_ruins_arena");
            return InteractionResult.CONSUME;
        }

        summonBossAt(sl, pos.above(1), player);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    public static void summonBossAt(ServerLevel level, BlockPos pos, Player summoner) {
        WolfBossEntity boss = WolfBossMod.WOLF_BOSS.get().create(level);
        if (boss == null) return;
        boss.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        level.addFreshEntity(boss);

        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(Vec3.atBottomCenterOf(pos));
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, pos, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 3.0F, 0.55F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                pos.getX() + 0.5D, pos.getY() + 1.5D, pos.getZ() + 0.5D,
                40, 2.0D, 1.5D, 2.0D, 0.08D);
        WolfBossNetwork.sendShakeNearby(level, Vec3.atCenterOf(pos), 40.0D, 1.5F, 20);
        if (summoner != null) {
            summoner.displayClientMessage(Component.translatable("message.wolfboss.summon"), true);
            BossAdvancementHelper.grant(summoner, "summon_wolf_boss");
        }
    }

    private static void buildRuinsArenaRing(ServerLevel level, BlockPos center) {
        int radius = 20;
        for (int i = 0; i < 8; i++) {
            double a = (i / 8.0D) * Math.PI * 2.0D;
            int px = center.getX() + (int) Math.round(Math.cos(a) * radius);
            int pz = center.getZ() + (int) Math.round(Math.sin(a) * radius);
            BlockPos base = new BlockPos(px, center.getY(), pz);
            int height = 4 + (i % 2) * 2;
            for (int y = 0; y < height; y++) {
                BlockPos target = base.above(y);
                if (level.getBlockState(target).isAir()) {
                    Block b = (y == height - 1) ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS;
                    level.setBlock(target, b.defaultBlockState(), 3);
                }
            }
            BlockPos top = base.above(height);
            if (level.getBlockState(top).isAir()) {
                level.setBlock(top, Blocks.SOUL_LANTERN.defaultBlockState(), 3);
            }
        }
        level.playSound(null, center, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 2.0F, 0.6F);
    }
}
