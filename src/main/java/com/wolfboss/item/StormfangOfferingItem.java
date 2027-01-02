package com.wolfboss.item;

import com.wolfboss.WolfBossMod;
import com.wolfboss.advancement.BossAdvancementHelper;
import com.wolfboss.entity.BoarKingEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

public class StormfangOfferingItem extends Item {
    public StormfangOfferingItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 look = player.getLookAngle().multiply(1.0D, 0.0D, 1.0D);
            if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
            Vec3 spawnPos = player.position().add(look.normalize().scale(7.0D));

            BoarKingEntity boar = WolfBossMod.BOAR_KING.get().create(sl);
            if (boar != null) {
                boar.moveTo(spawnPos.x, player.getY() + 0.5D, spawnPos.z, player.getYRot() + 180.0F, 0.0F);
                sl.addFreshEntity(boar);

                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) {
                    bolt.moveTo(spawnPos.x, player.getY(), spawnPos.z);
                    bolt.setVisualOnly(true);
                    sl.addFreshEntity(bolt);
                }
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, spawnPos.x, player.getY() + 1.5D, spawnPos.z, 40, 1.8D, 1.5D, 1.8D, 0.1D);
                sl.playSound(null, boar.blockPosition(), WolfBossMod.BOAR_ROAR.get(), SoundSource.HOSTILE, 2.5F, 0.9F);
                player.displayClientMessage(Component.translatable("message.wolfboss.boar_summon"), true);
                BossAdvancementHelper.grant(player, "summon_boar_king");
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.wolfboss.stormfang_offering"));
    }
}
