package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agy}: 5x7x5 castle start component. */
public final class MiteNetherFortressCastleStart extends MiteStructurePiece {
	public MiteNetherFortressCastleStart() {}
	private MiteNetherFortressCastleStart(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
	}
	public static MiteNetherFortressCastleStart create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x, y, z, -1, 0, 0, 5, 7, 5, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressCastleStart(depth, box, orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) {}
	@Override protected void readFields(MiteStructureTag tag) {}
	@Override public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world,clip,0,0,0,4,1,4,112,112,false);
		fill(world,clip,0,2,0,4,5,4,0,0,false);
		fill(world,clip,0,2,0,0,5,4,112,112,false);
		fill(world,clip,4,2,0,4,5,4,112,112,false);
		fill(world,clip,0,3,1,0,4,1,113,113,false);
		fill(world,clip,0,3,3,0,4,3,113,113,false);
		fill(world,clip,4,3,1,4,4,1,113,113,false);
		fill(world,clip,4,3,3,4,4,3,113,113,false);
		fill(world,clip,0,6,0,4,6,4,112,112,false);
		for (int x=0;x<=4;x++) for (int z=0;z<=4;z++) fillDown(world,112,0,x,-1,z,clip);
		return true;
	}
}
