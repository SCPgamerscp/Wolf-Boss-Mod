package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.TaionEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class TaionModel extends GeoModel<TaionEntity> {
    private static final ResourceLocation GEO = new ResourceLocation(WolfBossMod.MODID, "geo/taion.geo.json");
    private static final ResourceLocation ANIM = new ResourceLocation(WolfBossMod.MODID, "animations/taion.animation.json");
    private static final ResourceLocation TEX_P1 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/taion.png");
    private static final ResourceLocation TEX_P2 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/taion_phase2.png");
    private static final ResourceLocation TEX_P3 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/taion_phase3.png");
    private static final ResourceLocation TEX_P4 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/taion_phase4.png");
    private static final ResourceLocation TEX_P5 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/taion_phase5.png");

    @Override
    public ResourceLocation getModelResource(TaionEntity entity) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(TaionEntity entity) {
        return switch (entity.getPhase()) {
            case 2 -> TEX_P2;
            case 3 -> TEX_P3;
            case 4 -> TEX_P4;
            case 5 -> TEX_P5;
            default -> TEX_P1;
        };
    }

    @Override
    public ResourceLocation getAnimationResource(TaionEntity entity) {
        return ANIM;
    }
}
