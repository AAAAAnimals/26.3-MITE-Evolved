package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code ahf}: 7x11x7 stair-room geometry. */
public final class MiteNetherFortressStairsRoom extends MiteStructurePiece {
	public MiteNetherFortressStairsRoom() {}
	private MiteNetherFortressStairsRoom(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
	}
	public static MiteNetherFortressStairsRoom create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x,y,z,-2,0,0,7,11,7,orientation);
		return box.minY > 10 && findIntersecting(pieces,box)==null ? new MiteNetherFortressStairsRoom(depth,box,orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) {}
	@Override protected void readFields(MiteStructureTag tag) {}
	@Override public boolean place(MiteStructurePlacementWorld w, Random r, MiteStructureBoundingBox c) {
		fill(w,c,0,0,0,6,1,6,112,112,false); fill(w,c,0,2,0,6,10,6,0,0,false);
		fill(w,c,0,2,0,1,8,0,112,112,false); fill(w,c,5,2,0,6,8,0,112,112,false);
		fill(w,c,0,2,1,0,8,6,112,112,false); fill(w,c,6,2,1,6,8,6,112,112,false);
		fill(w,c,1,2,6,5,8,6,112,112,false);
		fill(w,c,0,3,2,0,5,4,113,113,false); fill(w,c,6,3,2,6,5,2,113,113,false);
		fill(w,c,6,3,4,6,5,4,113,113,false);
		placeBlock(w,112,0,5,2,5,c);
		fill(w,c,4,2,5,4,3,5,112,112,false); fill(w,c,3,2,5,3,4,5,112,112,false);
		fill(w,c,2,2,5,2,5,5,112,112,false); fill(w,c,1,2,5,1,6,5,112,112,false);
		fill(w,c,1,7,1,5,7,4,112,112,false); fill(w,c,6,8,2,6,8,4,0,0,false);
		fill(w,c,2,6,0,4,8,0,112,112,false); fill(w,c,2,5,0,4,5,0,113,113,false);
		for(int x=0;x<=6;x++)for(int z=0;z<=6;z++)fillDown(w,112,0,x,-1,z,c);
		return true;
	}
}
