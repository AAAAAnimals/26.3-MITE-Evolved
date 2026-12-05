package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agt}: 5x14x10 castle stairs. */
public final class MiteNetherFortressCastleStairs extends MiteStructurePiece {
	public MiteNetherFortressCastleStairs() {}
	private MiteNetherFortressCastleStairs(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth); this.coordBaseMode=orientation; this.boundingBox=box;
	}
	public static MiteNetherFortressCastleStairs create(List<MiteStructurePiece> pieces,int x,int y,int z,int orientation,int depth){
		MiteStructureBoundingBox box=MiteStructureBoundingBox.oriented(x,y,z,-1,-7,0,5,14,10,orientation);
		return box.minY>10&&findIntersecting(pieces,box)==null?new MiteNetherFortressCastleStairs(depth,box,orientation):null;
	}
	@Override protected void writeFields(MiteStructureTag tag){}
	@Override protected void readFields(MiteStructureTag tag){}
	@Override public boolean place(MiteStructurePlacementWorld w,Random r,MiteStructureBoundingBox c){
		int stairs = stairMetadata(2);
		for(int z=0;z<=9;z++){
			int low=Math.max(1,7-z), high=Math.min(Math.max(low+5,14-z),13);
			fill(w,c,0,0,z,4,low,z,112,112,false); fill(w,c,1,low+1,z,3,high-1,z,0,0,false);
			if(z<=6){ placeBlock(w,114,stairs,1,low+1,z,c); placeBlock(w,114,stairs,2,low+1,z,c); placeBlock(w,114,stairs,3,low+1,z,c); }
			fill(w,c,0,high,z,4,high,z,112,112,false); fill(w,c,0,low+1,z,0,high-1,z,112,112,false); fill(w,c,4,low+1,z,4,high-1,z,112,112,false);
			if((z&1)==0){ fill(w,c,0,low+2,z,0,low+3,z,113,113,false); fill(w,c,4,low+2,z,4,low+3,z,113,113,false); }
			for(int x=0;x<=4;x++) fillDown(w,112,0,x,-1,z,c);
		}
		return true;
	}
}
