package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：Stronghold 组件基类（canonical {@code ail}）。
 *
 * <p>字段 {@code door}(EntryDoor)；{@link #randomDoor} = canonical {@code ail.a(Random):67-81}（nextInt(5)）。
 * 连接 helper {@code connectA/B/C} = canonical {@code ail.a/b/c:83-129}（均经 {@code ahs.a} 包装 → 受控生成 `c`）。
 */
public abstract class MiteStrongholdPiece extends MiteStructurePiece {
	protected MiteStrongholdDoor door = MiteStrongholdDoor.A;

	protected MiteStrongholdPiece() {
	}

	protected MiteStrongholdPiece(int depth) {
		super(depth);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		t.putString("EntryDoor", this.door.name());
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		this.door = MiteStrongholdDoor.valueOf(t.requireString("EntryDoor"));
	}

	/** canonical {@code ail.a(Random):67-81}。 */
	protected MiteStrongholdDoor randomDoor(Random rand) {
		switch (rand.nextInt(5)) {
			case 2:
				return MiteStrongholdDoor.B;
			case 3:
				return MiteStrongholdDoor.C;
			case 4:
				return MiteStrongholdDoor.D;
			default:
				return MiteStrongholdDoor.A;
		}
	}

	/** canonical {@code ail.a(aii,List,Random,int,int):83-96}（dir = coordBaseMode）。 */
	protected MiteStructurePiece connectA(MiteStrongholdStartPiece start, List<MiteStructurePiece> list, Random rand, int dy, int dz) {
		switch (this.coordBaseMode) {
			case 0:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX + dy, this.boundingBox.minY + dz, this.boundingBox.maxZ + 1, this.coordBaseMode, this.depth());
			case 1:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + dz, this.boundingBox.minZ + dy, this.coordBaseMode, this.depth());
			case 2:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX + dy, this.boundingBox.minY + dz, this.boundingBox.minZ - 1, this.coordBaseMode, this.depth());
			case 3:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + dz, this.boundingBox.minZ + dy, this.coordBaseMode, this.depth());
			default:
				return null;
		}
	}

	/** canonical {@code ail.b(aii,List,Random,int,int):98-111}。 */
	protected MiteStructurePiece connectB(MiteStrongholdStartPiece start, List<MiteStructurePiece> list, Random rand, int dy, int dz) {
		switch (this.coordBaseMode) {
			case 0:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 1, this.depth());
			case 1:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.minZ - 1, 2, this.depth());
			case 2:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 1, this.depth());
			case 3:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.minZ - 1, 2, this.depth());
			default:
				return null;
		}
	}

	/** canonical {@code ail.c(aii,List,Random,int,int):113-126}。 */
	protected MiteStructurePiece connectC(MiteStrongholdStartPiece start, List<MiteStructurePiece> list, Random rand, int dy, int dz) {
		switch (this.coordBaseMode) {
			case 0:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 3, this.depth());
			case 1:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.maxZ + 1, 0, this.depth());
			case 2:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + dy, this.boundingBox.minZ + dz, 3, this.depth());
			case 3:
				return MiteStrongholdPieces.spawn(start, list, rand, this.boundingBox.minX + dz, this.boundingBox.minY + dy, this.boundingBox.maxZ + 1, 0, this.depth());
			default:
				return null;
		}
	}

	/** canonical {@code ail.a(agf):128-130}。 */
	protected static boolean sizeOk(MiteStructureBoundingBox bb) {
		return bb != null && bb.minY > 10;
	}

	/**
	 * canonical {@code ail.a(world,random,bb,EntryDoor,x,y,z):24-65} 四门型完整布局：
	 * A/OPENING 3×3 全空气；B/WOOD_DOOR 七格石砖框 + 木门 64 meta0/8；
	 * C/GRATES (1,0)(1,1) 空气 + 七格铁栅栏 101；D/IRON_DOOR 石砖框 + 铁门 71 meta0/8 + 两枚按钮 77。
	 *
	 * <p>A01-014：canonical 该方法体内每个 {@code this.a(...)} 单点各自做世界坐标换算 + clip 判断
	 * （{@code ait.java:387-393}，fill 亦逐格走该单点），从不以首格 (dx,dy,dz) 是否在 clip 决定整扇门放不放。
	 * 原移植额外加了「首格不在 clip 即整体 return」，在 16×16 population 片（
	 * {@code MiteStructureGenerator.java:115-125}）下门跨片时首格落在前片、后两列落在后片 ⇒ 后片整门被跳过
	 * （A 漏清 3×3 开口、B/D 漏框与门、C 漏栅栏、D 还漏 z±1 按钮）。现删除该整体裁剪，改由逐块 helper
	 * 自身裁剪（{@code MiteStructurePiece.placeBlock:105-107} / {@code fill:274-282}），与 canonical 逐格等价；
	 * 本方法不消费 Random，坐标与 metadata 语义不变。
	 */
	protected void placeDoor(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, MiteStrongholdDoor door, int dx, int dy, int dz) {
		switch (door) {
			case A -> fill(world, clip, dx, dy, dz, dx + 2, dy + 2, dz, 0, 0, false);
			case B -> {
				frame7(world, clip, dx, dy, dz, 98);
				placeBlock(world, 64, 0, dx + 1, dy, dz, clip);
				placeBlock(world, 64, 8, dx + 1, dy + 1, dz, clip);
			}
			case C -> {
				placeBlock(world, 0, 0, dx + 1, dy, dz, clip);
				placeBlock(world, 0, 0, dx + 1, dy + 1, dz, clip);
				frame7(world, clip, dx, dy, dz, 101);
			}
			case D -> {
				frame7(world, clip, dx, dy, dz, 98);
				placeBlock(world, 71, 0, dx + 1, dy, dz, clip);
				placeBlock(world, 71, 8, dx + 1, dy + 1, dz, clip);
				placeBlock(world, 77, adjustedMetadata(77, 4), dx + 2, dy + 1, dz + 1, clip);
				placeBlock(world, 77, adjustedMetadata(77, 3), dx + 2, dy + 1, dz - 1, clip);
			}
		}
	}

	/** ail:31-37/44-50/53-59 的七格门框：左柱三格、顶中、右柱三格（相对 dx/dy/dz）。 */
	private void frame7(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, int dx, int dy, int dz, int id) {
		placeBlock(world, id, 0, dx, dy, dz, clip);
		placeBlock(world, id, 0, dx, dy + 1, dz, clip);
		placeBlock(world, id, 0, dx, dy + 2, dz, clip);
		placeBlock(world, id, 0, dx + 1, dy + 2, dz, clip);
		placeBlock(world, id, 0, dx + 2, dy + 2, dz, clip);
		placeBlock(world, id, 0, dx + 2, dy + 1, dz, clip);
		placeBlock(world, id, 0, dx + 2, dy, dz, clip);
	}
}
