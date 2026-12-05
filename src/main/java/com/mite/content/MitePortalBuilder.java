package com.mite.content;

import java.util.Random;

/** R196 acj.makePortal:192-372, with modern block-state placement adapters. */
public final class MitePortalBuilder {
	public interface World {
		int height();
		boolean air(int x, int y, int z);
		boolean solidMaterial(int x, int y, int z);
		boolean ceilingBedrock(int x, int y, int z);
		int block(int x, int y, int z);
		/** abw.c(x,y,z,id): default metadata/notification semantics. */
		void setDefault(int x, int y, int z, int id);
		/** abw.f(x,y,z,id,metadata,flags). */
		void set(int x, int y, int z, int id, int metadata, int flags);
		default void setPortal(int x, int y, int z, int metadata, int flags, boolean alongX) {
			set(x, y, z, 90, metadata, flags);
		}
		/** abw.f(x,y,z,id): neighbor notification, not another placement. */
		void notifyNeighbors(int x, int y, int z, int id);
	}

	private MitePortalBuilder() { }

	public interface ActivationWorld {
		boolean end();
		int block(int x, int y, int z);
		boolean spark(int blockId);
		/** aps.isTouchingBottomBedrock:363-382, used for destination classification. */
		boolean touchingBottomBedrock(int x, int y, int z);
		void setPortal(int x, int y, int z, int metadata, int flags, boolean alongX);
		int portalType(int x, int y, int z, boolean testRunegate);
	}

	/** aps.o_:95-149. Corners are optional; write the initial six cells before classifying the frame. */
	public static boolean activate(ActivationWorld world, int x, int y, int z) {
		if (world.end()) return false;
		int dx = 0, dz = 0;
		if (world.block(x - 1, y, z) == 49 || world.block(x + 1, y, z) == 49) dx = 1;
		if (world.block(x, y, z - 1) == 49 || world.block(x, y, z + 1) == 49) dz = 1;
		if (dx == dz) return false;
		if (world.block(x - dx, y, z - dz) == 0) { x -= dx; z -= dz; }
		for (int width = -1; width <= 2; width++) {
			for (int height = -1; height <= 3; height++) {
				boolean edge = width == -1 || width == 2 || height == -1 || height == 3;
				if (width != -1 && width != 2 || height != -1 && height != 3) {
					int block = world.block(x + dx * width, y + height, z + dz * width);
					if (edge) { if (block != 49) return false; }
					else if (block != 0 && block != 51 && !world.spark(block)) return false;
				}
			}
		}
		for (int width = 0; width < 2; width++) for (int height = 0; height < 3; height++)
			world.setPortal(x + dx * width, y + height, z + dz * width, 0, 2, dx != 0);
		int metadata = world.portalType(x, y, z, true);
		for (int width = 0; width < 2; width++) for (int height = 0; height < 3; height++)
			world.setPortal(x + dx * width, y + height, z + dz * width, metadata, 2, dx != 0);
		return true;
	}

	/** acj:193-202 also writes this value to the entity before searching. */
	public static double searchEntityY(int sourceDimension, int destinationDimension, int height) {
		int direction = -1;
		if (sourceDimension == -1) direction = 1;
		else if (sourceDimension == -2 && destinationDimension == 0) direction = 1;
		return direction == -1 ? height - 1 : 1.0;
	}

