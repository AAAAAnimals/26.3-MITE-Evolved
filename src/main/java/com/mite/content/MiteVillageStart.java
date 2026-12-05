package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：村庄 start（canonical {@code aix}，id "Village"）。
 *
 * <p>canonical {@code aix:10-41}：建加权表 → 造水井 {@code ajj} 并入 children → 水井 layout 递归扩张 → {@code c()} 重算 BB →
 * {@code Valid = 非路段件数 > 2}。
 */
public final class MiteVillageStart extends MiteStructureStart {
	private boolean valid;

	public MiteVillageStart() {
	}

	public MiteVillageStart(MiteStructureWorld world, Random rand, int cx, int cz, int size) {
		super(cx, cz);
		List<MiteVillageWeightedEntry> weighted = MiteVillagePieces.weightedList(rand, size);
		MiteVillageStartPiece well = new MiteVillageStartPiece(world, 0, rand, (cx << 4) + 2, (cz << 4) + 2, weighted, size);
		this.children.add(well);
		well.layout(well, this.children, rand);
		// canonical aix:19-29：待处理队列循环（roads 优先；均空才停止）
		List<MiteStructurePiece> roads = well.roads;
		List<MiteStructurePiece> builds = well.buildings;
		while (!roads.isEmpty() || !builds.isEmpty()) {
			if (roads.isEmpty()) {
				int idx = rand.nextInt(builds.size());
				MiteStructurePiece p = builds.remove(idx);
				p.layout(well, this.children, rand);
			} else {
				int idx = rand.nextInt(roads.size());
				MiteStructurePiece p = roads.remove(idx);
				p.layout(well, this.children, rand);
			}
		}
		this.recomputeBoundingBox();
		int count = 0;
		for (MiteStructurePiece p : this.children) {
			if (!(p instanceof MiteVillageRoad)) {
				count++;
			}
		}
		this.valid = count > 2;
	}

	@Override
	public boolean isValid() {
		return this.valid;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Valid", this.valid);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.valid = t.requireBoolean("Valid");
	}
}
