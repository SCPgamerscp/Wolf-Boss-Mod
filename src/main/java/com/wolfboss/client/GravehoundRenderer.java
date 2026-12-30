package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wolfboss.entity.GravehoundEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class GravehoundRenderer extends GeoEntityRenderer<GravehoundEntity> {
    public GravehoundRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GravehoundModel());
        this.shadowRadius = 2.6F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    GravehoundEntity animatable, BakedGeoModel model,
                                    boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        // Native geo length is ~9.0 blocks; 0.72 scale makes Gravehound ~6.5 blocks long (~6 blocks body)!
        super.scaleModelForRender(0.72F, 0.72F, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
    }

    @Override
    public void render(GravehoundEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }
}
