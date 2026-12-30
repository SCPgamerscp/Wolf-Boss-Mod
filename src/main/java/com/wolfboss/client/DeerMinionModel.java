package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.DeerMinionEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class DeerMinionModel extends GeoModel<DeerMinionEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(WolfBossMod.MODID, "geo/deer_king.geo.json");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(WolfBossMod.MODID, "animations/deer_king.animation.json");
    private static final ResourceLocation TEX =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/deer_king.png");

    @Override public ResourceLocation getModelResource(DeerMinionEntity animatable) { return MODEL; }
    @Override public ResourceLocation getTextureResource(DeerMinionEntity animatable) { return TEX; }
    @Override public ResourceLocation getAnimationResource(DeerMinionEntity animatable) { return ANIMATION; }
}
