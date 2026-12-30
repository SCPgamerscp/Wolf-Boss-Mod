package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wolfboss.entity.SoulChainEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/**
 * Renders the breakable SoulChainEntity as a towering spinning Soul Lantern + Chain pillar.
 */
public class SoulChainRenderer extends EntityRenderer<SoulChainEntity> {
    private static final ResourceLocation TEX = new ResourceLocation("minecraft", "textures/block/chain.png");

    public SoulChainRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.45F;
    }

    @Override
    public void render(SoulChainEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float spin = (entity.tickCount + partialTick) * 6.0F;
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));

        // Lower chain block
        poseStack.pushPose();
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                Blocks.CHAIN.defaultBlockState(), poseStack, buffer, 15728880, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // Upper chain block
        poseStack.pushPose();
        poseStack.translate(-0.5D, 0.95D, -0.5D);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                Blocks.CHAIN.defaultBlockState(), poseStack, buffer, 15728880, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // Glowing soul lantern core on top
        poseStack.pushPose();
        poseStack.translate(-0.5D, 1.85D, -0.5D);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                Blocks.SOUL_LANTERN.defaultBlockState(), poseStack, buffer, 15728880, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SoulChainEntity entity) {
        return TEX;
    }
}
