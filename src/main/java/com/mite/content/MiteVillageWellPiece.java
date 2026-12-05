package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄水井件基类（canonical {@code ajo}，id "ViW"；layout 生成四向道路）。 */
public class MiteVillageWellPiece extends MiteVillagePiece {
	public MiteVillageWellPiece() {
	}

	public MiteVillageWellPiece(MiteVillageStartPiece start, int depth, Random rand, int x, int z) {
		super(start, depth);
		this.coordBaseMode = rand.nextInt(4);
		// canonical ajo:11-18（0/2 与 default 同式）
		this.boundingBox = new MiteStructureBoundingBox(x, 64, z, x + 6 - 1, 78, z + 6 - 1);
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteVillageStartPiece s = (MiteVillageStartPiece) start;
		MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX - 1, this.boundingBox.maxY - 4, this.boundingBox.minZ + 1, 1, this.depth());
		MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.maxX + 1, this.boundingBox.maxY - 4, this.boundingBox.minZ + 1, 3, this.depth());
		MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX + 1, this.boundingBox.maxY - 4, this.boundingBox.minZ - 1, 2, this.depth());
		MiteVillagePieces.spawnRoad(s, list, rand, this.boundingBox.minX + 1, this.boundingBox.maxY - 4, this.boundingBox.maxZ + 1, 0, this.depth());
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
	}

	/** R196 ajo.a(abw,Random,agf):29-64; water-well block placement. */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// R196 ajo:31-38: average terrain height, then offset by +3 before
		// placing the fixed 6x15 well volume.
		if (!prepareGround(world, clip, 3)) return true;
		int wall = 4; // aqz.B = 圆石 4（canonical 无井专用变体；沙漠换材仍由基类 d() 统一处理）
		// R196 ajo:40 = ait.a(world,bb,1,0,1,4,12,4,aqz.B.cF,aqz.F.cF,false)（ait:445-459 六面 shell）：
		// 外壳六面（含 y=0 底面与 y=12 顶面）全是圆石 4，流水 8 只出现在 y=1..11 的 2x2 内腔。
		fill(world, clip, 1, 0, 1, 4, 12, 4, wall, 8, false);
		// R196 ajo:41-44：只把顶面 4 个内腔格 (2..3,12,2..3) 写成空气（不是向上 clearing）。
		for (int x = 2; x <= 3; x++) for (int z = 2; z <= 3; z++)
			placeBlock(world, 0, 0, x, 12, z, clip);
		for (int x : new int[] {1, 4}) for (int z : new int[] {1, 4}) {
			placeBlock(world, 85, 0, x, 13, z, clip);
			placeBlock(world, 85, 0, x, 14, z, clip);
		}
		fill(world, clip, 1, 15, 1, 4, 15, 4, wall, wall, false); // ajo:53 aqz.B = 圆石井台顶（y1==y2 ⇒ 全 edge）
		for (int i = 0; i <= 5; i++) for (int j = 0; j <= 5; j++) {
			if (i == 0 || i == 5 || j == 0 || j == 5) {
				placeBlock(world, 13, 0, j, 11, i, clip); // ajo:56-58 aqz.K = 砂砾
				// ajo:59：this.b(world, x, 12, z, bb) 是 4 参 clearUpward 重载 —— 从 y=12 起把上方清成空气，
				// 不是向下填砂砾（原实现 fillDown(13) 会在井口上方堆一圈砂砾柱）。
				clearUpward(world, j, 12, i, clip);
			}
		}
		return true;
	}
}
