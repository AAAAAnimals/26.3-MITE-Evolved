package com.mite.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;

/**
 * R196 {@code biu.java:6-94} beacon beam, redrawn with canonical constants.
 *
 * <p>R196: height = {@code 256 * level} (256/512/768/1024), no distance based thickening,
 * all-white colour, the inner layer radius 0.2, the outer square layer spanning 0.2..0.8,
 * and the texture scroll driven by the continuous world time.
 */
public final class MiteBeaconBeam {
    private static final float INNER_RADIUS = 0.2F;
    private static final int SOLID_COLOR = ARGB.color(255, 255, 255, 255);
    private static final int GLOW_COLOR = ARGB.color(32, 255, 255, 255);

    private MiteBeaconBeam() {
    }

    public static void render(BeaconRenderState state, PoseStack poseStack,
                              SubmitNodeCollector collector, int levels, float time) {
        if (levels <= 0) {
            return;
        }
        float height = 256.0F * levels;
        float scroll = -time * 0.2F - (float) Math.floor(-time * 0.1F);
        float vBottom = -1.0F + scroll;
        float vSolidTop = height * (0.5F / INNER_RADIUS) + vBottom;
        float vGlowTop = height + vBottom;
        float rotation = time * 0.025F * (1.0F - (1 & 1) * 2.5F);

        float[][] inner = new float[4][2];
        for (int i = 0; i < 4; i++) {
            double angle = rotation + Math.PI * 3.0 / 4.0 + i * Math.PI / 2.0;
            inner[i][0] = 0.5F + (float) Math.cos(angle) * INNER_RADIUS;
            inner[i][1] = 0.5F + (float) Math.sin(angle) * INNER_RADIUS;
        }
        // canonical corner order: 3/4 pi (c1), 1/4 pi (c2), 5/4 pi (c3), 7/4 pi (c4)
        float[][] c = new float[][] {inner[0], inner[3], inner[2], inner[1]};

        float[][] outer = new float[][] {{0.2F, 0.2F}, {0.8F, 0.2F}, {0.8F, 0.8F}, {0.2F, 0.8F}};

        final float vSolidTopF = vSolidTop;
        final float vGlowTopF = vGlowTop;
        final float vBottomF = vBottom;

        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(BeaconRenderer.BEAM_LOCATION, false),
                (pose, buffer) -> {
                    quad(pose, buffer, SOLID_COLOR, c[0], c[1], 0.0F, height, 1.0F, 0.0F, vSolidTopF, vBottomF);
                    quad(pose, buffer, SOLID_COLOR, c[3], c[2], 0.0F, height, 1.0F, 0.0F, vSolidTopF, vBottomF);
                    quad(pose, buffer, SOLID_COLOR, c[1], c[3], 0.0F, height, 1.0F, 0.0F, vSolidTopF, vBottomF);
                    quad(pose, buffer, SOLID_COLOR, c[2], c[0], 0.0F, height, 1.0F, 0.0F, vSolidTopF, vBottomF);
                });

        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(BeaconRenderer.BEAM_LOCATION, true),
                (pose, buffer) -> {
                    quad(pose, buffer, GLOW_COLOR, outer[0], outer[1], 0.0F, height, 1.0F, 0.0F, vGlowTopF, vBottomF);
                    quad(pose, buffer, GLOW_COLOR, outer[2], outer[3], 0.0F, height, 1.0F, 0.0F, vGlowTopF, vBottomF);
                    quad(pose, buffer, GLOW_COLOR, outer[1], outer[2], 0.0F, height, 1.0F, 0.0F, vGlowTopF, vBottomF);
                    quad(pose, buffer, GLOW_COLOR, outer[3], outer[0], 0.0F, height, 1.0F, 0.0F, vGlowTopF, vBottomF);
                });
    }

    /**
     * Emits one canonical quad: {@code (a, u2, vTop) (a, u2, vBottom) (b, u1, vBottom) (b, u1, vTop)}.
     */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, float[] a, float[] b,
                             float yStart, float height, float u2, float u1, float vTop, float vBottom) {
        float yEnd = yStart + height;
        vertex(pose, buffer, color, a[0], yEnd, a[1], u2, vTop);
        vertex(pose, buffer, color, a[0], yStart, a[1], u2, vBottom);
        vertex(pose, buffer, color, b[0], yStart, b[1], u1, vBottom);
        vertex(pose, buffer, color, b[0], yEnd, b[1], u1, vTop);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int color,
                               float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
