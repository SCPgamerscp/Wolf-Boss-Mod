package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.TaionMinionEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class TaionMinionModel extends GeoModel<TaionMinionEntity> {
    private static final ResourceLocation GEO = new ResourceLocation(WolfBossMod.MODID, "geo/taion_minion.geo.json");
    private static final ResourceLocation ANIM = new ResourceLocation(WolfBossMod.MODID, "animations/taion_minion.animation.json");
    private static final ResourceLocation TEX = new ResourceLocation(WolfBossMod.MODID, "textures/entity/taion_minion.png");

    @Override
    public ResourceLocation getModelResource(TaionMinionEntity entity) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(TaionMinionEntity entity) {
        return TEX;
    }

    @Override
    public ResourceLocation getAnimationResource(TaionMinionEntity entity) {
        return ANIM;
    }
}
