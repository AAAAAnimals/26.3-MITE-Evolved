package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄小屋（canonical {@code ajf}，5×6×5；Terrace 字段）。 */
public final class MiteVillageSmallHouse extends MiteVillagePiece {
	private boolean terrace;

	public MiteVillageSmallHouse() {
	}

	public MiteVillageSmallHouse(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.terrace = rand.nextBoolean();
	}

	public static MiteVillageSmallHouse create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 5, 6, 5, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageSmallHouse(s, depth, rand, bb, dir) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		// R196 ajf:18-21：先 super.a(tag) 写 HPos/VCount/Desert（ajm:19-24），再写 Terrace。
		super.writeFields(t);
		t.putBoolean("Terrace", this.terrace);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		// R196 ajf:23-27：先 super.b(tag) 读 HPos/VCount/Desert（ajm:26-31），再读 Terrace。
		super.readFields(t);
		this.terrace = t.requireBoolean("Terrace");
	}

	/** R196 ajf.a(abw,Random,agf):34-117; small-house block chain. */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// R196 ajf:36-43：首次放置先求平均地形高度 k，再 this.f.a(0, k - maxY + 6 - 1, 0) 对齐 BB；
		// prepareGround 的非井分支 offset = verticalOffset - 1 ⇒ 传 6 即得 +5（A01-017）。
		if (!prepareGround(world, clip, 6)) return true;
		fill(world, clip, 0, 0, 0, 4, 0, 4, 4, 4, false);   // ajf:45 地板 5x5 圆石 aqz.B
		fill(world, clip, 0, 4, 0, 4, 4, 4, 17, 17, false); // ajf:46 顶 5x5 原木 aqz.O（满层）
		fill(world, clip, 1, 4, 1, 3, 4, 3, 5, 5, false);   // ajf:47 内侧 3x3 木板 aqz.C
		// ajf:48-59：四角柱 (0|4,1..3,0|4) 圆石（不是 y=0/y=4 的 x/z 边带）。
		for (int y = 1; y <= 3; y++) {
			placeBlock(world, 4, 0, 0, y, 0, clip);
			placeBlock(world, 4, 0, 4, y, 0, clip);
			placeBlock(world, 4, 0, 0, y, 4, clip);
			placeBlock(world, 4, 0, 4, y, 4, clip);
		}
		fill(world, clip, 0, 1, 1, 0, 3, 3, 5, 5, false);   // ajf:60 左墙 x=0,z=1..3
		fill(world, clip, 4, 1, 1, 4, 3, 3, 5, 5, false);   // ajf:61 右墙 x=4,z=1..3
		fill(world, clip, 1, 1, 4, 3, 3, 4, 5, 5, false);   // ajf:62 后墙 z=4,x=1..3
		placeBlock(world, 102, 0, 0, 2, 2, clip);           // ajf:63 窗 aqz.bv
		placeBlock(world, 102, 0, 2, 2, 4, clip);           // ajf:64
		placeBlock(world, 102, 0, 4, 2, 2, clip);           // ajf:65
		// ajf:66-72 前板 z=0：x=1/x=3 三格竖板 + (2,3,0)，门洞 (2,1..2,0) 保持空。
		for (int y = 1; y <= 3; y++) {
			placeBlock(world, 5, 0, 1, y, 0, clip);
			placeBlock(world, 5, 0, 3, y, 0, clip);
		}
		placeBlock(world, 5, 0, 2, 3, 0, clip);
		// ajf:73-75：门前台阶 (2,0,-1)（aqz.aM=67，沙漠换 128），读原始地形后放置。
		if (blockAt(world, 2, 0, -1, clip) == 0 && blockAt(world, 2, -1, -1, clip) != 0) {
			placeBlock(world, 67, stairMetadata(3), 2, 0, -1, clip);
		}
		fill(world, clip, 1, 1, 1, 3, 3, 3, 0, 0, false);   // ajf:77 清 3x3x3 内腔
		// ajf:78-95：露台 = y=5 的 5x5 周边 16 格栅栏 aqz.be=85（不是 25 格原木满铺）。
		if (terrace) {
			for (int i = 0; i <= 4; i++) {
				placeBlock(world, 85, 0, i, 5, 0, clip);
				placeBlock(world, 85, 0, i, 5, 4, clip);
			}
			for (int i = 1; i <= 3; i++) {
				placeBlock(world, 85, 0, 0, 5, i, clip);
				placeBlock(world, 85, 0, 4, 5, i, clip);
			}
		}
		// ajf:97-103：露台件才有梯子 (3,1..4,3) aqz.aK=65。
		if (terrace) {
			int ladder = ladderMetadata(3);
			for (int y = 1; y <= 4; y++) placeBlock(world, 65, ladder, 3, y, 3, clip);
		}
		placeRelativeAdjusted(world, 50, 2, 3, 1, 4, clip); // ajf:105 墙火把 aqz.av，meta 4
		// ajf:107-112：每列先 clearUpward(y=6)，再从 y=-1 向下补圆石 aqz.B 地基（不是从 y=0）。
		for (int x = 0; x < 5; x++) {
			for (int z = 0; z < 5; z++) {
				clearUpward(world, x, 6, z, clip);
				fillDown(world, 4, 0, x, -1, z, clip);
			}
		}
		// ajf:114 this.a(world, bb, 1, 1, 2, 1) 落 ajm:83-84 的空实现 ⇒ 无方块写入、此处不加门。
		return true;
	}
}
