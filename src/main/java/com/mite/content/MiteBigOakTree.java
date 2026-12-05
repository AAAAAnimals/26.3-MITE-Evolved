package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** aew.a(World,Random,x,y,z), default sapling configuration (leaf distance 4). */
public final class MiteBigOakTree {
	private static final int[] AXES = {2, 0, 0, 1, 2, 1};
	private final WorldGenLevel level;
	private final int leafDistance;
	private final int flags;
	private final Random random;
	private final int[] base;
	private int height;
	private int trunkHeight;
	private int[][] nodes;
	private MiteBigOakTree(ServerLevel level, BlockPos origin, RandomSource source) {
		this(level, origin, source.nextLong(), 0, 4, 3);
	}
	private MiteBigOakTree(WorldGenLevel level, BlockPos origin, long seed, int previousHeight,
			int leafDistance, int flags) {
		this.level = level;
		this.leafDistance = leafDistance;
		this.flags = flags;
		this.random = new Random(seed);
		this.base = new int[]{origin.getX(), origin.getY(), origin.getZ()};
		this.height = previousHeight == 0 ? 5 + random.nextInt(12) : previousHeight;
	}
	public static boolean generate(ServerLevel level, BlockPos origin, RandomSource random) {
		MiteBigOakTree tree = new MiteBigOakTree(level, origin, random);
		return tree.generate();
	}
	/** acq.P is reused: aew.e survives successful and failed attempts. */
	public static final class NaturalState {
		private int height;
		public int height() { return height; }
		public void height(int height) { this.height = height; }
		public boolean generate(WorldGenLevel level, BlockPos origin, Random random) {
			MiteBigOakTree tree = new MiteBigOakTree(level, origin, random.nextLong(), height, 5, 2);
			boolean result = tree.generate();
			height = tree.height;
			return result;
		}
	}
	private boolean generate() {
		MiteBigOakTree tree = this;
		BlockState soil = level.getBlockState(new BlockPos(base[0], base[1] - 1, base[2]));
		if (!soil.is(Blocks.GRASS_BLOCK) && !soil.is(Blocks.DIRT)) return false;
		int obstruction = tree.checkLine(tree.base, new int[]{tree.base[0], tree.base[1] + tree.height - 1, tree.base[2]});
		if (obstruction != -1) {
			if (obstruction < 6) return false;
			tree.height = obstruction;
		}
		tree.buildNodes();
		for (int[] node : tree.nodes) tree.leafCluster(node);
		tree.logLine(tree.base, new int[]{tree.base[0], tree.base[1] + tree.trunkHeight, tree.base[2]});
		for (int[] node : tree.nodes) {
			if (node[3] - tree.base[1] >= tree.height * 0.2) {
				tree.logLine(new int[]{tree.base[0], node[3], tree.base[2]}, new int[]{node[0], node[1], node[2]});
			}
		}
		return true;
	}
	private void buildNodes() {
		trunkHeight = (int)(height * 0.618);
		if (trunkHeight >= height) trunkHeight = height - 1;
		int perLayer = (int)(1.382 + Math.pow(1.0 * height / 13.0, 2.0));
		if (perLayer < 1) perLayer = 1;
		int[][] candidates = new int[perLayer * height][4];
		int y = base[1] + height - leafDistance;
		int count = 1;
		int trunkTop = base[1] + trunkHeight;
		int layer = y - base[1];
		candidates[0] = new int[]{base[0], y, base[2], trunkTop};
		y--;
		while (layer >= 0) {
			float radius = layerRadius(layer);
			if (radius >= 0.0F) {
				for (int i = 0; i < perLayer; i++) {
					double distance = 1.0 * radius * (random.nextFloat() + 0.328);
					double angle = random.nextFloat() * 2.0 * Math.PI;
					int x = floor(distance * Math.sin(angle) + base[0] + 0.5);
					int z = floor(distance * Math.cos(angle) + base[2] + 0.5);
					int[] start = {x, y, z};
					if (checkLine(start, new int[]{x, y + leafDistance, z}) == -1) {
						double horizontal = Math.sqrt(Math.pow(Math.abs(base[0] - x), 2.0) + Math.pow(Math.abs(base[2] - z), 2.0));
						double slope = horizontal * 0.381;
						int joinY = y - slope > trunkTop ? trunkTop : (int)(y - slope);
						if (checkLine(new int[]{base[0], joinY, base[2]}, start) == -1) {
							candidates[count++] = new int[]{x, y, z, joinY};
						}
					}
				}
			}
			y--;
			layer--;
		}
		nodes = new int[count][4];
		System.arraycopy(candidates, 0, nodes, 0, count);
	}
	private float layerRadius(int layer) {
		if (layer < height * 0.3) return -1.618F;
		float half = height / 2.0F;
		float offset = height / 2.0F - layer;
		float radius = offset == 0.0F ? half : Math.abs(offset) >= half ? 0.0F
				: (float)Math.sqrt(Math.pow(Math.abs(half), 2.0) - Math.pow(Math.abs(offset), 2.0));
		return radius * 0.5F;
	}
	private void leafCluster(int[] node) {
		for (int dy = 0; dy < leafDistance; dy++) {
			float radius = dy == 0 || dy == leafDistance - 1 ? 2.0F : 3.0F;
			int extent = (int)(radius + 0.618);
			// aew.a:95-106: AXES[1]=0 (x), AXES[4]=2 (z).
			for (int dx = -extent; dx <= extent; dx++) for (int dz = -extent; dz <= extent; dz++) {
				if (Math.pow(Math.abs(dz) + 0.5, 2.0) + Math.pow(Math.abs(dx) + 0.5, 2.0) > radius * radius) continue;
				BlockPos pos = new BlockPos(node[0] + dx, node[1] + dy, node[2] + dz);
				if (clear(level.getBlockState(pos))) level.setBlock(pos, Blocks.OAK_LEAVES.defaultBlockState(), flags);
			}
		}
	}
	private static int floor(double value) {
		int integer = (int)value;
		return value < integer ? integer - 1 : integer;
	}
	private static boolean clear(BlockState state) {
		return MiteBirchTree.replaceable(state);
	}
	private static int dominant(int[] delta) {
		int axis = 0;
		for (int i = 0; i < 3; i++) if (Math.abs(delta[i]) > Math.abs(delta[axis])) axis = i;
		return axis;
	}
	private int checkLine(int[] start, int[] end) {
		int[] delta = {end[0] - start[0], end[1] - start[1], end[2] - start[2]};
		int axis = dominant(delta);
		if (delta[axis] == 0) return -1;
		int first = AXES[axis], second = AXES[axis + 3], step = delta[axis] > 0 ? 1 : -1;
		double slope1 = (double)delta[first] / delta[axis], slope2 = (double)delta[second] / delta[axis];
		int[] point = new int[3];
		for (int offset = 0; offset != delta[axis] + step; offset += step) {
			point[axis] = start[axis] + offset;
			point[first] = floor(start[first] + offset * slope1);
			point[second] = floor(start[second] + offset * slope2);
			if (!clear(level.getBlockState(new BlockPos(point[0], point[1], point[2])))) return Math.abs(offset);
		}
		return -1;
	}
	private void logLine(int[] start, int[] end) {
		int[] delta = {end[0] - start[0], end[1] - start[1], end[2] - start[2]};
		int axis = dominant(delta);
		if (delta[axis] == 0) return;
		int first = AXES[axis], second = AXES[axis + 3], step = delta[axis] > 0 ? 1 : -1;
		double slope1 = (double)delta[first] / delta[axis], slope2 = (double)delta[second] / delta[axis];
		int[] point = new int[3];
		for (int offset = 0; offset != delta[axis] + step; offset += step) {
			point[axis] = floor(start[axis] + offset + 0.5);
			point[first] = floor(start[first] + offset * slope1 + 0.5);
			point[second] = floor(start[second] + offset * slope2 + 0.5);
			int dx = Math.abs(point[0] - start[0]), dz = Math.abs(point[2] - start[2]);
			Direction.Axis logAxis = Math.max(dx, dz) == 0 ? Direction.Axis.Y : dx >= dz ? Direction.Axis.X : Direction.Axis.Z;
			level.setBlock(new BlockPos(point[0], point[1], point[2]),
					Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, logAxis), flags);
		}
	}
}
