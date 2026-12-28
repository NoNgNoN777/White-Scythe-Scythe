package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.entity.CrystalPillarEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Renders a rising, tapered emissive white-cyan crystal obelisk for Stage 5, Air-Forged Judgment and the Judgment Domain.
 */
public class CrystalPillarRenderer extends EntityRenderer<CrystalPillarEntity> {
    private static final ResourceLocation TEXTURE =
            WhiteScytheCore.id("textures/item/white_scythe_07.png");

    public CrystalPillarRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(CrystalPillarEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float age = entity.tickCount + partialTick - entity.getDelay();
        if (age <= 0.0f) {
            return;
        }
        float left = entity.getEndAt() - entity.level().getGameTime() - partialTick;
        float fadeTicks = entity.isPlanted() ? 20.0f : 8.0f;

        // Fast erupt (0..4 ticks), hold, then smooth dissolve
        float rise = Math.min(1.0f, age / 4.0f);
        rise = 1.0f - (1.0f - rise) * (1.0f - rise); // ease-out quad
        float fade = Math.max(0.0f, Math.min(1.0f, left / fadeTicks));
        if (fade <= 0.01f) {
            return;
        }

        float height = entity.getPillarHeight() * rise;
        float baseHalf = 0.24f * (0.4f + 0.6f * fade);
        float tipHalf = 0.03f;
        int alpha = (int) (225 * fade);

        poseStack.pushPose();
        poseStack.translate(0.0f, -0.12f, 0.0f); // rooted, so a leaning base shows no gap
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getTiltX()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getTiltZ()));
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getYRot() + (entity.isPlanted() ? 0.0f : age * 1.5f)));

        // Cyan-white crystal facet tile [16,0..32,16]
        float u0 = 16.0f / 64.0f;
        float u1 = 32.0f / 64.0f;
        float v0 = 0.0f;
        float v1 = 16.0f / 64.0f;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        // 4 tapered obelisk sides
        quad(vc, mat, pose, -baseHalf, 0,  baseHalf,  baseHalf, 0,  baseHalf,  tipHalf, height,  tipHalf, -tipHalf, height,  tipHalf, u0, v0, u1, v1,  0, 0.2f,  1, alpha, light, overlay);
        quad(vc, mat, pose,  baseHalf, 0, -baseHalf, -baseHalf, 0, -baseHalf, -tipHalf, height, -tipHalf,  tipHalf, height, -tipHalf, u0, v0, u1, v1,  0, 0.2f, -1, alpha, light, overlay);
        quad(vc, mat, pose,  baseHalf, 0,  baseHalf,  baseHalf, 0, -baseHalf,  tipHalf, height, -tipHalf,  tipHalf, height,  tipHalf, u0, v0, u1, v1,  1, 0.2f,  0, alpha, light, overlay);
        quad(vc, mat, pose, -baseHalf, 0, -baseHalf, -baseHalf, 0,  baseHalf, -tipHalf, height,  tipHalf, -tipHalf, height, -tipHalf, u0, v0, u1, v1, -1, 0.2f,  0, alpha, light, overlay);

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
                             int alpha, int light, int overlay) {
        vc.addVertex(mat, x1, y1, z1).setColor(235, 250, 255, alpha).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(235, 250, 255, alpha).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(255, 255, 255, alpha).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x4, y4, z4).setColor(255, 255, 255, alpha).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(CrystalPillarEntity entity) {
        return TEXTURE;
    }
}
