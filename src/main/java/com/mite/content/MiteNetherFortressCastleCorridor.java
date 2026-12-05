package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agw}: 5x7x5 castle corridor component. */
public final class MiteNetherFortressCastleCorridor extends MiteStructurePiece {
	public MiteNetherFortressCastleCorridor() {}
	private MiteNetherFortressCastleCorridor(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
	}
	public static MiteNetherFortressCastleCorridor create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x, y, z, -1, 0, 0, 5, 7, 5, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressCastleCorridor(depth, box, orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) {}
	@Override protected void readFields(MiteStructureTag tag) {}
	@Override public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world,clip,0,0,0,4,1,4,112,112,false); fill(world,clip,0,2,0,4,5,4,0,0,false);
		fill(world,clip,0,2,0,0,5,0,112,112,false); fill(world,clip,4,2,0,4,5,0,112,112,false);
		fill(world,clip,0,2,4,0,5,4,112,112,false); fill(world,clip,4,2,4,4,5,4,112,112,false);
		fill(world,clip,0,6,0,4,6,4,112,112,false);
		for (int x=0;x<=4;x++) for (int z=0;z<=4;z++) fillDown(world,112,0,x,-1,z,clip);
		return true;
	}
}
