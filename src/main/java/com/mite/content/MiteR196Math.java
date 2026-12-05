package com.mite.content;

/** Exact common-side ls.a/b and table initialization (R196 ls:6-11,321-325). */
public final class MiteR196Math {
	private static final float[] SIN = new float[65536];

	static {
		for (int i = 0; i < 65536; i++) {
			SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0);
		}
	}

	private MiteR196Math() { }

	public static float sin(float angle) {
		return SIN[(int) (angle * 10430.378F) & 65535];
	}

	public static float cos(float angle) {
		return SIN[(int) (angle * 10430.378F + 16384.0F) & 65535];
	}
}
