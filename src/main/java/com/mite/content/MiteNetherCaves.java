package com.mite.content;

import java.util.Random;

/** aer来源±8区块播种 + aes全部下界洞穴方法；仅改方法名和世界seed入口。 */
public final class MiteNetherCaves {
	private final Random random = new Random();
	private static final float[] SIN = new float[65536];
	static { for (int i = 0; i < SIN.length; i++) SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0); }
	private static float sin(float v) { return SIN[(int) (v * 10430.378F) & 65535]; }
	private static float cos(float v) { return SIN[(int) (v * 10430.378F + 16384.0F) & 65535]; }
	private static int floor(double v) { int i = (int) v; return v < i ? i - 1 : i; }

	public void generate(long seed, int cx, int cz, byte[] blocks) {
		random.setSeed(seed);
		long a = random.nextLong(), b = random.nextLong();
		for (int sx = cx - 8; sx <= cx + 8; sx++) for (int sz = cz - 8; sz <= cz + 8; sz++) {
			random.setSeed(sx * a ^ sz * b ^ seed);
			int count = random.nextInt(random.nextInt(random.nextInt(10) + 1) + 1);
			if (random.nextInt(5) != 0) count = 0;
			for (int i = 0; i < count; i++) {
				double x = sx * 16 + random.nextInt(16), y = random.nextInt(128), z = sz * 16 + random.nextInt(16);
				int branches = 1;
				if (random.nextInt(4) == 0) {
					long roomSeed = random.nextLong();
					tunnel(roomSeed, cx, cz, blocks, x, y, z, 1.0F + random.nextFloat() * 6.0F, 0.0F, 0.0F, -1, -1, 0.5);
					branches += random.nextInt(4);
				}
				for (int branch = 0; branch < branches; branch++) {
					float yaw = random.nextFloat() * (float) Math.PI * 2.0F;
					float pitch = (random.nextFloat() - 0.5F) * 2.0F / 8.0F;
					float width = random.nextFloat() * 2.0F + random.nextFloat();
					tunnel(random.nextLong(), cx, cz, blocks, x, y, z, width * 2.0F, yaw, pitch, 0, 0, 0.5);
				}
			}
		}
	}

	private void tunnel(long seed, int cx, int cz, byte[] blocks, double x, double y, double z,
			float width, float yaw, float pitch, int step, int length, double heightScale) {
		double centerX = cx * 16 + 8, centerZ = cz * 16 + 8;
		float yawVelocity = 0.0F, pitchVelocity = 0.0F;
		Random rng = new Random(seed);
		if (length <= 0) length = 112 - rng.nextInt(28);
		boolean room = false;
		if (step == -1) { step = length / 2; room = true; }
		int branchAt = rng.nextInt(length / 2) + length / 4;
		boolean gentle = rng.nextInt(6) == 0;
		while (step < length) {
			double radius = 1.5 + sin(step * (float) Math.PI / length) * width * 1.0F;
			double verticalRadius = radius * heightScale;
			float horizontal = cos(pitch), vertical = sin(pitch);
			x += cos(yaw) * horizontal; y += vertical; z += sin(yaw) * horizontal;
			pitch *= gentle ? 0.92F : 0.7F;
			pitch += pitchVelocity * 0.1F; yaw += yawVelocity * 0.1F;
			pitchVelocity *= 0.9F; yawVelocity *= 0.75F;
			pitchVelocity += (rng.nextFloat() - rng.nextFloat()) * rng.nextFloat() * 2.0F;
			yawVelocity += (rng.nextFloat() - rng.nextFloat()) * rng.nextFloat() * 4.0F;
			if (!room && step == branchAt && width > 1.0F) {
				tunnel(rng.nextLong(), cx, cz, blocks, x, y, z, rng.nextFloat() * 0.5F + 0.5F,
						yaw - (float) (Math.PI / 2), pitch / 3.0F, step, length, 1.0);
				tunnel(rng.nextLong(), cx, cz, blocks, x, y, z, rng.nextFloat() * 0.5F + 0.5F,
						yaw + (float) (Math.PI / 2), pitch / 3.0F, step, length, 1.0);
				return;
			}
			if (room || rng.nextInt(4) != 0) {
				double dx = x - centerX, dz = z - centerZ, remaining = length - step, reach = width + 2.0F + 16.0F;
				if (dx * dx + dz * dz - remaining * remaining > reach * reach) return;
				if (!(x < centerX - 16.0 - radius * 2.0) && !(z < centerZ - 16.0 - radius * 2.0)
						&& !(x > centerX + 16.0 + radius * 2.0) && !(z > centerZ + 16.0 + radius * 2.0)) {
					int minX = Math.max(0, floor(x - radius) - cx * 16 - 1);
					int maxX = Math.min(16, floor(x + radius) - cx * 16 + 1);
					int minY = Math.max(1, floor(y - verticalRadius) - 1);
					int maxY = Math.min(120, floor(y + verticalRadius) + 1);
					int minZ = Math.max(0, floor(z - radius) - cz * 16 - 1);
					int maxZ = Math.min(16, floor(z + radius) - cz * 16 + 1);
					boolean lava = false;
					for (int xx = minX; !lava && xx < maxX; xx++) for (int zz = minZ; !lava && zz < maxZ; zz++) {
						for (int yy = maxY + 1; !lava && yy >= minY - 1; yy--) {
							if (yy >= 0 && yy < 128) {
								byte id = blocks[(xx * 16 + zz) * 128 + yy];
								if (id == 10 || id == 11) lava = true;
								if (yy != minY - 1 && xx != minX && xx != maxX - 1 && zz != minZ && zz != maxZ - 1) yy = minY;
							}
						}
					}
					if (!lava) {
						for (int xx = minX; xx < maxX; xx++) {
							double nx = (xx + cx * 16 + 0.5 - x) / radius;
							for (int zz = minZ; zz < maxZ; zz++) {
								double nz = (zz + cz * 16 + 0.5 - z) / radius;
								int index = (xx * 16 + zz) * 128 + maxY;
								// aes原代码index从maxY开始，几何yy从maxY-1开始；保留该一格差。
								for (int yy = maxY - 1; yy >= minY; yy--) {
									double ny = (yy + 0.5 - y) / verticalRadius;
									if (ny > -0.7 && nx * nx + ny * ny + nz * nz < 1.0) {
										byte id = blocks[index];
										if (id == 87 || id == 3 || id == 2) blocks[index] = 0;
									}
									index--;
								}
							}
						}
						if (room) break;
					}
				}
			}
			step++;
		}
	}
}
