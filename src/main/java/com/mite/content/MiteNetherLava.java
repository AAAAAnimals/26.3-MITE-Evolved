package com.mite.content;

import java.util.Random;

/** R196 apd.updateTick and helpers, specialized to lava (aqz.H). World effects remain ordered. */
public final class MiteNetherLava {
	public interface World {
		int block(int x, int y, int z);
		int metadata(int x, int y, int z);
		boolean air(int x, int y, int z);
		boolean water(int x, int y, int z);
		boolean blocksFluids(int x, int y, int z);
		boolean hellWorld();
		boolean flowsQuickly();
		double nearestPlayerDistanceSquared(int x, int z);
		void set(int x, int y, int z, int id, int metadata, int flags);
		void remove(int x, int y, int z);
		void setMetadata(int x, int y, int z, int metadata, int flags);
		void scheduleTick(int x, int y, int z, int delay);
		void notifyNeighbors(int x, int y, int z);
		/** abw.c(x,y,z,id), not the flags=2 overload. */
		void setDefault(int x, int y, int z, int id);
		void scheduleChange(int x, int y, int z, int from, int to, int metadata, int delay);
		void convertWaterToCobblestone(int x, int y, int z);
		void mixingEffect(int x, int y, int z);
	}
	private static final int[] DX = {-1, 1, 0, 0}, DZ = {0, 0, -1, 1};
	// apd.b/c are fields of the singleton moving-lava block (apd:5-6,223-265).
	// An immediate nested update overwrites the SAME b array while its caller is
	// still walking var14 (apd:131-154). A per-call copy changes later branches.
	// Modern worldgen has independent worker threads; retain the original alias
	// within each synchronous call chain without introducing cross-worker races.
	private static final ThreadLocal<FlowScratch> FLOW_SCRATCH = ThreadLocal.withInitial(FlowScratch::new);
	private static final class FlowScratch {
		final int[] costs = new int[4];
		final boolean[] directions = new boolean[4];
	}
	private MiteNetherLava() { }
	private static boolean lava(World w, int x, int y, int z) {
		int id = w.block(x, y, z);
		return id == 10 || id == 11;
	}
	private static int depth(World w, int x, int y, int z) {
		return lava(w, x, y, z) ? w.metadata(x, y, z) : -1;
	}
	/** apd:27-43, including the short-circuit order and delayed moving source. */
	static boolean freefall(World w, int x, int y, int z) {
		if (w.nearestPlayerDistanceSquared(x, z) < 256.0 && w.air(x, y - 1, z)
				&& !lava(w, x, y + 1, z)
				&& w.block(x - 1, y, z) != 11 && w.block(x + 1, y, z) != 11
				&& w.block(x, y, z - 1) != 11 && w.block(x, y, z + 1) != 11) {
			w.set(x, y, z, 0, 0, 2);
			w.setDefault(x, --y, z, 10);
			w.scheduleChange(x, y, z, 10, 10, 1, w.flowsQuickly() ? 16 : 48);
			return true;
		}
		return false;
	}
	/** apd:47-158. Lava has no two-water-source creation branch. */
	public static boolean tick(World w, Random random, int x, int y, int z) {
		if (freefall(w, x, y, z)) return true;
		boolean changed = false;
		int current = depth(w, x, y, z);
		byte increment = (byte) (w.hellWorld() ? 1 : 2);
		int delay = w.flowsQuickly() ? 10 : 30;
		if (current > 0) {
			int minimum = -100;
			for (int i = 0; i < 4; i++) {
				int neighbor = depth(w, x + DX[i], y, z + DZ[i]);
				if (neighbor >= 0) {
					if (neighbor >= 8) neighbor = 0;
					if (minimum < 0 || neighbor < minimum) minimum = neighbor;
				}
			}
			int next = minimum + increment;
			if (next >= 8 || minimum < 0) next = -1;
			if (depth(w, x, y + 1, z) >= 0) {
				int above = depth(w, x, y + 1, z);
				next = above >= 8 ? above : above + 8;
			}
			if (current < 8 && next < 8 && next > current && random.nextInt(4) != 0) delay *= 4;
			if (next == current) {
				w.set(x, y, z, 11, w.metadata(x, y, z), 2);
				changed = true;
			} else {
				current = next;
				if (next < 0) w.remove(x, y, z);
				else {
					w.setMetadata(x, y, z, next, 2);
					w.scheduleTick(x, y, z, delay);
					w.notifyNeighbors(x, y, z);
				}
				changed = true;
			}
		} else {
			w.set(x, y, z, 11, w.metadata(x, y, z), 2);
			changed = true;
		}
		if (canFlow(w, x, y - 1, z)) {
			if (w.water(x, y - 1, z)) {
				w.convertWaterToCobblestone(x, y - 1, z);
				return changed;
			}
			flow(w, x, y - 1, z, current >= 8 ? current : current + 8);
		} else if (current >= 0 && (current == 0 || w.blocksFluids(x, y - 1, z))) {
			boolean[] directions = directions(w, x, y, z);
			int next = current + increment;
			if (current >= 8) next = 1;
			if (next >= 8) return changed;
			for (int i = 0; i < 4; i++) if (directions[i]) flow(w, x + DX[i], y, z + DZ[i], next);
		}
		return changed;
	}
	private static boolean canFlow(World w, int x, int y, int z) {
		return !lava(w, x, y, z) && !w.blocksFluids(x, y, z);
	}
	private static void flow(World w, int x, int y, int z, int metadata) {
		if (canFlow(w, x, y, z)) {
			if (w.block(x, y, z) > 0) w.mixingEffect(x, y, z);
			w.set(x, y, z, 10, metadata, 3);
		}
	}
	/** apd.d:182-220; no visited-set shortcut, exact depth and opposite-edge exclusion. */
	private static int cost(World w, int x, int y, int z, int distance, int previous) {
		int best = 1000;
		for (int i = 0; i < 4; i++) {
			if ((i ^ 1) == previous) continue;
			int xx = x + DX[i], zz = z + DZ[i];
			if (!w.blocksFluids(xx, y, zz) && (!lava(w, xx, y, zz) || w.metadata(xx, y, zz) != 0)) {
				if (!w.blocksFluids(xx, y - 1, zz)) return distance;
				if (distance < 4) {
					int candidate = cost(w, xx, y, zz, distance + 1, i);
					if (candidate < best) best = candidate;
				}
			}
		}
		return best;
	}
	private static boolean[] directions(World w, int x, int y, int z) {
		FlowScratch scratch = FLOW_SCRATCH.get();
		int[] costs = scratch.costs;
		for (int i = 0; i < 4; i++) {
			costs[i] = 1000;
			int xx = x + DX[i], zz = z + DZ[i];
			if (!w.blocksFluids(xx, y, zz) && (!lava(w, xx, y, zz) || w.metadata(xx, y, zz) != 0))
				costs[i] = w.blocksFluids(xx, y - 1, zz) ? cost(w, xx, y, zz, 1, i) : 0;
		}
		int best = costs[0];
		for (int i = 1; i < 4; i++) if (costs[i] < best) best = costs[i];
		boolean[] result = scratch.directions;
		for (int i = 0; i < 4; i++) result[i] = costs[i] == best;
		return result;
	}
}