	/** Caller must first apply searchEntityY to the entity, as acj does. */
	public static boolean makePortal(World world, Random random, double entityX, double entityY,
			double entityZ, int metadata) {
		int originX = (int) Math.floor(entityX), originY = (int) Math.floor(entityY);
		int originZ = (int) Math.floor(entityZ);
		int bestX = originX, bestY = originY, bestZ = originZ, orientation = 0;
		double bestDistance = -1.0;
		int firstOrientation = random.nextInt(4);
		for (int x = originX - 16; x <= originX + 16; x++) {
			double dx = x + 0.5 - entityX;
			for (int z = originZ - 16; z <= originZ + 16; z++) {
				double dz = z + 0.5 - entityZ;
				candidate:
				for (int y = world.height() - 1; y >= 0; y--) {
					if (world.air(x, y, z)) {
						while (y > 0 && world.air(x, y - 1, z)) y--;
						for (int mode = firstOrientation; mode < firstOrientation + 4; mode++) {
							int ax = mode % 2, az = 1 - ax;
							if (mode % 4 >= 2) { ax = -ax; az = -az; }
							for (int depth = 0; depth < 3; depth++) {
								for (int width = 0; width < 4; width++) {
									for (int dy = -1; dy < 4; dy++) {
										int xx = x + (width - 1) * ax + depth * az;
										int yy = y + dy, zz = z + (width - 1) * az - depth * ax;
										if (dy < 0 && world.ceilingBedrock(xx, yy, zz)
												|| dy < 0 && !world.solidMaterial(xx, yy, zz)
												|| dy >= 0 && !world.air(xx, yy, zz)) continue candidate;
									}
								}
							}
							double dy = y + 0.5 - entityY;
							double distance = dx * dx + dy * dy + dz * dz;
							if (bestDistance < 0.0 || distance < bestDistance) {
								bestDistance = distance; bestX = x; bestY = y; bestZ = z; orientation = mode % 4;
							}
						}
					}
				}
			}
		}
		if (bestDistance < 0.0) {
			for (int x = originX - 16; x <= originX + 16; x++) {
				double dx = x + 0.5 - entityX;
				for (int z = originZ - 16; z <= originZ + 16; z++) {
					double dz = z + 0.5 - entityZ;
					candidate:
					for (int y = world.height() - 1; y >= 0; y--) {
						if (world.air(x, y, z)) {
							while (y > 0 && world.air(x, y - 1, z)) y--;
							for (int mode = firstOrientation; mode < firstOrientation + 2; mode++) {
								int ax = mode % 2, az = 1 - ax;
								for (int width = 0; width < 4; width++) {
									for (int dy = -1; dy < 4; dy++) {
										int xx = x + (width - 1) * ax, yy = y + dy, zz = z + (width - 1) * az;
										if (dy < 0 && world.ceilingBedrock(xx, yy, zz)
												|| dy < 0 && !world.solidMaterial(xx, yy, zz)
												|| dy >= 0 && !world.air(xx, yy, zz)) continue candidate;
									}
								}
								double dy = y + 0.5 - entityY;
								double distance = dx * dx + dy * dy + dz * dz;
								if (bestDistance < 0.0 || distance < bestDistance) {
									bestDistance = distance; bestX = x; bestY = y; bestZ = z; orientation = mode % 2;
								}
							}
						}
					}
				}
			}
		}
		int ax = orientation % 2, az = 1 - ax;
		if (orientation % 4 >= 2) { ax = -ax; az = -az; }
		if (bestDistance < 0.0) {
			if (bestY < 70) bestY = 70;
			if (bestY > world.height() - 10) bestY = world.height() - 10;
			for (int depth = -1; depth <= 1; depth++) for (int width = 1; width < 3; width++) {
				for (int dy = -1; dy < 3; dy++) {
					world.setDefault(bestX + (width - 1) * ax + depth * az, bestY + dy,
							bestZ + (width - 1) * az - depth * ax, dy < 0 ? 49 : 0);
				}
			}
		}
		// acj repeats placement + notifications four times; do not collapse these passes.
		for (int pass = 0; pass < 4; pass++) {
			for (int width = 0; width < 4; width++) for (int dy = -1; dy < 4; dy++) {
				boolean frame = width == 0 || width == 3 || dy == -1 || dy == 3;
				int x = bestX + (width - 1) * ax, y = bestY + dy, z = bestZ + (width - 1) * az;
				if (frame) {
					world.set(x, y, z, 49, 0, 2);
				} else {
					world.setPortal(x, y, z, metadata, 2, ax != 0);
				}
			}
			for (int width = 0; width < 4; width++) for (int dy = -1; dy < 4; dy++) {
				int x = bestX + (width - 1) * ax, y = bestY + dy, z = bestZ + (width - 1) * az;
				world.notifyNeighbors(x, y, z, world.block(x, y, z));
			}
		}
		return true;
	}
}
