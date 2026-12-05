package com.mite.content;

import java.util.Random;

/** acu.a播种 -> adl.a -> afv；出生实体为末地水晶及龙，实体行为依赖09。 */
public final class MiteEndDecoration {
	public interface World {
		int block(int x, int y, int z);
		int topSolid(int x, int z);
		void set(int x, int y, int z, int id);
		void crystal(double x, double y, double z, float yaw);
		void dragon(double x, double y, double z, float yaw);
	}
	private MiteEndDecoration() { }
	public static void decorate(World world, long seed, int cx, int cz) {
		int ox = cx * 16, oz = cz * 16;
		Random random = new Random(ox + oz * 65536 + seed * 4294967296L);
		// acu.b对末地不产矿，也不消费Random。
		if (random.nextInt(5) == 0) {
			int x = ox + random.nextInt(16) + 8, z = oz + random.nextInt(16) + 8;
			spike(world, random, x, world.topSolid(x, z), z);
		}
		if (ox == 0 && oz == 0) world.dragon(0.0, 128.0, 0.0, random.nextFloat() * 360.0F);
	}
	public static boolean spike(World world, Random random, int x, int y, int z) {
		if (world.block(x, y, z) != 0 || world.block(x, y - 1, z) != 121) return false;
		int height = random.nextInt(32) + 6, radius = random.nextInt(4) + 1;
		for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
			int dx = xx - x, dz = zz - z;
			if (dx * dx + dz * dz <= radius * radius + 1 && world.block(xx, y - 1, zz) != 121) return false;
		}
		for (int yy = y; yy < y + height && yy < 128; yy++) {
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				int dx = xx - x, dz = zz - z;
				if (dx * dx + dz * dz <= radius * radius + 1) world.set(xx, yy, zz, 49);
			}
		}
		world.crystal(x + 0.5F, y + height, z + 0.5F, random.nextFloat() * 360.0F);
		world.set(x, y + height, z, 7);
		return true;
	}
}
