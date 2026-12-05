package com.mite.client;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Util;
import org.joml.Matrix4f;

/** R196 foil uniforms, packed in the host TextureMat slot for the foil shaders only. */
public final class R196Glint {
	private static final ThreadLocal<Float> ARMOR_AGE = new ThreadLocal<>();

	private R196Glint() {}

	public static boolean isArmor(RenderType type) {
		return type.pipeline() == RenderPipelines.ARMOR_CUTOUT_NO_CULL_GLINT || type == RenderTypes.trimmedArmorGlint();
	}

	public static Float setArmorAge(float age) {
		Float previous = ARMOR_AGE.get();
		ARMOR_AGE.set(age);
		return previous;
	}

	public static void restoreArmorAge(Float previous) {
		if (previous == null) ARMOR_AGE.remove();
		else ARMOR_AGE.set(previous);
	}

	public static Matrix4f item() {
		long millis = Util.getMillis();
		return new Matrix4f().translation((millis % 3000L) / 3000.0F, (millis % 4873L) / 4873.0F, 0.0F);
	}

	public static Matrix4f armor() {
		Float age = ARMOR_AGE.get();
		float ticks = age != null ? age : Util.getMillis() / 50.0F;
		return new Matrix4f().translation(ticks * 0.001F * 20.0F, ticks * (0.001F + 0.003F) * 20.0F, 1.0F);
	}
}
