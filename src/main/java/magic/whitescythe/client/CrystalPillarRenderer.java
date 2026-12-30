package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
 * Floating pillars (spawned over > 3 blocks of open air) add a pointed underside, slow hover spin, and a small rune ring.
 */
public class CrystalPillarRenderer extends EntityRenderer<CrystalPillarEntity> {
    private static final ResourceLocation TEXTURE = CrystalShapes.TEXTURE;
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float FLOAT_TIP = 0.65f;
    private static final int[] WHITE = {245, 253, 255};
    private static final int[] CYAN = {128, 224, 255};
    private static final int RING_SEGMENTS = 16;
    private static final int INNER_DASHES = 4;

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

        boolean floating = entity.isFloating();
        float height = entity.getPillarHeight() * rise;
        float baseHalf = 0.24f * (0.4f + 0.6f * fade);
        float tipHalf = 0.03f;
        int alpha = (int) (225 * fade);

        // Cyan-white crystal facet tile [16,0..32,16]
        float u0 = 16.0f / 64.0f;
        float u1 = 32.0f / 64.0f;
        float v0 = 0.0f;
        float v1 = 16.0f / 64.0f;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        float bob = floating ? (float) Math.sin(age * 0.07f + entity.getId() * 1.7f) * 0.14f : 0.0f;
        if (floating) {
            renderSupportRing(vc, poseStack, age, rise, fade, bob);
        }

        poseStack.pushPose();
        if (floating) {
            poseStack.translate(0.0f, 0.22f + bob, 0.0f);
        } else {
            poseStack.translate(0.0f, -0.12f, 0.0f); // rooted, so a leaning base shows no gap
        }
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getTiltX()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getTiltZ()));
        float spin = floating ? age * (entity.isPlanted() ? 1.2f : 2.2f) : (entity.isPlanted() ? 0.0f : age * 1.5f);
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getYRot() + spin));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // 4 tapered obelisk sides
        quad(vc, mat, pose, -baseHalf, 0,  baseHalf,  baseHalf, 0,  baseHalf,  tipHalf, height,  tipHalf, -tipHalf, height,  tipHalf, u0, v0, u1, v1,  0, 0.2f,  1, alpha, light, overlay);
        quad(vc, mat, pose,  baseHalf, 0, -baseHalf, -baseHalf, 0, -baseHalf, -tipHalf, height, -tipHalf,  tipHalf, height, -tipHalf, u0, v0, u1, v1,  0, 0.2f, -1, alpha, light, overlay);
        quad(vc, mat, pose,  baseHalf, 0,  baseHalf,  baseHalf, 0, -baseHalf,  tipHalf, height, -tipHalf,  tipHalf, height,  tipHalf, u0, v0, u1, v1,  1, 0.2f,  0, alpha, light, overlay);
        quad(vc, mat, pose, -baseHalf, 0, -baseHalf, -baseHalf, 0,  baseHalf, -tipHalf, height,  tipHalf, -tipHalf, height, -tipHalf, u0, v0, u1, v1, -1, 0.2f,  0, alpha, light, overlay);

        if (floating) {
            float downTip = FLOAT_TIP * rise;
            float lowHalf = 0.02f;
            // Lower pointed spire (CCW winding so normals point outward & slightly down for shaders)
            lowerQuad(vc, mat, pose,  baseHalf, 0,  baseHalf, -baseHalf, 0,  baseHalf, -lowHalf, -downTip,  lowHalf,  lowHalf, -downTip,  lowHalf, u0, v0, u1, v1,  0, -0.35f,  1, alpha, light, overlay);
            lowerQuad(vc, mat, pose, -baseHalf, 0, -baseHalf,  baseHalf, 0, -baseHalf,  lowHalf, -downTip, -lowHalf, -lowHalf, -downTip, -lowHalf, u0, v0, u1, v1,  0, -0.35f, -1, alpha, light, overlay);
            lowerQuad(vc, mat, pose,  baseHalf, 0, -baseHalf,  baseHalf, 0,  baseHalf,  lowHalf, -downTip,  lowHalf,  lowHalf, -downTip, -lowHalf, u0, v0, u1, v1,  1, -0.35f,  0, alpha, light, overlay);
            lowerQuad(vc, mat, pose, -baseHalf, 0,  baseHalf, -baseHalf, 0, -baseHalf, -lowHalf, -downTip, -lowHalf, -lowHalf, -downTip,  lowHalf, u0, v0, u1, v1, -1, -0.35f,  0, alpha, light, overlay);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void renderSupportRing(VertexConsumer vc, PoseStack poseStack,
                                          float age, float rise, float fade, float bob) {
        float vis = fade * rise;
        if (vis <= 0.01f) {
            return;
        }
        float ringY = 0.22f - FLOAT_TIP * rise - 0.14f + bob * 0.45f;
        float outerScale = 0.5f + 0.5f * rise;
        float outerTurn = age * 0.045f;
        float innerTurn = -age * 0.075f;
        int outerGlow = (int) (210 * vis);
        int haloGlow = (int) (105 * vis);
        int dashGlow = (int) (185 * vis);

        poseStack.pushPose();
        poseStack.translate(0.0f, ringY, 0.0f);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < RING_SEGMENTS; i++) {
            float a0 = outerTurn + TAU * i / RING_SEGMENTS;
            float a1 = outerTurn + TAU * (i + 1) / RING_SEGMENTS;
            CrystalShapes.floorStrip(vc, pose, a0, a1, 0.30f * outerScale, 0.44f * outerScale, 0.0f, CYAN, 0, haloGlow);
            CrystalShapes.floorStrip(vc, pose, a0, a1, 0.44f * outerScale, 0.49f * outerScale, 0.0f, WHITE, outerGlow, outerGlow);
        }
        float dashArc = TAU / INNER_DASHES * 0.58f;
        for (int i = 0; i < INNER_DASHES; i++) {
            float a0 = innerTurn + TAU * i / INNER_DASHES;
            CrystalShapes.floorStrip(vc, pose, a0, a0 + dashArc, 0.24f * outerScale, 0.29f * outerScale, -0.02f, CYAN, dashGlow, dashGlow);
        }
        poseStack.popPose();
    }

    private static void lowerQuad(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                                  float x1, float y1, float z1,
                                  float x2, float y2, float z2,
                                  float x3, float y3, float z3,
                                  float x4, float y4, float z4,
                                  float u0, float v0, float u1, float v1,
                                  float nx, float ny, float nz,
                                  int alpha, int light, int overlay) {
        vc.addVertex(mat, x1, y1, z1).setColor(235, 250, 255, alpha).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(235, 250, 255, alpha).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(175, 226, 255, alpha).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x4, y4, z4).setColor(175, 226, 255, alpha).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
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
