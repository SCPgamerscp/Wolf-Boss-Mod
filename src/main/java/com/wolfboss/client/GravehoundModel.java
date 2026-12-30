package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.GravehoundEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class GravehoundModel extends GeoModel<GravehoundEntity> {
    private static final ResourceLocation GEO = new ResourceLocation(WolfBossMod.MODID, "geo/gravehound.geo.json");
    private static final ResourceLocation ANIM = new ResourceLocation(WolfBossMod.MODID, "animations/gravehound.animation.json");
    private static final ResourceLocation TEX_P1 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/gravehound.png");
    private static final ResourceLocation TEX_P2 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/gravehound_phase2.png");
    private static final ResourceLocation TEX_P3 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/gravehound_phase3.png");
    private static final ResourceLocation TEX_P4 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/gravehound_phase4.png");

    @Override
    public ResourceLocation getModelResource(GravehoundEntity entity) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(GravehoundEntity entity) {
        return switch (entity.getPhase()) {
            case 2 -> TEX_P2;
            case 3 -> TEX_P3;
            case 4 -> TEX_P4;
            default -> TEX_P1;
        };
    }

    @Override
    public ResourceLocation getAnimationResource(GravehoundEntity entity) {
        return ANIM;
    }
}
