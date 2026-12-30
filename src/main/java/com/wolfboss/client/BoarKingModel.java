package com.wolfboss.client;

import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.BoarKingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class BoarKingModel extends GeoModel<BoarKingEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(WolfBossMod.MODID, "geo/boar_king.geo.json");
    private static final ResourceLocation ANIM = new ResourceLocation(WolfBossMod.MODID, "animations/boar_king.animation.json");
    private static final ResourceLocation TEX_P1 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/boar_king.png");
    private static final ResourceLocation TEX_P2 = new ResourceLocation(WolfBossMod.MODID, "textures/entity/boar_king_phase2.png");

    @Override
    public ResourceLocation getModelResource(BoarKingEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(BoarKingEntity animatable) {
        return animatable.getPhase() == 2 ? TEX_P2 : TEX_P1;
    }

    @Override
    public ResourceLocation getAnimationResource(BoarKingEntity animatable) {
        return ANIM;
    }
}
