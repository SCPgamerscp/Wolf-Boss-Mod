package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.ErimakiDragonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Renders 地獄の森の王エリマキドラゴン at 1.0x scale with a 12-phase glowing frill & eyes layer
 * over erimaki_dragon_glowmask.png.
 */
public class ErimakiDragonRenderer extends GeoEntityRenderer<ErimakiDragonEntity> {
    private static final ResourceLocation GLOW_TEXTURE =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/erimaki_dragon_glowmask.png");

    public ErimakiDragonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ErimakiDragonModel());
        this.shadowRadius = 3.2F;
        this.addRenderLayer(new DragonPhaseGlowLayer(this));
    }

    private static class DragonPhaseGlowLayer extends GeoRenderLayer<ErimakiDragonEntity> {
        public DragonPhaseGlowLayer(GeoEntityRenderer<ErimakiDragonEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, ErimakiDragonEntity animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowType = RenderType.eyes(GLOW_TEXTURE);
            float[] rgb = animatable.getPhaseRgb(animatable.tickCount + partialTick);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, 15728640, OverlayTexture.NO_OVERLAY,
                    rgb[0], rgb[1], rgb[2], 1.0F);
        }
    }
}
