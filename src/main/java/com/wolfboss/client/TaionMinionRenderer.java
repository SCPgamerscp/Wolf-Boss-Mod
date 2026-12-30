package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wolfboss.entity.TaionMinionEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class TaionMinionRenderer extends GeoEntityRenderer<TaionMinionEntity> {
    public TaionMinionRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new TaionMinionModel());
        this.shadowRadius = 1.0F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    TaionMinionEntity animatable, BakedGeoModel model,
                                    boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        // Half the size of Taion (~0.52 scale)!
        super.scaleModelForRender(0.52F, 0.52F, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
    }
}
