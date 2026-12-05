package com.mite.content;

import java.util.Random;

/** S1-066 结构准备：沼泽小屋组件（canonical {@code ahp}，7×5×9；Witch 状态）。 */
public final class MiteWitchHutPiece extends MiteTemplePiece {
	private boolean hasWitch;
	// ahp.has_made_chest原类没有序列化；不能擅自增加持久语义。
	private boolean hasMadeChest;

	/** ahp.a:59-117，建筑、宝箱、支柱、女巫顺序不变。 */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!alignToGround(world, clip, 0)) return false; // ahp:60-62, before any block or random use
		box(world,clip,1,1,1,5,1,7,5,1);
		box(world,clip,1,4,2,5,4,7,5,1);
		box(world,clip,2,1,0,4,1,0,5,1);
		box(world,clip,2,2,2,3,3,2,5,1);
		box(world,clip,1,2,3,1,3,6,5,1);
		box(world,clip,5,2,3,5,3,6,5,1);
		box(world,clip,2,2,7,4,3,7,5,1);
		box(world,clip,1,0,2,1,3,2,17,0);
		box(world,clip,5,0,2,5,3,2,17,0);
		box(world,clip,1,0,7,1,3,7,17,0);
		box(world,clip,5,0,7,5,3,7,17,0);
		placeBlock(world,85,0,2,3,2,clip);
		placeBlock(world,85,0,3,3,7,clip);
		placeBlock(world,0,0,1,3,4,clip);
		placeBlock(world,0,0,5,3,4,clip);
		placeBlock(world,0,0,5,3,5,clip);
		placeBlock(world,140,7,1,3,5,clip);
		placeBlock(world,118,0,4,2,6,clip);
		placeBlock(world,85,0,1,2,1,clip);
		placeBlock(world,85,0,5,2,1,clip);
		box(world,clip,0,4,1,6,4,1,134,stairs(3));
		box(world,clip,0,4,2,0,4,7,134,stairs(0));
		box(world,clip,6,4,2,6,4,7,134,stairs(1));
		box(world,clip,0,4,8,6,4,8,134,stairs(2));
		if (!hasMadeChest) hasMadeChest = world.witchHutChest(random, worldX(2,6), worldY(2), worldZ(2,6), 4 + random.nextInt(5), clip, coordBaseMode);
		for (int z = 2; z <= 7; z += 5) for (int x = 1; x <= 5; x += 4) {
			int wx=worldX(x,z), wy=worldY(-1), wz=worldZ(x,z);
			if (clip.contains(wx,wy,wz)) while (wy > 1) {
				int id=world.block(wx,wy,wz);
				if (id != 0 && !world.liquid(wx,wy,wz) && id != 111) break;
				world.set(wx,wy,wz,17,0,2);
				wy--;
			}
		}
		if (!hasWitch) {
			int x=worldX(2,5), y=worldY(2), z=worldZ(2,5);
			if (clip.contains(x,y,z)) { hasWitch=true; world.witch(x+0.5,y,z+0.5); }
		}
		return true;
	}
	private void box(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1,int y1,int z1,int x2,int y2,int z2,int id,int metadata) {
		for(int y=y1;y<=y2;y++) for(int x=x1;x<=x2;x++) for(int z=z1;z<=z2;z++) placeBlock(world,id,metadata,x,y,z,clip);
	}
	/** ait.c针对aqz.ay的楼梯分支:325-364。 */
	private int stairs(int metadata) {
		return switch(coordBaseMode) {
			case 0 -> metadata==2?3:metadata==3?2:metadata;
			case 1 -> switch(metadata){case 0->2;case 1->3;case 2->0;default->1;};
			case 3 -> switch(metadata){case 0->2;case 1->3;case 2->1;default->0;};
			default -> metadata;
		};
	}

	public MiteWitchHutPiece() {
	}

	public MiteWitchHutPiece(Random rand, int x, int z) {
		super(rand, x, 64, z, 7, 5, 9);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Witch", this.hasWitch);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.hasWitch = t.requireBoolean("Witch");
	}
}
