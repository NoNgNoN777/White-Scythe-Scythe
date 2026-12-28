package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.entity.JudgmentCubeEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Renders the detached spinning glowing crystal cube flying from the White Scythe blade.
 * Uses fullbright emissive rendering so it glows in the dark and triggers Iris Shaders Bloom.
 */
public class JudgmentCubeRenderer extends EntityRenderer<JudgmentCubeEntity> {
    private static final ResourceLocation TEXTURE =
            WhiteScytheCore.id("textures/item/white_scythe_07.png");

    public JudgmentCubeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(JudgmentCubeEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();

        float age = entity.tickCount + partialTick;
        float scale = entity.getCubeScale();
        int tier = entity.getTier();

        poseStack.scale(scale, scale, scale);
        float spinSpeed = 24.0f + tier * 6.0f;
        poseStack.mulPose(Axis.YP.rotationDegrees(age * spinSpeed));
        poseStack.mulPose(Axis.XP.rotationDegrees(age * (spinSpeed * 0.72f)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * (spinSpeed * 0.45f)));

        // Tile [0,0..16,16] for tiers 1-2, glowing cyan tile [16,0..32,16] for tiers 3-4
        float u0 = (tier >= 3) ? (16.0f / 64.0f) : 0.0f;
        float u1 = (tier >= 3) ? (32.0f / 64.0f) : (16.0f / 64.0f);
        float v0 = 0.0f;
        float v1 = 16.0f / 64.0f;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float h = 0.5f;

        // 6 faces of the glowing crystal cube
        quad(vc, mat, pose, -h, -h,  h,  h, -h,  h,  h,  h,  h, -h,  h,  h, u0, v0, u1, v1,  0,  0,  1, light, overlay);
        quad(vc, mat, pose,  h, -h, -h, -h, -h, -h, -h,  h, -h,  h,  h, -h, u0, v0, u1, v1,  0,  0, -1, light, overlay);
        quad(vc, mat, pose,  h, -h,  h,  h, -h, -h,  h,  h, -h,  h,  h,  h, u0, v0, u1, v1,  1,  0,  0, light, overlay);
        quad(vc, mat, pose, -h, -h, -h, -h, -h,  h, -h,  h,  h, -h,  h, -h, u0, v0, u1, v1, -1,  0,  0, light, overlay);
        quad(vc, mat, pose, -h,  h,  h,  h,  h,  h,  h,  h, -h, -h,  h, -h, u0, v0, u1, v1,  0,  1,  0, light, overlay);
        quad(vc, mat, pose, -h, -h, -h,  h, -h, -h,  h, -h,  h, -h, -h,  h, u0, v0, u1, v1,  0, -1,  0, light, overlay);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void quad(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float x4, float y4, float z4,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz,
                             int light, int overlay) {
        vc.addVertex(mat, x1, y1, z1).setColor(255, 255, 255, 245).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(255, 255, 255, 245).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(255, 255, 255, 245).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x4, y4, z4).setColor(255, 255, 255, 245).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(JudgmentCubeEntity entity) {
        return TEXTURE;
    }
}
