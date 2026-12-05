package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄道路（canonical {@code ajk}，3×3×(7·k)；Length 字段；layout 生成建筑与延伸道路）。 */
public final class MiteVillageRoad extends MiteVillagePiece {
	private int length;

	public MiteVillageRoad() {
	}

	public MiteVillageRoad(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.length = Math.max(bb.sizeX(), bb.sizeZ());
	}

	/** canonical {@code ajk.a(ajj,List,Random,x,y,z,dir):82-91}。 */
	public static MiteStructureBoundingBox createBox(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir) {
		for (int var7 = 7 * MiteStructureRandom.range(rand, 3, 5); var7 >= 7; var7 -= 7) {
			MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 3, 3, var7, dir);
			if (MiteStructurePiece.findIntersecting(list, bb) == null) {
				return bb;
			}
		}
		return null;
	}

	/** canonical {@code ajk.a(ait,List,Random):30-80}。 */
	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteVillageStartPiece s = (MiteVillageStartPiece) start;
		boolean created = false;
		for (int var5 = rand.nextInt(5); var5 < this.length - 8; var5 += 2 + rand.nextInt(5)) {
			MiteStructurePiece p = this.connectA(s, list, rand, 0, var5);
			if (p != null) {
				var5 += Math.max(p.boundingBox().sizeX(), p.boundingBox().sizeZ());
				created = true;
			}
		}
		for (int var7 = rand.nextInt(5); var7 < this.length - 8; var7 += 2 + rand.nextInt(5)) {
			MiteStructurePiece p = this.connectB(s, list, rand, 0, var7);
			if (p != null) {
				var7 += Math.max(p.boundingBox().sizeX(), p.boundingBox().sizeZ());
				created = true;
			}
		}
		if (created && rand.nextInt(3) > 0) {
			switch (this.coordBaseMode) {
				case 0:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, this.boundingBox.maxZ - 2, 1, this.depth());
					break;
				case 1:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, this.depth());
					break;
				case 2:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, this.boundingBox.minZ, 1, this.depth());
					break;
				case 3:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.maxX - 2, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, this.depth());
					break;
				default:
					break;
			}
		}
		if (created && rand.nextInt(3) > 0) {
			switch (this.coordBaseMode) {
				case 0:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, this.boundingBox.maxZ - 2, 3, this.depth());
					break;
				case 1:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, this.depth());
					break;
				case 2:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, this.boundingBox.minZ, 3, this.depth());
					break;
				case 3:
					MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.maxX - 2, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, this.depth());
					break;
				default:
					break;
			}
		}
	}

	/** R196 ajk.a(abw,Random,agf):93-107; terrain road placement only. */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		int block = desert ? 24 : 13;
		int metadata = desert ? 0 : 1;
		for (int x = boundingBox.minX; x <= boundingBox.maxX; x++) {
			for (int z = boundingBox.minZ; z <= boundingBox.maxZ; z++) {
				int y = world.topSolid(x, z) - 1;
				if (clip.contains(x, 64, z)) world.set(x, y, z, block, metadata, 2);
			}
		}
		return true;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putInt("Length", this.length);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.length = t.requireInt("Length");
	}
}
