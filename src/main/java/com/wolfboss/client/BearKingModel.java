package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.BearKingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class BearKingModel extends GeoModel<BearKingEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(WolfBossMod.MODID, "geo/higuma_boss.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/higuma_boss.png");
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(WolfBossMod.MODID, "animations/higuma_boss.animation.json");

    @Override
    public ResourceLocation getModelResource(BearKingEntity entity) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(BearKingEntity entity) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(BearKingEntity entity) {
        return ANIMATIONS;
    }
}
