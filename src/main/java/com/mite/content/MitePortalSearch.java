package com.mite.content;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** acj.placeInExistingPortal:48-103 and acj.a(long):374-388; one instance per destination world. */
public final class MitePortalSearch {
	public interface World {
		int height();
		long time();
		boolean portal(int x, int y, int z);
		boolean runegate(int x, int y, int z);
		int metadata(int x, int y, int z);
		boolean air(int x, int y, int z);
	}
	public record Position(int x, int y, int z) { }
	public record Exit(double x, double y, double z, double velocityX, double velocityY,
			double velocityZ, float yaw, float pitch) { }
	private static final int[] DX = {0, -1, 0, 1}, DZ = {1, 0, -1, 0};
	private static final int[] OPPOSITE = {2, 3, 0, 1}, LEFT = {1, 2, 3, 0}, RIGHT = {3, 0, 1, 2};

	/** acj:101-185, r.a/b/f/g/h; incomingDirection is nn.at(), not facing/yaw. */
	public static Exit exit(World world, Position portal, int incomingDirection,
			double velocityX, double velocityY, double velocityZ, float entryYaw, float yaw, float pitch) {
		int x = portal.x(), y = portal.y(), z = portal.z();
		double outX = x + 0.5, outY = y + 0.5, outZ = z + 0.5;
		int direction = -1;
		if (world.portal(x - 1, y, z)) direction = 2;
		if (world.portal(x + 1, y, z)) direction = 0;
		if (world.portal(x, y, z - 1)) direction = 3;
		if (world.portal(x, y, z + 1)) direction = 1;
		if (direction > -1) {
			int side = RIGHT[direction];
			int dx = DX[direction], dz = DZ[direction], sx = DX[side], sz = DZ[side];
			boolean blockedSide = !world.air(x + dx + sx, y, z + dz + sz)
					|| !world.air(x + dx + sx, y + 1, z + dz + sz);
			boolean blockedFront = !world.air(x + dx, y, z + dz) || !world.air(x + dx, y + 1, z + dz);
			if (blockedSide && blockedFront) {
				direction = OPPOSITE[direction]; side = OPPOSITE[side];
				dx = DX[direction]; dz = DZ[direction]; sx = DX[side]; sz = DZ[side];
				int shiftedX = x - sx, shiftedZ = z - sz;
				outX -= sx; outZ -= sz;
				blockedSide = !world.air(shiftedX + dx + sx, y, shiftedZ + dz + sz)
						|| !world.air(shiftedX + dx + sx, y + 1, shiftedZ + dz + sz);
				blockedFront = !world.air(shiftedX + dx, y, shiftedZ + dz)
						|| !world.air(shiftedX + dx, y + 1, shiftedZ + dz);
			}
			float lateral = 0.5F, forward = 0.5F;
			if (!blockedSide && blockedFront) lateral = 1.0F;
			else if (blockedSide && !blockedFront) lateral = 0.0F;
			else if (blockedSide && blockedFront) forward = 0.0F;
			outX += sx * lateral + forward * dx;
			outZ += sz * lateral + forward * dz;
			float xx = 0.0F, zz = 0.0F, xz = 0.0F, zx = 0.0F;
			if (direction == incomingDirection) { xx = 1.0F; zz = 1.0F; }
			else if (direction == OPPOSITE[incomingDirection]) { xx = -1.0F; zz = -1.0F; }
			else if (direction == LEFT[incomingDirection]) { xz = 1.0F; zx = -1.0F; }
			else { xz = -1.0F; zx = 1.0F; }
			double oldX = velocityX, oldZ = velocityZ;
			velocityX = oldX * xx + oldZ * zx;
			velocityZ = oldX * xz + oldZ * zz;
			yaw = entryYaw - incomingDirection * 90 + direction * 90;
		} else {
			velocityX = velocityY = velocityZ = 0.0;
		}
		return new Exit(outX, outY, outZ, velocityX, velocityY, velocityZ, yaw, pitch);
	}
	private static final class Entry {
		final Position position;
		long lastUsed;
		Entry(Position position, long time) { this.position = position; lastUsed = time; }
	}
	private final Map<Long, Entry> cache = new HashMap<>();
	private final ArrayList<Long> keys = new ArrayList<>();

	/** The canonical cache key is floored entity block X/Z, not chunk X/Z or metadata. */
	public Position find(World world, double entityX, double entityY, double entityZ, int metadata) {
		int originX = (int) Math.floor(entityX), originZ = (int) Math.floor(entityZ);
		long key = (originX & 0xffffffffL) | ((originZ & 0xffffffffL) << 32);
		Entry cached = cache.get(key);
		if (cached != null) {
			cached.lastUsed = world.time();
			return cached.position;
		}
		double bestDistance = -1.0;
		Position best = null;
		for (int x = originX - 128; x <= originX + 128; x++) {
			double dx = x + 0.5 - entityX;
			for (int z = originZ - 128; z <= originZ + 128; z++) {
				double dz = z + 0.5 - entityZ;
				for (int y = world.height() - 1; y >= 0; y--) {
					if (world.portal(x, y, z) && !world.runegate(x, y, z) && world.metadata(x, y, z) == metadata) {
						while (world.portal(x, y - 1, z)) y--;
						double dy = y + 0.5 - entityY;
						double distance = dx * dx + dy * dy + dz * dz;
						if (bestDistance < 0.0 || distance < bestDistance) {
							bestDistance = distance;
							best = new Position(x, y, z);
						}
					}
				}
			}
		}
		if (best != null) {
			cache.put(key, new Entry(best, world.time()));
			keys.add(key);
		}
		return best;
	}

	public void tick(long time) {
		if (time % 100L == 0L) {
			Iterator<Long> iterator = keys.iterator();
			long oldest = time - 600L;
			while (iterator.hasNext()) {
				Long key = iterator.next();
				Entry entry = cache.get(key);
				if (entry == null || entry.lastUsed < oldest) {
					iterator.remove();
					cache.remove(key);
				}
			}
		}
	}
}
