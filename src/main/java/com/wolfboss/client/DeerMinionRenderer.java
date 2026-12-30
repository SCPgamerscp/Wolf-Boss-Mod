package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wolfboss.entity.DeerMinionEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class DeerMinionRenderer extends GeoEntityRenderer<DeerMinionEntity> {
    public DeerMinionRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new DeerMinionModel());
        this.shadowRadius = 0.85F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(DeerMinionEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.scale(0.42F, 0.42F, 0.42F);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
