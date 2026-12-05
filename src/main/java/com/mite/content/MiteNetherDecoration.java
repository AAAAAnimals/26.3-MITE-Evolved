package com.mite.content;

import java.util.Random;

/** aep.a 的装饰顺序；世界/结构与即时液体tick由生产适配器承担，禁止跳过随机消费者。 */
public final class MiteNetherDecoration {
	public interface World {
		int block(int x, int y, int z);
		void set(int x, int y, int z, int id, int metadata);
		void fortress(Random random, int chunkX, int chunkZ);
		void tickLavaImmediately(Random random, int x, int y, int z);
		void mushroom(Random random, int x, int y, int z);
		void deadBush(Random random, int x, int y, int z);
		void vein(Random random, int x, int y, int z, int id, int metadata, int size, int target);
	}
	private MiteNetherDecoration() { }

	/** random是aep实例当前i，而非现代feature seed。 */
	public static void decorate(World world, Random random, int cx, int cz, int release) {
		int ox = cx * 16, oz = cz * 16;
		world.fortress(random, cx, cz);
		for (int i = 0; i < 8; i++) {
			int x = ox + random.nextInt(16) + 8, y = random.nextInt(120) + 4, z = oz + random.nextInt(16) + 8;
			lava(world, random, x, y, z, false);
		}
		int count = random.nextInt(random.nextInt(10) + 1) + 1;
		for (int i = 0; i < count; i++) {
			int x = ox + random.nextInt(16) + 8, y = random.nextInt(120) + 4, z = oz + random.nextInt(16) + 8;
			fire(world, random, x, y, z);
		}
		count = random.nextInt(random.nextInt(10) + 1);
		for (int i = 0; i < count; i++) {
			int x = ox + random.nextInt(16) + 8, y = random.nextInt(120) + 4, z = oz + random.nextInt(16) + 8;
			glowstone(world, random, x, y, z);
		}
		for (int i = 0; i < 10; i++) {
			int x = ox + random.nextInt(16) + 8, y = random.nextInt(128), z = oz + random.nextInt(16) + 8;
			glowstone(world, random, x, y, z);
		}
		if (random.nextInt(1) == 0) {
			int x = ox + random.nextInt(16) + 8, y = random.nextInt(128), z = oz + random.nextInt(16) + 8;
			world.mushroom(random, x, y, z);
		}
		for (int i = 0; i < 16; i++) {
			int x = ox + random.nextInt(16) + 8, y = random.nextInt(128), z = oz + random.nextInt(16) + 8;
			world.deadBush(random, x, y, z);
		}
		// canonical 下界矿脉序列（O-026 项 3 引证）= aep.a:322 populate：:374 ⇒ 16×ore(aqz.cu/153, meta 0, size 13)；
		// :383-384 release>=139 ⇒ 2×ore(aqz.L/14, meta 2, size 8)；:394-396 release>=0 ⇒ veins=nextInt(7)+2
		// × ore(aqz.bq/97, meta 3, size 8)；目标块 = aqz.bg/87；统一高度 = aep.a:378/388/400（nextInt(108)+10）。
		for (int i = 0; i < 16; i++) ore(world, random, ox, oz, 153, 0, 13);
		if (release >= 139) for (int i = 0; i < 2; i++) ore(world, random, ox, oz, 14, 2, 8);
		if (release >= 0) {
			int veins = random.nextInt(7) + 2;
			for (int i = 0; i < veins; i++) ore(world, random, ox, oz, 97, 3, 8);
		}
		for (int i = 0; i < 16; i++) {
			int x = ox + random.nextInt(16), y = random.nextInt(108) + 10, z = oz + random.nextInt(16);
			lava(world, random, x, y, z, true);
		}
	}
	private static void ore(World world, Random random, int ox, int oz, int id, int metadata, int size) {
		int x = ox + random.nextInt(16), y = random.nextInt(108) + 10, z = oz + random.nextInt(16);
		world.vein(random, x, y, z, id, metadata, size, 87);
	}
	/** afh.a。 */
	public static void fire(World world, Random random, int x, int y, int z) {
		for (int i = 0; i < 64; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			if (world.block(xx, yy, zz) == 0 && world.block(xx, yy - 1, zz) == 87) world.set(xx, yy, zz, 51, 0);
		}
	}
	/** afn.a与afi.a源码相同。 */
	public static void glowstone(World world, Random random, int x, int y, int z) {
		if (world.block(x, y, z) != 0 || world.block(x, y + 1, z) != 87) return;
		world.set(x, y, z, 89, 0);
		for (int i = 0; i < 1500; i++) {
			int xx = x + random.nextInt(8) - random.nextInt(8), yy = y - random.nextInt(12);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			if (world.block(xx, yy, zz) == 0) {
				int adjacent = 0;
				if (world.block(xx - 1, yy, zz) == 89) adjacent++;
				if (world.block(xx + 1, yy, zz) == 89) adjacent++;
				if (world.block(xx, yy - 1, zz) == 89) adjacent++;
				if (world.block(xx, yy + 1, zz) == 89) adjacent++;
				if (world.block(xx, yy, zz - 1) == 89) adjacent++;
				if (world.block(xx, yy, zz + 1) == 89) adjacent++;
				if (adjacent == 1) world.set(xx, yy, zz, 89, 0);
			}
		}
	}
	/** afj.a，不能把即时原流体tick换成现代延后tick而仍声称随机链相同。 */
	public static void lava(World world, Random random, int x, int y, int z, boolean enclosed) {
		if (world.block(x, y + 1, z) != 87) return;
		if (world.block(x, y, z) != 0 && world.block(x, y, z) != 87) return;
		int solid = 0, air = 0;
		int[][] neighbors = {{-1,0,0},{1,0,0},{0,0,-1},{0,0,1},{0,-1,0}};
		for (int[] d : neighbors) if (world.block(x + d[0], y + d[1], z + d[2]) == 87) solid++;
		for (int[] d : neighbors) if (world.block(x + d[0], y + d[1], z + d[2]) == 0) air++;
		if (!enclosed && solid == 4 && air == 1 || solid == 5) {
			world.set(x, y, z, 10, 0);
			world.tickLavaImmediately(random, x, y, z);
		}
	}
}
