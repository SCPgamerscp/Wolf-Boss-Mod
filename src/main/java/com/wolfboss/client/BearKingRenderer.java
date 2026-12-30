package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.BearKingEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Renders 森の豊王 at 1.75x scale (~7.0 blocks tall) with a custom 7-phase RGB eye glow layer
 * over higuma_boss_glowmask.png.
 */
public class BearKingRenderer extends GeoEntityRenderer<BearKingEntity> {
    private static final ResourceLocation GLOW_TEXTURE =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/higuma_boss_glowmask.png");

    public BearKingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BearKingModel());
        this.shadowRadius = 2.6F;
        this.scaleWidth = 1.75F;
        this.scaleHeight = 1.75F;
        this.addRenderLayer(new PhaseEyeGlowLayer(this));
    }

    private static class PhaseEyeGlowLayer extends GeoRenderLayer<BearKingEntity> {
        public PhaseEyeGlowLayer(GeoEntityRenderer<BearKingEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, BearKingEntity animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = RenderType.eyes(GLOW_TEXTURE);
            float[] rgb = animatable.getPhaseRgb();
            // Boost red slightly when telegraphing Rage Ultimate
            float r = animatable.isRaging() ? 1.0F : rgb[0];
            float g = animatable.isRaging() ? 0.15F : rgb[1];
            float b = animatable.isRaging() ? 0.08F : rgb[2];
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, 15728640, OverlayTexture.NO_OVERLAY,
                    r, g, b, 1.0F);
        }
    }
}
