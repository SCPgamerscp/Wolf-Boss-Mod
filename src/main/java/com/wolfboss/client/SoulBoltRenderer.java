package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wolfboss.entity.SoulBoltEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class SoulBoltRenderer extends EntityRenderer<SoulBoltEntity> {
    private static final ResourceLocation TEX = new ResourceLocation("minecraft", "textures/block/soul_lantern.png");

    public SoulBoltRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(SoulBoltEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float spin = (entity.tickCount + partialTick) * 18.0F;
        poseStack.translate(0.0D, 0.35D, 0.0D);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.mulPose(Axis.XP.rotationDegrees(spin * 0.7F));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        BlockState state = entity.isDark()
                ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                : Blocks.SOUL_LANTERN.defaultBlockState();
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                state, poseStack, buffer, 15728880, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SoulBoltEntity entity) {
        return TEX;
    }
}
