package com.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * Fixed R196 icon transform, not a user-tunable display transform.
 * Canonical: bfj:339-340, 376-378, 56-62, 99-113; bil:31-40, 73-96.
 * Only scoped right-main-hand, non-use rendering enters this adapter.
 */
public final class MiteFirstPersonItemTransform {
	private MiteFirstPersonItemTransform() {
	}

	private static boolean active;
	private static boolean flippedRod;

	public record Saved(boolean active, boolean flippedRod) {
	}

	public static boolean active() {
		return active;
	}

	public static Saved begin(boolean rod) {
		Saved saved = new Saved(active, flippedRod);
		active = true;
		flippedRod = rod;
		return saved;
	}

	public static void end(Saved saved) {
		active = saved.active();
		flippedRod = saved.flippedRod();
	}

	/** bfj:324-340, preserving separate translations and Y rotations. */
	public static void applyArmTransform(PoseStack.Pose pose, float attack, float inverseArmHeight) {
		float zSwing = com.mite.content.MiteR196Math.sin(attack * (float) Math.PI);
		float xzSwing = com.mite.content.MiteR196Math.sin((float) Math.sqrt(attack) * (float) Math.PI);
		pose.translate(-xzSwing * 0.4F,
			com.mite.content.MiteR196Math.sin((float) Math.sqrt(attack) * (float) Math.PI * 2.0F) * 0.2F,
			-zSwing * 0.2F);
		pose.translate(0.7F * 0.8F, -0.65F * 0.8F - inverseArmHeight * 0.6F, -0.9F * 0.8F);
		pose.rotateDegrees(Axis.YP, 45.0F);
		float ySwing = com.mite.content.MiteR196Math.sin(attack * attack * (float) Math.PI);
		pose.rotateDegrees(Axis.YP, -ySwing * 20.0F);
		pose.rotateDegrees(Axis.ZP, -xzSwing * 20.0F);
		pose.rotateDegrees(Axis.XP, -xzSwing * 80.0F);
	}

	public static void applyIconTransform(PoseStack.Pose pose) {
		// bfj:339-340. The modern arm chain does NOT already include this scale.
		pose.scale(0.4F, 0.4F, 0.4F);
		// bfj:376-378; yc.o_() is false, only xv/ws override it to true.
		if (flippedRod) {
			pose.rotateDegrees(Axis.YP, 180.0F);
		}
		// bfj:56-61, in original post-multiplication order.
		pose.translate(0.0F, -0.3F, 0.0F);
		pose.scale(1.5F, 1.5F, 1.5F);
		pose.rotateDegrees(Axis.YP, 50.0F);
		pose.rotateDegrees(Axis.ZP, 335.0F);
		pose.translate(-0.9375F, -0.0625F, 0.0F);

		// Geometry adapter, AFTER the canonical chain (not an extra item yaw).
		// R196: x=1-u, y=1-v, z=0 (front) / -1/16 (back).
		// Modern generated icon: x=u, y=1-v, z=7.5/16 (north) / 8.5/16 (south).
		// Therefore (x,y,z) -> (1-x,y,7.5/16-z), a proper Y half-turn.
		// Positive determinant preserves face winding and transforms normals as well.
		pose.translate(1.0F, 0.0F, 0.46875F);
		pose.rotateDegrees(Axis.YP, 180.0F);
	}
}
