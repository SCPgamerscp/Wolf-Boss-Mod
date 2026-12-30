package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.DeerKingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class DeerKingModel extends GeoModel<DeerKingEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(WolfBossMod.MODID, "geo/deer_king.geo.json");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(WolfBossMod.MODID, "animations/deer_king.animation.json");
    private static final ResourceLocation TEX_P1 =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/deer_king.png");
    private static final ResourceLocation TEX_P2 =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/deer_king_phase2.png");

    @Override public ResourceLocation getModelResource(DeerKingEntity animatable) { return MODEL; }
    @Override public ResourceLocation getTextureResource(DeerKingEntity animatable) { return animatable.getPhase() == 2 ? TEX_P2 : TEX_P1; }
    @Override public ResourceLocation getAnimationResource(DeerKingEntity animatable) { return ANIMATION; }
}
