package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.ErimakiDragonEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class ErimakiDragonModel extends GeoModel<ErimakiDragonEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(WolfBossMod.MODID, "geo/erimaki_dragon.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/erimaki_dragon.png");
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(WolfBossMod.MODID, "animations/erimaki_dragon.animation.json");

    @Override
    public ResourceLocation getModelResource(ErimakiDragonEntity entity) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(ErimakiDragonEntity entity) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ErimakiDragonEntity entity) {
        return ANIMATIONS;
    }
}
