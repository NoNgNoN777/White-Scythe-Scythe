package magic.whitescythe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import magic.whitescythe.WhiteScytheCore;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Small glowing shapes shared by the entity renderers, textured with a dedicated crystal sheet.
 * Kept separate from {@code textures/item/white_scythe_07.png} so GeckoLib's AutoGlowingTexture
 * never strips alpha from the crystal tile when the Awakened scythe is rendered.
 */
final class CrystalShapes {
    static final ResourceLocation TEXTURE = WhiteScytheCore.id("textures/entity/crystal.png");
    private static final float U0 = 16.0f / 64.0f;
    private static final float U1 = 32.0f / 64.0f;
    private static final float V0 = 0.0f;
    private static final float V1 = 16.0f / 64.0f;

    // Neighbouring facets differ in brightness, so a fullbright crystal still reads as a solid
    private static final int[][] FACETS = {{255, 255, 255}, {196, 234, 250}, {232, 249, 255}, {160, 218, 244}};

    private CrystalShapes() {}

    /** A four-sided crystal pointed at both ends, centred on the origin and standing along Y. */
    static void shard(VertexConsumer vc, PoseStack.Pose pose, float radius, float up, float down, int alpha) {
        float[][] rim = {{radius, 0.0f}, {0.0f, radius}, {-radius, 0.0f}, {0.0f, -radius}};
        for (int i = 0; i < 4; i++) {
            float[] a = rim[i];
            float[] b = rim[(i + 1) % 4];
            float nx = (a[0] + b[0]) * 0.5f / radius;
            float nz = (a[1] + b[1]) * 0.5f / radius;
            facet(vc, pose, a, b, up, FACETS[i], alpha, nx, 0.4f, nz);
            facet(vc, pose, b, a, -down, FACETS[(i + 1) % 4], alpha, nx, -0.4f, nz);
        }
    }

    private static void facet(VertexConsumer vc, PoseStack.Pose pose, float[] a, float[] b, float tipY,
                              int[] tint, int alpha, float nx, float ny, float nz) {
        float um = (U0 + U1) * 0.5f;
        // Counter-clockwise winding so face normals point outward for shaderpacks
        vertex(vc, pose, b[0], 0.0f, b[1], tint, alpha, U1, V1, nx, ny, nz);
        vertex(vc, pose, a[0], 0.0f, a[1], tint, alpha, U0, V1, nx, ny, nz);
        vertex(vc, pose, 0.0f, tipY, 0.0f, tint, alpha, um, V0, nx, ny, nz);
        vertex(vc, pose, 0.0f, tipY, 0.0f, tint, alpha, um, V0, nx, ny, nz);
    }

    /** A flat strip on the floor between two angles; each edge has its own opacity, so light can fade across it. */
    static void floorStrip(VertexConsumer vc, PoseStack.Pose pose, float a0, float a1, float inner, float outer,
                           float y, int[] tint, int innerAlpha, int outerAlpha) {
        float c0 = (float) Math.cos(a0);
        float s0 = (float) Math.sin(a0);
        float c1 = (float) Math.cos(a1);
        float s1 = (float) Math.sin(a1);
        vertex(vc, pose, c0 * inner, y, s0 * inner, tint, innerAlpha, U0, V1, 0.0f, 1.0f, 0.0f);
        vertex(vc, pose, c1 * inner, y, s1 * inner, tint, innerAlpha, U1, V1, 0.0f, 1.0f, 0.0f);
        vertex(vc, pose, c1 * outer, y, s1 * outer, tint, outerAlpha, U1, V0, 0.0f, 1.0f, 0.0f);
        vertex(vc, pose, c0 * outer, y, s0 * outer, tint, outerAlpha, U0, V0, 0.0f, 1.0f, 0.0f);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, int[] tint, int alpha,
                               float u, float v, float nx, float ny, float nz) {
        vc.addVertex(pose.pose(), x, y, z).setColor(tint[0], tint[1], tint[2], alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }
}
