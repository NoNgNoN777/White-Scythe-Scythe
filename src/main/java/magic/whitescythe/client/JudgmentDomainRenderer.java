package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.entity.JudgmentDomainEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the Judgment Domain: a border of light that hugs the floor, a slowly turning dashed ring inside it, and
 * crystal shards drifting around the edge. The border is drawn in as the pillars rise and fades with them.
 */
public class JudgmentDomainRenderer extends EntityRenderer<JudgmentDomainEntity> {
    private static final ResourceLocation TEXTURE = WhiteScytheCore.id("textures/item/white_scythe_07.png");
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float LIFT = 0.03f;
    private static final int[] WHITE = {240, 252, 255};
    private static final int[] CYAN = {128, 224, 255};
    private static final int SHARDS = 14;
    private static final int DASHES = 12;
    private static final int DASH_PARTS = 4;

    public JudgmentDomainRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(JudgmentDomainEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float fade = entity.getFade(partialTick);
        if (fade <= 0.01f) {
            return;
        }
        float age = entity.tickCount + partialTick;
        float radius = entity.getRadius();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));

        border(entity, vc, poseStack.last(), age, radius, fade);
        dashes(entity, vc, poseStack.last(), age, radius * JudgmentDomainEntity.RINGS[1], fade);
        shards(entity, vc, poseStack, age, radius * JudgmentDomainEntity.RINGS[2], fade);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void border(JudgmentDomainEntity entity, VertexConsumer vc, PoseStack.Pose pose,
                               float age, float radius, float fade) {
        int points = JudgmentDomainEntity.RING_POINTS;
        for (int i = 0; i < points; i++) {
            float y = entity.groundAt(0, i);
            float drawn = clamp((age / 18.0f * points - i) / 8.0f);
            if (Float.isNaN(y) || drawn <= 0.0f) {
                continue;
            }
            float a0 = TAU * i / points;
            float a1 = TAU * (i + 1) / points;
            float glow = fade * drawn * (0.8f + 0.2f * (float) Math.sin(age * 0.07f + a0 * 3.0f));
            CrystalShapes.floorStrip(vc, pose, a0, a1, radius - 0.75f, radius - 0.05f, y + LIFT, CYAN, 0, (int) (95 * glow));
            CrystalShapes.floorStrip(vc, pose, a0, a1, radius - 0.05f, radius + 0.05f, y + LIFT, WHITE, (int) (235 * glow), (int) (235 * glow));
        }
    }

    private static void dashes(JudgmentDomainEntity entity, VertexConsumer vc, PoseStack.Pose pose,
                               float age, float radius, float fade) {
        float turn = -age * 0.007f;
        float part = TAU / DASHES * 0.62f / DASH_PARTS;
        int alpha = (int) (150 * fade * clamp((age - 10.0f) / 14.0f));
        for (int i = 0; i < DASHES * DASH_PARTS; i++) {
            float a0 = turn + TAU * (i / DASH_PARTS) / DASHES + part * (i % DASH_PARTS);
            float y = entity.groundAt(1, a0 + part * 0.5f);
            if (!Float.isNaN(y)) {
                CrystalShapes.floorStrip(vc, pose, a0, a0 + part, radius - 0.04f, radius + 0.04f, y + LIFT, CYAN, alpha, alpha);
            }
        }
    }

    private static void shards(JudgmentDomainEntity entity, VertexConsumer vc, PoseStack poseStack,
                               float age, float radius, float fade) {
        for (int i = 0; i < SHARDS; i++) {
            // Uneven spacing, height and size, so the shards drift like debris rather than turn like a machine
            float uneven = (float) Math.sin(i * 12.9898f) * 0.5f;
            float angle = TAU * (i + uneven * 0.55f) / SHARDS + age * 0.011f + (float) Math.sin(age * 0.013f + i * 1.7f) * 0.07f;
            float y = entity.groundAt(2, angle);
            float grow = fade * clamp((age - 8.0f - i) / 10.0f);
            if (Float.isNaN(y) || grow <= 0.01f) {
                continue;
            }
            float r = radius + uneven * 0.7f;
            float scale = grow * (0.85f + uneven * 0.5f);
            poseStack.pushPose();
            poseStack.translate(Math.cos(angle) * r,
                    y + 0.55f + uneven * 0.3f + (float) Math.sin(age * 0.055f + i * 2.1f) * 0.12f, Math.sin(angle) * r);
            poseStack.mulPose(Axis.ZP.rotationDegrees(uneven * 28.0f));
            poseStack.mulPose(Axis.YP.rotationDegrees(age * (1.0f + uneven * 0.8f) + i * 53.0f));
            poseStack.scale(scale, scale, scale);
            CrystalShapes.shard(vc, poseStack.last(), 0.1f, 0.3f, 0.19f, 225);
            poseStack.popPose();
        }
    }

    private static float clamp(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    @Override
    public ResourceLocation getTextureLocation(JudgmentDomainEntity entity) {
        return TEXTURE;
    }
}
