package com.wolfboss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wolfboss.WolfBossMod;
import com.wolfboss.entity.YokaiDanmakuEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renders Touhou-style glowing round Danmaku orbs (~0.85 blocks diameter)
 * as camera-facing fullbright emissive billboards (white core + vibrant colored glow halo).
 */
public class YokaiDanmakuRenderer extends EntityRenderer<YokaiDanmakuEntity> {
    private static final ResourceLocation[] ORB_TEXTURES = new ResourceLocation[] {
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_0.png"), // 金 (Gold)
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_1.png"), // 紅 (Crimson)
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_2.png"), // 雷青 (Thunder Blue)
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_3.png"), // 妖紫 (Yokai Purple)
            new ResourceLocation(WolfBossMod.MODID, "textures/entity/danmaku_orb_4.png")  // 白炎 (White Flame)
    };

    public YokaiDanmakuRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(YokaiDanmakuEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.35D, 0.0D);
        // Face camera cleanly from every angle!
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        // ~0.85 block glowing Touhou orb with gentle pulse
        float pulse = 0.85F + (float) Math.sin((entity.tickCount + partialTick) * 0.45F) * 0.06F;
        float half = pulse * 0.5F;

        ResourceLocation tex = getTextureLocation(entity);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(tex));
        PoseStack.Pose last = poseStack.last();
        Matrix4f mat = last.pose();
        Matrix3f norm = last.normal();
        int fullBright = 15728880;

        vertex(vc, mat, norm, -half, -half, 0.0F, 0.0F, 1.0F, fullBright);
        vertex(vc, mat, norm,  half, -half, 0.0F, 1.0F, 1.0F, fullBright);
        vertex(vc, mat, norm,  half,  half, 0.0F, 1.0F, 0.0F, fullBright);
        vertex(vc, mat, norm, -half,  half, 0.0F, 0.0F, 0.0F, fullBright);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void vertex(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                               float x, float y, float z, float u, float v, int light) {
        vc.vertex(mat, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(norm, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(YokaiDanmakuEntity entity) {
        int idx = Math.floorMod(entity.getColorIndex(), ORB_TEXTURES.length);
        return ORB_TEXTURES[idx];
    }
}
