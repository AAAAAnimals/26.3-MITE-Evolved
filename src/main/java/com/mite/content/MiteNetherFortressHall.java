package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agv}: 13x14x13 fortress hall. */
public final class MiteNetherFortressHall extends MiteStructurePiece {
	public MiteNetherFortressHall() {}
	private MiteNetherFortressHall(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
	}
	public static MiteNetherFortressHall create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x, y, z, -5, -3, 0, 13, 14, 13, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressHall(depth, box, orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) {}
	@Override protected void readFields(MiteStructureTag tag) {}
	@Override public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world,clip,0,3,0,12,4,12,112,112,false); fill(world,clip,0,5,0,12,13,12,0,0,false);
		fill(world,clip,0,5,0,1,12,12,112,112,false); fill(world,clip,11,5,0,12,12,12,112,112,false);
		fill(world,clip,2,5,11,4,12,12,112,112,false); fill(world,clip,8,5,11,10,12,12,112,112,false);
		fill(world,clip,5,9,11,7,12,12,112,112,false); fill(world,clip,2,5,0,4,12,1,112,112,false);
		fill(world,clip,8,5,0,10,12,1,112,112,false); fill(world,clip,5,9,0,7,12,1,112,112,false);
		fill(world,clip,2,11,2,10,12,10,112,112,false); fill(world,clip,5,8,0,7,8,0,113,113,false);
		for (int i=1;i<=11;i+=2) {
			fill(world,clip,i,10,0,i,11,0,113,113,false); fill(world,clip,i,10,12,i,11,12,113,113,false);
			fill(world,clip,0,10,i,0,11,i,113,113,false); fill(world,clip,12,10,i,12,11,i,113,113,false);
			placeBlock(world,112,0,i,13,0,clip); placeBlock(world,112,0,i,13,12,clip);
			placeBlock(world,112,0,0,13,i,clip); placeBlock(world,112,0,12,13,i,clip);
			placeBlock(world,113,0,i+1,13,0,clip); placeBlock(world,113,0,i+1,13,12,clip);
			placeBlock(world,113,0,0,13,i+1,clip); placeBlock(world,113,0,12,13,i+1,clip);
		}
		placeBlock(world,113,0,0,13,0,clip); placeBlock(world,113,0,0,13,12,clip);
		placeBlock(world,113,0,0,13,0,clip); placeBlock(world,113,0,12,13,0,clip);
		for (int z=3;z<=9;z+=2) {
			fill(world,clip,1,7,z,1,8,z,113,113,false);
			fill(world,clip,11,7,z,11,8,z,113,113,false);
		}
		fill(world,clip,4,2,0,8,2,12,112,112,false); fill(world,clip,0,2,4,12,2,8,112,112,false);
		fill(world,clip,4,0,0,8,1,3,112,112,false); fill(world,clip,4,0,9,8,1,12,112,112,false);
		fill(world,clip,0,0,4,3,1,8,112,112,false); fill(world,clip,9,0,4,12,1,8,112,112,false);
		for (int x=4;x<=8;x++) for (int z=0;z<=2;z++) { fillDown(world,112,0,x,-1,z,clip); fillDown(world,112,0,x,-1,12-z,clip); }
		for (int x=0;x<=2;x++) for (int z=4;z<=8;z++) { fillDown(world,112,0,x,-1,z,clip); fillDown(world,112,0,12-x,-1,z,clip); }
		fill(world,clip,5,5,5,7,5,7,112,112,false); fill(world,clip,6,1,6,6,4,6,0,0,false);
		placeBlock(world,112,0,6,0,6,clip);
		placeBlock(world,10,0,6,5,6,clip);
		if (clip.contains(worldX(6,6), worldY(5), worldZ(6,6)))
			world.fortressLavaImmediately(random, worldX(6,6), worldY(5), worldZ(6,6));
		return true;
	}
}
