package com.mite.content;

/** R196 sk.c(int,int):467-504. Called at the dragon's death position, not the origin. */
public final class MiteEndExitPortal {
	public interface World {
		void set(int x, int y, int z, int id);
		void torch(int x, int y, int z, int dx, int dz);
	}

	private MiteEndExitPortal() { }

	public static void generate(World world, int x, int z) {
		int y = 64;
		int radius = 4;
		for (int py = y - 1; py <= y + 32; py++) {
			for (int px = x - radius; px <= x + radius; px++) {
				for (int pz = z - radius; pz <= z + radius; pz++) {
					double dx = px - x;
					double dz = pz - z;
					double distance = dx * dx + dz * dz;
					if (distance <= (radius - 0.5) * (radius - 0.5)) {
						if (py < y) {
							if (distance <= (radius - 1 - 0.5) * (radius - 1 - 0.5)) {
								world.set(px, py, pz, 7);
								}
						} else if (py > y) {
							world.set(px, py, pz, 0);
						} else if (distance > (radius - 1 - 0.5) * (radius - 1 - 0.5)) {
							world.set(px, py, pz, 7);
						} else {
							world.set(px, py, pz, 119);
						}
					}
				}
			}
		}
		world.set(x, y, z, 7);
		world.set(x, y + 1, z, 7);
		world.set(x, y + 2, z, 7);
		world.torch(x - 1, y + 2, z, -1, 0);
		world.torch(x + 1, y + 2, z, 1, 0);
		world.torch(x, y + 2, z - 1, 0, -1);
		world.torch(x, y + 2, z + 1, 0, 1);
		world.set(x, y + 3, z, 7);
		world.set(x, y + 4, z, 122);
	}
}
