package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agu}: 9x7x9 castle long corridor. */
public final class MiteNetherFortressLongCorridor extends MiteStructurePiece {
	public MiteNetherFortressLongCorridor() {}
	private MiteNetherFortressLongCorridor(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
	}
	public static MiteNetherFortressLongCorridor create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x, y, z, -3, 0, 0, 9, 7, 9, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressLongCorridor(depth, box, orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) {}
	@Override protected void readFields(MiteStructureTag tag) {}
	@Override public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world,clip,0,0,0,8,1,8,112,112,false); fill(world,clip,0,2,0,8,5,8,0,0,false);
		fill(world,clip,0,6,0,8,6,5,112,112,false); fill(world,clip,0,2,0,2,5,0,112,112,false);
		fill(world,clip,6,2,0,8,5,0,112,112,false); fill(world,clip,1,3,0,1,4,0,113,113,false);
		fill(world,clip,7,3,0,7,4,0,113,113,false); fill(world,clip,0,2,4,8,2,8,112,112,false);
		fill(world,clip,1,1,4,2,2,4,0,0,false); fill(world,clip,6,1,4,7,2,4,0,0,false);
		fill(world,clip,0,3,8,8,3,8,113,113,false); fill(world,clip,0,3,6,0,3,7,113,113,false);
		fill(world,clip,8,3,6,8,3,7,113,113,false); fill(world,clip,0,3,4,0,5,5,112,112,false);
		fill(world,clip,8,3,4,8,5,5,112,112,false); fill(world,clip,1,3,5,2,5,5,112,112,false);
		fill(world,clip,6,3,5,7,5,5,112,112,false); fill(world,clip,1,4,5,1,5,5,113,113,false);
		fill(world,clip,7,4,5,7,5,5,113,113,false);
		for (int z=0;z<=5;z++) for (int x=0;x<=8;x++) fillDown(world,112,0,x,-1,z,clip);
		return true;
	}
}
