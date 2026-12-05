package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agx}: mirrored 5x7x5 castle chest room. */
public final class MiteNetherFortressChestRoomMirror extends MiteStructurePiece {
	private boolean chest;
	public MiteNetherFortressChestRoomMirror() {}
	private MiteNetherFortressChestRoomMirror(int depth, MiteStructureBoundingBox box, int orientation, Random random) {
		super(depth); this.coordBaseMode = orientation; this.boundingBox = box;
		this.chest = random.nextInt(3) == 0; // agx:<init>:10-15
	}
	public static MiteNetherFortressChestRoomMirror create(List<MiteStructurePiece> pieces, Random random,
			int x, int y, int z, int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x, y, z, -1, 0, 0, 5, 7, 5, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressChestRoomMirror(depth, box, orientation, random) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) { tag.putBoolean("Chest", chest); }
	@Override protected void readFields(MiteStructureTag tag) { chest = tag.requireBoolean("Chest"); }
	@Override public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world,clip,0,0,0,4,1,4,112,112,false); fill(world,clip,0,2,0,4,5,4,0,0,false);
		fill(world,clip,4,2,0,4,5,4,112,112,false); fill(world,clip,4,3,1,4,4,1,113,113,false);
		fill(world,clip,4,3,3,4,4,3,113,113,false); fill(world,clip,0,2,0,0,5,0,112,112,false);
		fill(world,clip,0,2,4,3,5,4,112,112,false); fill(world,clip,1,3,4,1,4,4,113,113,false);
		fill(world,clip,3,3,4,3,4,4,113,113,false);
		if (chest) {
			int y = worldY(2), x = worldX(3, 3), z = worldZ(3, 3);
			if (clip.contains(x, y, z)) {
				chest = false;
				int rolls = 2 + random.nextInt(4);
				String facing = random.nextInt(2) == 0 ? "WEST" : "SOUTH";
				world.fortressChest(random, x, y, z, rolls, facing, coordBaseMode);
			}
		}
		fill(world,clip,0,6,0,4,6,4,112,112,false);
		for (int x=0;x<=4;x++) for (int z=0;z<=4;z++) fillDown(world,112,0,x,-1,z,clip);
		return true;
	}
}
