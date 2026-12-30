package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.combat.ScytheCooldowns;
import magic.whitescythe.item.ScytheTier;
import magic.whitescythe.item.WhiteScytheItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib item renderer for the White Scythe; every tier has its own model and texture.
 * - Awakened and Transcendent use AutoGlowingGeoLayer with their _glowmask.png for dark glow & Iris Shaders Bloom.
 *   The Dormant blade is sealed: it has no glowmask and takes normal light.
 * - Dynamically hides detached crystal cubes on the blade while they are spent in the Judgment Mark combo.
 * - Smoothly raises the scythe into a diagonal guard in first-person right hand during the parry window,
 *   without disturbing third-person Better Combat two-handed grip or GUI item icons.
 */
public class WhiteScytheRenderer extends GeoItemRenderer<WhiteScytheItem> {
    private float parryPoseBlend = 0.0f;
    private long lastParryFrameNanos = 0L;

    public WhiteScytheRenderer(ScytheTier tier) {
        super(new WhiteScytheModel(tier));
        if (tier != ScytheTier.DORMANT) {
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    @Override
    public void preRender(PoseStack poseStack, WhiteScytheItem animatable, BakedGeoModel model,
                          @Nullable MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, colour);

        // GeoItemRenderer translates by (0.5, 0.51, 0.5) on the initial pass;
        // shift Y back by -0.51 so our geo origin (0,0,0) aligns 1:1 with java_block (8,0,8) display transforms.
        if (!isReRender) {
            poseStack.translate(0.0f, -0.51f, 0.0f);
            applyFirstPersonParryPose(poseStack);
        }

        // Hide crystal cubes that have been launched to detonate in the current Judgment Mark cycle
        ItemStack stack = getCurrentItemStack();
        int spent = (stack != null && !stack.isEmpty())
                ? stack.getOrDefault(WhiteScytheCore.SPENT_CUBES.get(), 0)
                : 0;

        setBoneHidden(model, "hero_cube_5_tip", spent >= 1);
        setBoneHidden(model, "hero_cube_4_lower", spent >= 2);
        setBoneHidden(model, "hero_cube_3_mid", spent >= 3);
        setBoneHidden(model, "hero_cube_2_upper", spent >= 4);
        setBoneHidden(model, "hero_cube_1_shoulder", spent >= 5);
    }

    /**
     * Raises the scythe into a clean diagonal guard in First-Person Right Hand while the parry window is active.
     * Third-Person (F5) is driven by {@link ParryPlayerAnimator} when PlayerAnimator is installed, so we never
     * twist the scythe out of Better Combat's hands or disturb GUI / Item Frame renders.
     *
     * Local axes after the item display JSON's Y = -90 deg rotation (with GeckoLib X inversion):
     *   -X = forward, +Y = up along shaft, +Z = left across screen.
     */
    private void applyFirstPersonParryPose(PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        boolean isRightMain = player.getMainArm() == HumanoidArm.RIGHT;
        ItemDisplayContext expected = isRightMain
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (this.renderPerspective != expected || getCurrentItemStack() != player.getMainHandItem()) {
            return;
        }

        long activeUntil = ScytheCooldowns.of(player).parryActiveUntil();
        // Allow small gameTime drift on SMP; server clears parryActiveUntil to 0 immediately when window ends
        boolean parrying = activeUntil > 0L && mc.level.getGameTime() <= activeUntil + 20L;

        long nowNanos = System.nanoTime();
        if (this.lastParryFrameNanos != 0L && nowNanos - this.lastParryFrameNanos > 150_000_000L) {
            // Came back from F5 / hotbar swap: start clean instead of popping from a stale blend
            this.parryPoseBlend = 0.0f;
        }
        if (!mc.isPaused()) {
            float dt = (this.lastParryFrameNanos == 0L)
                    ? 0.016f
                    : Math.min(0.05f, (nowNanos - this.lastParryFrameNanos) / 1_000_000_000.0f);
            float target = parrying ? 1.0f : 0.0f;
            float speed = parrying ? 20.0f : 11.0f;
            this.parryPoseBlend += (target - this.parryPoseBlend) * Math.min(1.0f, dt * speed);
        }
        this.lastParryFrameNanos = nowNanos;
        if (this.parryPoseBlend < 0.002f) {
            this.parryPoseBlend = 0.0f;
            return;
        }

        float p = this.parryPoseBlend;
        float eased = p * p * (3.0f - 2.0f * p);
        float side = isRightMain ? 1.0f : -1.0f;

        poseStack.translate(-0.08f * eased, 0.08f * eased, 0.30f * eased * side);
        poseStack.mulPose(Axis.XP.rotationDegrees(42.0f * eased));
        poseStack.mulPose(Axis.YP.rotationDegrees(22.0f * eased * side));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-10.0f * eased * side));
    }

    private static void setBoneHidden(BakedGeoModel model, String boneName, boolean hidden) {
        model.getBone(boneName).ifPresent(bone -> bone.setHidden(hidden));
    }
}
