package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import magic.whitescythe.entity.JudgmentDomainEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the Judgment Domain: a border of light that hugs the floor, a slowly turning dashed ring inside it, and
 * crystal shards drifting around the edge. The border is drawn in as the pillars rise and fades with them.
 */
public class JudgmentDomainRenderer extends EntityRenderer<JudgmentDomainEntity> {
    private static final ResourceLocation TEXTURE = CrystalShapes.TEXTURE;
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float LIFT = 0.03f;
    private static final int[] WHITE = {240, 252, 255};
    private static final int[] CYAN = {128, 224, 255};
    private static final int SHARDS = JudgmentDomainEntity.SHARDS;
    private static final int DASHES = 12;
    private static final int DASH_PARTS = 4;
    private static final Vector3f UP = new Vector3f(0.0f, 1.0f, 0.0f);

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
        shards(entity, vc, poseStack, age, partialTick, radius * JudgmentDomainEntity.RINGS[2], fade);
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
                               float age, float partialTick, float radius, float fade) {
        for (int i = 0; i < SHARDS; i++) {
            float uneven = JudgmentDomainEntity.shardUneven(i);
            float baseScale = 0.85f + uneven * 0.5f;
            JudgmentDomainEntity.ShardStrike strike = entity.getShardStrike(i);
            if (strike != null) {
                float elapsed = age - strike.startTick;
                if (elapsed < JudgmentDomainEntity.SHARD_FLIGHT_TICKS) {
                    Entity target = entity.level().getEntity(strike.targetId);
                    Vec3 goalLocal = (target != null && target.isAlive())
                            ? target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.55, 0.0).subtract(entity.position())
                            : strike.lastGoalLocal;
                    Vec3 pos = strike.posAt(elapsed, goalLocal);
                    Vec3 dir = strike.posAt(elapsed + 0.15f, goalLocal).subtract(strike.posAt(elapsed - 0.15f, goalLocal));
                    float scale = fade * baseScale * 1.15f;
                    if (scale <= 0.01f) {
                        continue;
                    }
                    poseStack.pushPose();
                    poseStack.translate(pos.x, pos.y, pos.z);
                    if (dir.lengthSqr() > 1.0e-6) {
                        poseStack.mulPose(new Quaternionf().rotationTo(UP, dir.normalize().toVector3f()));
                    }
                    poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0f + i * 53.0f));
                    poseStack.scale(scale, scale * 1.15f, scale);
                    CrystalShapes.shard(vc, poseStack.last(), 0.1f, 0.3f, 0.19f, 245);
                    poseStack.popPose();
                    continue;
                }
                if (elapsed < JudgmentDomainEntity.SHARD_TOTAL_TICKS) {
                    float u = clamp((elapsed - JudgmentDomainEntity.SHARD_REFORM_START)
                            / (float) (JudgmentDomainEntity.SHARD_TOTAL_TICKS - JudgmentDomainEntity.SHARD_REFORM_START));
                    float reform = u * (2.0f - u);
                    drawOrbitShard(entity, vc, poseStack, i, uneven, age, radius, fade * reform * baseScale);
                    continue;
                }
            }
            float grow = fade * JudgmentDomainEntity.shardGrow(i, age);
            drawOrbitShard(entity, vc, poseStack, i, uneven, age, radius, grow * baseScale);
        }
    }

    private static void drawOrbitShard(JudgmentDomainEntity entity, VertexConsumer vc, PoseStack poseStack,
                                       int i, float uneven, float age, float radius, float scale) {
        if (scale <= 0.01f) {
            return;
        }
        // Uneven spacing, height and size, so the shards drift like debris rather than turn like a machine
        float angle = JudgmentDomainEntity.shardAngle(i, age);
        float y = entity.shardBaseY(angle);
        float r = JudgmentDomainEntity.shardRadius(i, radius);
        poseStack.pushPose();
        poseStack.translate(Math.cos(angle) * r, y + JudgmentDomainEntity.shardHoverY(i, age), Math.sin(angle) * r);
        poseStack.mulPose(Axis.ZP.rotationDegrees(uneven * 28.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(age * (1.0f + uneven * 0.8f) + i * 53.0f));
        poseStack.scale(scale, scale, scale);
        CrystalShapes.shard(vc, poseStack.last(), 0.1f, 0.3f, 0.19f, 225);
        poseStack.popPose();
    }

    private static float clamp(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    @Override
    public ResourceLocation getTextureLocation(JudgmentDomainEntity entity) {
        return TEXTURE;
    }
}
