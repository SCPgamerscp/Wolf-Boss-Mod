package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.YokaiFireballEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renders Taion's blazing Power-12 Yokai Fireball (~1.5 blocks glowing crimson-gold sphere).
 */
public class YokaiFireballRenderer extends EntityRenderer<YokaiFireballEntity> {
    private static final ResourceLocation OUTER_FIRE =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_1.png"); // 紅
    private static final ResourceLocation INNER_CORE =
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_0.png"); // 金

    public YokaiFireballRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(YokaiFireballEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.55D, 0.0D);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());

        float pulse = 1.55F + (float) Math.sin((entity.tickCount + partialTick) * 0.6F) * 0.12F;
        float outerHalf = pulse * 0.5F;
        float innerHalf = pulse * 0.34F;
        int fullBright = 15728880;

        PoseStack.Pose last = poseStack.last();
        Matrix4f mat = last.pose();
        Matrix3f norm = last.normal();

        // Outer blazing crimson fire halo
        VertexConsumer outer = buffer.getBuffer(RenderType.entityTranslucentEmissive(OUTER_FIRE));
        quad(outer, mat, norm, outerHalf, 0.0F, fullBright);

        // Inner intense golden-white core slightly in front
        VertexConsumer inner = buffer.getBuffer(RenderType.entityTranslucentEmissive(INNER_CORE));
        quad(inner, mat, norm, innerHalf, 0.02F, fullBright);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void quad(VertexConsumer vc, Matrix4f mat, Matrix3f norm, float half, float z, int light) {
        vc.vertex(mat, -half, -half, z).color(255, 255, 255, 255).uv(0.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0.0F, 1.0F, 0.0F).endVertex();
        vc.vertex(mat,  half, -half, z).color(255, 255, 255, 255).uv(1.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0.0F, 1.0F, 0.0F).endVertex();
        vc.vertex(mat,  half,  half, z).color(255, 255, 255, 255).uv(1.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0.0F, 1.0F, 0.0F).endVertex();
        vc.vertex(mat, -half,  half, z).color(255, 255, 255, 255).uv(0.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(YokaiFireballEntity entity) {
        return OUTER_FIRE;
    }
}
