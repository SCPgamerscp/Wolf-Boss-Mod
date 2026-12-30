package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.WolfBossEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class WolfBossModel extends GeoModel<WolfBossEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(WolfBossMod.MODID, "geo/wolf_boss.geo.json");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(WolfBossMod.MODID, "animations/wolf_boss.animation.json");
    private static final ResourceLocation TEX_PHASE1 =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/wolf_boss.png");
    private static final ResourceLocation TEX_PHASE2 =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/wolf_boss_phase2.png");

    @Override
    public ResourceLocation getModelResource(WolfBossEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(WolfBossEntity animatable) {
        return animatable.getPhase() == 2 ? TEX_PHASE2 : TEX_PHASE1;
    }

    @Override
    public ResourceLocation getAnimationResource(WolfBossEntity animatable) {
        return ANIMATION;
    }
}
