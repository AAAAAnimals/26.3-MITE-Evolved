package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 直道（canonical {@code aij}，SHS；5×5×7；Left/Right 独立 nextInt(2)）。 */
public final class MiteStrongholdStraight extends MiteStrongholdPiece {
	private boolean left;
	private boolean right;

	public MiteStrongholdStraight() {
	}

	public MiteStrongholdStraight(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
		this.left = rand.nextInt(2) == 0;
		this.right = rand.nextInt(2) == 0;
	}

	public static MiteStrongholdStraight create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 5, 5, 7, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdStraight(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteStrongholdStartPiece s = (MiteStrongholdStartPiece) start;
		this.connectA(s, list, rand, 1, 1);
		if (this.left) {
			this.connectB(s, list, rand, 1, 2);
		}
		if (this.right) {
			this.connectC(s, list, rand, 1, 2);
		}
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aij.a:52-73
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 4, 4, 6, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 1, 1, 0);
		placeDoor(world, clip, MiteStrongholdDoor.A, 1, 1, 6);
		// A01-006: canonical aij.java:60-63（aij.a 四个 0.1 概率 aqz.av.cF=火把，dx/dy/dz 相对坐标）。
		// 原实现经 placeWithChance→placeRelativeDefault 直接写 50/meta0 ⇒ 适配器映成地面 TORCH。
		// 改为接 MiteStructurePiece.placeRelativeTorchWithDefaultMetadata（canonical
		// placeBlockWithChanceAndDefaultMetadata→setBlockWithDefaultMetadata→BlockMounted.getDefaultMetadata
		// 支撑选择链），按支撑落墙/地火把；Random 消费顺序不变（nextFloat < 0.1 先于放置）。
		placeRelativeTorchIfChance(world, random, 0.1F, 1, 2, 1, clip);
		placeRelativeTorchIfChance(world, random, 0.1F, 3, 2, 1, clip);
		placeRelativeTorchIfChance(world, random, 0.1F, 1, 2, 5, clip);
		placeRelativeTorchIfChance(world, random, 0.1F, 3, 2, 5, clip);
		if (this.left) fill(world, clip, 0, 1, 2, 0, 3, 4, 0, 0, false);
		if (this.right) fill(world, clip, 4, 1, 2, 4, 3, 4, 0, 0, false);
		return true;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Left", this.left);
		t.putBoolean("Right", this.right);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.left = t.requireBoolean("Left");
		this.right = t.requireBoolean("Right");
	}

	/** A01-006（追加方法）：canonical placeBlockWithChanceAndDefaultMetadata 的 Random 顺序：先抽 nextFloat<chance，再走默认 metadata 放置。 */
	private void placeRelativeTorchIfChance(MiteStructurePlacementWorld world, Random random, float chance,
			int dx, int dy, int dz, MiteStructureBoundingBox clip) {
		if (random.nextFloat() < chance) placeRelativeTorchWithDefaultMetadata(world, dx, dy, dz, clip);
	}
}
