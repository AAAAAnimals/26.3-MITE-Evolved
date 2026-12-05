package com.mite.content;

/** R196 sq:263-294/341-359: one propulsion step and hull heading, shared by both sides. */
public final class MiteBoatMotion {
	private MiteBoatMotion() { }

	public record Horizontal(double x, double z, double acceleration) { }

	/** wm:78: place the hull on one of the four cardinal headings. */
	public static float placementYaw(float playerYaw) {
		return ((((int) Math.floor(playerYaw * 4.0F / 360.0F + 0.5)) & 3) - 1) * 90;
	}

	/** sq:191-198: legacy posY is 0.3 above the modern bounding-box origin. */
	public static double waterSampleY(double modernY, int tick, float phase, int slice) {
		float wave = (float) (Math.sin(tick * 0.1F + phase) * 0.05F);
		float offset = slice * (0.2F / 10) - 0.25F + wave;
		return modernY + (double) 0.3F + offset;
	}

	public static Horizontal propel(double x, double z, float forward, float riderYaw, double acceleration) {
		double before = Math.sqrt(x * x + z * z);
		if (forward > 0.0F) {
			double angle = riderYaw * (float) Math.PI / 180.0F;
			x += -Math.sin(angle) * acceleration * 0.05F;
			z += Math.cos(angle) * acceleration * 0.05F;
		} else if (forward < 0.0F) {
			x *= 0.98F;
			z *= 0.98F;
		}
		double speed = Math.sqrt(x * x + z * z);
		if (speed > 0.25) {
			double scale = 0.25 / speed;
			x *= scale;
			z *= scale;
			speed = 0.25;
		}
		if (speed > before && acceleration < 0.25) {
			acceleration += (0.25 - acceleration) / (0.25 * 100.0);
			if (acceleration > 0.25) acceleration = 0.25;
		} else {
			acceleration -= (acceleration - 0.07) / (0.25 * 100.0);
			if (acceleration < 0.07) acceleration = 0.07;
		}
		return new Horizontal(x, z, acceleration);
	}

	/** The legacy hull's X axis points against displacement; the renderer does not add the modern 90-degree turn. */
	public static float heading(float yaw, double previousMinusX, double previousMinusZ) {
		double target = yaw;
		if (previousMinusX * previousMinusX + previousMinusZ * previousMinusZ > 0.001) {
			target = (float) (Math.atan2(previousMinusZ, previousMinusX) * 180.0 / Math.PI);
		}
		double difference = (target - yaw) % 360.0;
		if (difference >= 180.0) difference -= 360.0;
		if (difference < -180.0) difference += 360.0;
		return (float) (yaw + Math.max(-20.0, Math.min(20.0, difference)));
	}
}
