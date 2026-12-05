package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code aha}: 13x14x13 castle large hall geometry. */
public final class MiteNetherFortressLargeHall extends MiteStructurePiece {
	public MiteNetherFortressLargeHall() {}
	private MiteNetherFortressLargeHall(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
	}
	public static MiteNetherFortressLargeHall create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x,y,z,-5,-3,0,13,14,13,orientation);
		return box.minY > 10 && findIntersecting(pieces,box)==null ? new MiteNetherFortressLargeHall(depth,box,orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) {}
	@Override protected void readFields(MiteStructureTag tag) {}
	@Override public boolean place(MiteStructurePlacementWorld w, Random r, MiteStructureBoundingBox c) {
		fill(w,c,0,3,0,12,4,12,112,112,false); fill(w,c,0,5,0,12,13,12,0,0,false);
		fill(w,c,0,5,0,1,12,12,112,112,false); fill(w,c,11,5,0,12,12,12,112,112,false);
		fill(w,c,2,5,11,4,12,12,112,112,false); fill(w,c,8,5,11,10,12,12,112,112,false);
		fill(w,c,5,9,11,7,12,12,112,112,false); fill(w,c,2,5,0,4,12,1,112,112,false);
		fill(w,c,8,5,0,10,12,1,112,112,false); fill(w,c,5,9,0,7,12,1,112,112,false);
		fill(w,c,2,11,2,10,12,10,112,112,false);
		for(byte i=1;i<=11;i+=2){
			fill(w,c,i,10,0,i,11,0,113,113,false); fill(w,c,i,10,12,i,11,12,113,113,false);
			fill(w,c,0,10,i,0,11,i,113,113,false); fill(w,c,12,10,i,12,11,i,113,113,false);
			placeBlock(w,112,0,i,13,0,c); placeBlock(w,112,0,i,13,12,c);
			placeBlock(w,112,0,0,13,i,c); placeBlock(w,112,0,12,13,i,c);
			placeBlock(w,113,0,i+1,13,0,c); placeBlock(w,113,0,i+1,13,12,c);
			placeBlock(w,113,0,0,13,i+1,c); placeBlock(w,113,0,12,13,i+1,c);
		}
		placeBlock(w,113,0,0,13,0,c); placeBlock(w,113,0,0,13,12,c);
		placeBlock(w,113,0,0,13,0,c); placeBlock(w,113,0,12,13,0,c);
		for(byte i=3;i<=9;i+=2){ fill(w,c,1,7,i,1,8,i,113,113,false); fill(w,c,11,7,i,11,8,i,113,113,false); }
		// aha:64-110: stairs and soul-sand/wart beds, not spawners or lava.
		int stairs = stairMetadata(3);
		for (int step=0;step<=6;step++) {
			int z=step+4;
			for (int x=5;x<=7;x++) placeBlock(w,114,stairs,x,5+step,z,c);
			if (z>=5 && z<=8) fill(w,c,5,5,z,7,step+4,z,112,112,false);
			else if (z>=9 && z<=10) fill(w,c,5,8,z,7,step+4,z,112,112,false);
			if (step>=1) fill(w,c,5,6+step,z,7,9+step,z,0,0,false);
		}
		for (int x=5;x<=7;x++) placeBlock(w,114,stairs,x,12,11,c);
		fill(w,c,5,6,7,5,7,7,113,113,false); fill(w,c,7,6,7,7,7,7,113,113,false);
		fill(w,c,5,13,12,7,13,12,0,0,false);
		fill(w,c,2,5,2,3,5,3,112,112,false); fill(w,c,2,5,9,3,5,10,112,112,false);
		fill(w,c,2,5,4,2,5,8,112,112,false); fill(w,c,9,5,2,10,5,3,112,112,false);
		fill(w,c,9,5,9,10,5,10,112,112,false); fill(w,c,10,5,4,10,5,8,112,112,false);
		int left=stairMetadata(0), right=stairMetadata(1);
		placeBlock(w,114,right,4,5,2,c); placeBlock(w,114,right,4,5,3,c);
		placeBlock(w,114,right,4,5,9,c); placeBlock(w,114,right,4,5,10,c);
		placeBlock(w,114,left,8,5,2,c); placeBlock(w,114,left,8,5,3,c);
		placeBlock(w,114,left,8,5,9,c); placeBlock(w,114,left,8,5,10,c);
		fill(w,c,3,4,4,4,4,8,88,88,false); fill(w,c,8,4,4,9,4,8,88,88,false);
		fill(w,c,3,5,4,4,5,8,115,115,false); fill(w,c,8,5,4,9,5,8,115,115,false);
		fill(w,c,4,2,0,8,2,12,112,112,false); fill(w,c,0,2,4,12,2,8,112,112,false);
		fill(w,c,4,0,0,8,1,3,112,112,false); fill(w,c,4,0,9,8,1,12,112,112,false);
		fill(w,c,0,0,4,3,1,8,112,112,false); fill(w,c,9,0,4,12,1,8,112,112,false);
		for(int x=4;x<=8;x++)for(int z=0;z<=2;z++){fillDown(w,112,0,x,-1,z,c);fillDown(w,112,0,x,-1,12-z,c);}
		for(int x=0;x<=2;x++)for(int z=4;z<=8;z++){fillDown(w,112,0,x,-1,z,c);fillDown(w,112,0,12-x,-1,z,c);}
		return true;
	}
}
