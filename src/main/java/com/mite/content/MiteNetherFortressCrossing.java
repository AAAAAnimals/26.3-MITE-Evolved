package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agq} / NeBC: 19x10x19 fortress crossing component. */
public class MiteNetherFortressCrossing extends MiteStructurePiece {
	public record Connection(int x, int y, int z, int orientation, int depth) {
	}
	public MiteNetherFortressCrossing() {
	}

	protected MiteNetherFortressCrossing(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth);
		this.coordBaseMode = orientation;
		this.boundingBox = box;
	}

	/** R196 {@code agq(Random,int,int):14-24}; the orientation draw is mandatory. */
	public static MiteNetherFortressCrossing createStart(Random random, int x, int z) {
		int orientation = random.nextInt(4);
		MiteStructureBoundingBox box = new MiteStructureBoundingBox(x, 64, z, x + 18, 73, z + 18);
		return new MiteNetherFortressCrossing(0, box, orientation);
	}

	/** R196 {@code agq.a(List,Random,x,y,z,orientation,depth):34-37}. */
	public static MiteNetherFortressCrossing create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(
				x, y, z, -8, -3, 0, 19, 10, 19, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressCrossing(depth, box, orientation) : null;
	}

	/** Canonical {@code agq.a(...):28-31} forward/left/right exits. */
	public Connection forwardExit(int localX, int localY) {
		return switch (coordBaseMode) {
			case 0 -> new Connection(boundingBox.minX + localX, boundingBox.minY + localY,
					boundingBox.maxZ + 1, 0, depth + 1);
			case 1 -> new Connection(boundingBox.minX - 1, boundingBox.minY + localY,
					boundingBox.minZ + localX, 1, depth + 1);
			case 2 -> new Connection(boundingBox.minX + localX, boundingBox.minY + localY,
					boundingBox.minZ - 1, 2, depth + 1);
			case 3 -> new Connection(boundingBox.maxX + 1, boundingBox.minY + localY,
					boundingBox.minZ + localX, 3, depth + 1);
			default -> throw new IllegalStateException("Invalid R196 fortress orientation: " + coordBaseMode);
		};
	}

	/** Canonical {@code agq.b(...):115-124}. */
	public Connection sideExit(int localX, int localY) {
		return switch (coordBaseMode) {
			case 0, 2 -> new Connection(boundingBox.minX - 1, boundingBox.minY + localX,
					boundingBox.minZ + localY, 1, depth + 1);
			case 1, 3 -> new Connection(boundingBox.minX + localY, boundingBox.minY + localX,
					boundingBox.minZ - 1, 2, depth + 1);
			default -> throw new IllegalStateException("Invalid R196 fortress orientation: " + coordBaseMode);
		};
	}

	/** Canonical {@code agq.c(...):130-139}. */
	public Connection farExit(int localX, int localY) {
		return switch (coordBaseMode) {
			case 0, 2 -> new Connection(boundingBox.maxX + 1, boundingBox.minY + localX,
					boundingBox.minZ + localY, 3, depth + 1);
			case 1, 3 -> new Connection(boundingBox.minX + localY, boundingBox.minY + localX,
					boundingBox.maxZ + 1, 0, depth + 1);
			default -> throw new IllegalStateException("Invalid R196 fortress orientation: " + coordBaseMode);
		};
	}

	@Override
	protected void writeFields(MiteStructureTag tag) {
	}

	@Override
	protected void readFields(MiteStructureTag tag) {
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// agq.a(world,random,bb):40-77; R196 id 112 is nether brick.
		fill(world, clip, 7, 3, 0, 11, 4, 18, 112, 112, false);
		fill(world, clip, 0, 3, 7, 18, 4, 11, 112, 112, false);
		fill(world, clip, 8, 5, 0, 10, 7, 18, 0, 0, false);
		fill(world, clip, 0, 5, 8, 18, 7, 10, 0, 0, false);
		fill(world, clip, 7, 5, 0, 7, 5, 7, 112, 112, false);
		fill(world, clip, 7, 5, 11, 7, 5, 18, 112, 112, false);
		fill(world, clip, 11, 5, 0, 11, 5, 7, 112, 112, false);
		fill(world, clip, 11, 5, 11, 11, 5, 18, 112, 112, false);
		fill(world, clip, 0, 5, 7, 7, 5, 7, 112, 112, false);
		fill(world, clip, 11, 5, 7, 18, 5, 7, 112, 112, false);
		fill(world, clip, 0, 5, 11, 7, 5, 11, 112, 112, false);
		fill(world, clip, 11, 5, 11, 18, 5, 11, 112, 112, false);
		fill(world, clip, 7, 2, 0, 11, 2, 5, 112, 112, false);
		fill(world, clip, 7, 2, 13, 11, 2, 18, 112, 112, false);
		fill(world, clip, 7, 0, 0, 11, 1, 3, 112, 112, false);
		fill(world, clip, 7, 0, 15, 11, 1, 18, 112, 112, false);

		for (int x = 7; x <= 11; x++) {
			for (int z = 0; z <= 2; z++) {
				fillDown(world, 112, 0, x, -1, z, clip);
				fillDown(world, 112, 0, x, -1, 18 - z, clip);
			}
		}
		fill(world, clip, 0, 2, 7, 5, 2, 11, 112, 112, false);
		fill(world, clip, 13, 2, 7, 18, 2, 11, 112, 112, false);
		fill(world, clip, 0, 0, 7, 3, 1, 11, 112, 112, false);
		fill(world, clip, 15, 0, 7, 18, 1, 11, 112, 112, false);
		for (int x = 0; x <= 2; x++) {
			for (int z = 7; z <= 11; z++) {
				fillDown(world, 112, 0, x, -1, z, clip);
				fillDown(world, 112, 0, 18 - x, -1, z, clip);
			}
		}
		return true;
	}
}
