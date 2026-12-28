package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.item.ScytheTier;
import magic.whitescythe.item.WhiteScytheItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib item renderer for the White Scythe; every tier has its own model and texture.
 * - Awakened and Transcendent use AutoGlowingGeoLayer with their _glowmask.png for dark glow & Iris Shaders Bloom.
 *   The Dormant blade is sealed: it has no glowmask and takes normal light.
 * - Dynamically hides detached crystal cubes on the blade while they are spent in the Judgment Mark combo.
 */
public class WhiteScytheRenderer extends GeoItemRenderer<WhiteScytheItem> {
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

    private static void setBoneHidden(BakedGeoModel model, String boneName, boolean hidden) {
        model.getBone(boneName).ifPresent(bone -> bone.setHidden(hidden));
    }
}
