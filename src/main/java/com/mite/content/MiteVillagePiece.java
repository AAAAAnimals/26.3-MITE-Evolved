package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：村庄组件基类（canonical {@code ajm}，准备相关子集；不含方块放置/元数据替换）。
 *
 * <p>字段 {@code horizontalPos}(k=HPos)、{@code vCount}(VCount)、{@code desert}(Desert)；序列化 HPos/VCount/Desert。
 * 连接 helper {@code connectA}/{@code connectB} = canonical {@code ajm.a/b}（调用 {@code aiy.a} 包装 → {@code aiy.d} 建筑生成）。
 * {@link #sizeOk} = canonical {@code ajm.a(agf)}（{@code bb.b > 10}，即 minY>10）。
 */
public abstract class MiteVillagePiece extends MiteStructurePiece {
	protected int horizontalPos = -1;
	private int vCount;
	protected boolean desert;

	protected MiteVillagePiece() {
	}

	protected MiteVillagePiece(MiteVillageStartPiece start, int depth) {
		super(depth);
		if (start != null) {
			// canonical ajm.java:12-16：取 ajj.b（起点自己的 public 字段），不是 ajm.b（起点恒 false）。
			this.desert = start.desertBiome;
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		t.putInt("HPos", this.horizontalPos);
		t.putInt("VCount", this.vCount);
		t.putBoolean("Desert", this.desert);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		this.horizontalPos = t.requireInt("HPos");
		this.vCount = t.requireInt("VCount");
		this.desert = t.requireBoolean("Desert");
	}

	/**
	 * canonical {@code ajm.d:90-118}：沙漠村把原木 17/圆石 4/木板 5/砂砾 13 换成砂岩 24，
	 * 木楼梯 53 与石楼梯 67 换成砂岩楼梯 128；非沙漠村原样返回。
	 */
	private int desertBlockId(int id) {
		if (!this.desert) return id;
		return switch (id) {
			case 17, 4, 5, 13 -> 24;   // aqz.O/B/C/K → aqz.V
			case 53, 67 -> 128;        // aqz.ay/aM → aqz.bV
			default -> id;
		};
	}

	/**
	 * canonical {@code ajm.e:120-136}：沙漠村原木/圆石元数据归 0、木板改 2；
	 * 砂砾无论是否沙漠都归 1。
	 */
	private int desertMetadata(int id, int metadata) {
		if (this.desert) {
			if (id == 17 || id == 4) return 0;
			if (id == 5) return 2;
		}
		return id == 13 ? 1 : metadata;
	}

	/** canonical {@code ajm.a(world,id,meta,x,y,z,bb):139-143}：所有落块先换材再交给基类。 */
	@Override
	protected void placeBlock(MiteStructurePlacementWorld world, int id, int metadata, int x, int y, int z, MiteStructureBoundingBox clip) {
		super.placeBlock(world, desertBlockId(id), desertMetadata(id, metadata), x, y, z, clip);
	}

	/**
	 * canonical {@code ajm.b(world,id,meta,x,y,z,bb):154-159}（A01-021）：向下填充（{@code ait.b:614-632}）
	 * 与普通落块一样先换材，故沙漠村的 -1 以下地基是砂岩 24 而不是圆石 4；非沙漠村原样透传。
	 * 覆盖判定（只填空气/液体/睡莲列，遇实心即停）完全沿用基类，未改动语义。
	 */
	@Override
	protected void fillDown(MiteStructurePlacementWorld world, int id, int metadata, int x, int y, int z, MiteStructureBoundingBox clip) {
		super.fillDown(world, desertBlockId(id), desertMetadata(id, metadata), x, y, z, clip);
	}

	/** canonical {@code ajm.a(ajj,List,Random,int,int):33-46}（→ aiy.a 包装 → aiy.d）。 */
	protected MiteStructurePiece connectA(MiteVillageStartPiece start, List<MiteStructurePiece> list, Random rand, int dy, int dz) {
		switch (this.coordBaseMode) {
			case 0:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 1, this.depth());
			case 1:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.minZ - 1, 2, this.depth());
			case 2:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 1, this.depth());
			case 3:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.minZ - 1, 2, this.depth());
			default:
				return null;
		}
	}

	/** canonical {@code ajm.b(ajj,List,Random,int,int):48-61}（→ aiy.a 包装 → aiy.d）。 */
	protected MiteStructurePiece connectB(MiteVillageStartPiece start, List<MiteStructurePiece> list, Random rand, int dy, int dz) {
		switch (this.coordBaseMode) {
			case 0:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 3, this.depth());
			case 1:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.maxZ + 1, 0, this.depth());
			case 2:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 3, this.depth());
			case 3:
				return MiteVillagePieces.spawnBuilding(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.maxZ + 1, 0, this.depth());
			default:
				return null;
		}
	}

	/** canonical {@code ajm.a(agf):79-81}。 */
	protected static boolean sizeOk(MiteStructureBoundingBox bb) {
		return bb != null && bb.minY > 10;
	}

	/** ait.a(world,clip,Random,...):690-696. */
	protected void placeVillageDoor(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x, int y, int z, int metadata) {
		int wx = worldX(x, z), wy = worldY(y), wz = worldZ(x, z);
		if (clip.contains(wx, wy, wz)) world.villageDoor(wx, wy, wz, metadata);
	}

	/** R196 ajm.b(abw,agf):63-77; average terrain height before component placement. */
	protected boolean prepareGround(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, int verticalOffset) {
		if (horizontalPos < 0) {
			int sum = 0, count = 0;
			for (int z = boundingBox.minZ; z <= boundingBox.maxZ; z++) {
				for (int x = boundingBox.minX; x <= boundingBox.maxX; x++) {
					if (clip.contains(x, 64, z)) {
						sum += Math.max(world.topSolid(x, z), world.providerAverageGroundLevel());
						count++;
					}
				}
			}
			horizontalPos = count == 0 ? -1 : sum / count;
			if (horizontalPos < 0) return false;
			// ajo uses +3; all ten other callers pass H for canonical +H-1.
			int offset = verticalOffset - (this instanceof MiteVillageWellPiece ? 0 : 1);
			boundingBox.offset(0, horizontalPos - boundingBox.maxY + offset, 0);
		}
		return true;
	}
}
