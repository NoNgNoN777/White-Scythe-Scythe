package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.entity.OrbitalCrystalEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws an Orbital Judgment crystal: upright and turning slowly in orbit, point first when it is sent out. */
public class OrbitalCrystalRenderer extends EntityRenderer<OrbitalCrystalEntity> {
    private static final ResourceLocation TEXTURE = WhiteScytheCore.id("textures/item/white_scythe_07.png");
    private static final Vector3f UP = new Vector3f(0.0f, 1.0f, 0.0f);

    public OrbitalCrystalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(OrbitalCrystalEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float scale = entity.getScale(partialTick);
        if (scale <= 0.01f) {
            return;
        }
        int index = entity.getIndex();
        float age = entity.tickCount + partialTick;

        poseStack.pushPose();
        Vec3 step = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
        if (entity.isLaunched() && step.lengthSqr() > 1.0e-4) {
            poseStack.mulPose(new Quaternionf().rotationTo(UP, step.normalize().toVector3f()));
            scale *= 1.15f;
        } else {
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(age * 0.06f + index * 1.9f) * 9.0f));
            poseStack.mulPose(Axis.XP.rotationDegrees((float) Math.cos(age * 0.05f + index * 2.6f) * 9.0f));
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(age * (3.0f + index * 0.4f) + index * 40.0f));
        poseStack.scale(scale, scale, scale);

        float size = 1.0f + (index % 3 - 1) * 0.1f;
        CrystalShapes.shard(bufferSource.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE)), poseStack.last(),
                0.11f * size, 0.27f * size, 0.21f * size, 240);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(OrbitalCrystalEntity entity) {
        return TEXTURE;
    }
}
