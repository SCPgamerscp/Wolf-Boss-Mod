package com.wolfboss.advancement;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.BearKingEntity;
import com.wolfboss.entity.BoarKingEntity;
import com.wolfboss.entity.DeerKingEntity;
import com.wolfboss.entity.ErimakiDragonEntity;
import com.wolfboss.entity.GravehoundEntity;
import com.wolfboss.entity.TaionEntity;
import com.wolfboss.entity.WolfBossEntity;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Utility for granting custom Wolf Boss Mod advancements cleanly on the server.
 */
public final class BossAdvancementHelper {
    private BossAdvancementHelper() {}

    public static void grant(Player player, String advancementPath) {
        if (!(player instanceof ServerPlayer sp)) return;
        if (sp.server == null) return;
        Advancement advancement = sp.server.getAdvancements()
                .getAdvancement(new ResourceLocation(WolfBossMod.MODID, advancementPath));
        if (advancement == null) return;
        AdvancementProgress progress = sp.getAdvancements().getOrStartProgress(advancement);
        if (!progress.isDone()) {
            for (String criterion : progress.getRemainingCriteria()) {
                sp.getAdvancements().award(advancement, criterion);
            }
        }
    }

    public static boolean isWolfBoss(Entity entity) {
        return entity instanceof WolfBossEntity
                || entity instanceof DeerKingEntity
                || entity instanceof BoarKingEntity
                || entity instanceof GravehoundEntity
                || entity instanceof TaionEntity
                || entity instanceof BearKingEntity
                || entity instanceof ErimakiDragonEntity;
    }
}
