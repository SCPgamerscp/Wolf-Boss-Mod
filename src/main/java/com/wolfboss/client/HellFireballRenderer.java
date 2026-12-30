package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wolfboss.entity.HellFireballEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class HellFireballRenderer extends EntityRenderer<HellFireballEntity> {
    private static final ItemStack FIRE_CHARGE_STACK = new ItemStack(Items.FIRE_CHARGE);
    private final ItemRenderer itemRenderer;

    public HellFireballRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.itemRenderer = ctx.getItemRenderer();
    }

    @Override
    public void render(HellFireballEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float scale = entity.isHuge() ? 3.2F : 0.75F;
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        this.itemRenderer.renderStatic(
                FIRE_CHARGE_STACK,
                ItemDisplayContext.GROUND,
                15728640,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                buffer,
                entity.level(),
                entity.getId());
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(HellFireballEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
