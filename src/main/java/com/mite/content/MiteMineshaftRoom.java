package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** S1-066 结构准备：矿井房间组件（canonical {@code agk}，忠实移植布局与 Entrances 序列化；不含放置）。 */
public final class MiteMineshaftRoom extends MiteStructurePiece {
	private final List<MiteStructureBoundingBox> entrances = new ArrayList<>();

	public MiteMineshaftRoom() {
	}

	public MiteMineshaftRoom(int depth, Random rand, int x, int z) {
		super(depth);
		this.boundingBox = new MiteStructureBoundingBox(x, 50, z, x + 7 + rand.nextInt(6), 54 + rand.nextInt(6), z + 7 + rand.nextInt(6));
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		int depth = this.depth();
		int var6 = this.boundingBox.sizeY() - 3 - 1;
		if (var6 <= 0) {
			var6 = 1;
		}
		int var5 = 0;
		while (var5 < this.boundingBox.sizeX()) {
			var5 += rand.nextInt(this.boundingBox.sizeX());
			if (var5 + 3 > this.boundingBox.sizeX()) {
				break;
			}
			MiteStructurePiece piece = MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + var5, this.boundingBox.minY + rand.nextInt(var6) + 1, this.boundingBox.minZ - 1, 2, depth);
			if (piece != null) {
				MiteStructureBoundingBox b = piece.boundingBox();
				this.entrances.add(new MiteStructureBoundingBox(b.minX, b.minY, this.boundingBox.minZ, b.maxX, b.maxY, this.boundingBox.minZ + 1));
			}
			var5 += 4;
		}
		var5 = 0;
		while (var5 < this.boundingBox.sizeX()) {
			var5 += rand.nextInt(this.boundingBox.sizeX());
			if (var5 + 3 > this.boundingBox.sizeX()) {
				break;
			}
			MiteStructurePiece piece = MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + var5, this.boundingBox.minY + rand.nextInt(var6) + 1, this.boundingBox.maxZ + 1, 0, depth);
			if (piece != null) {
				MiteStructureBoundingBox b = piece.boundingBox();
				this.entrances.add(new MiteStructureBoundingBox(b.minX, b.minY, this.boundingBox.maxZ - 1, b.maxX, b.maxY, this.boundingBox.maxZ));
			}
			var5 += 4;
		}
		var5 = 0;
		while (var5 < this.boundingBox.sizeZ()) {
			var5 += rand.nextInt(this.boundingBox.sizeZ());
			if (var5 + 3 > this.boundingBox.sizeZ()) {
				break;
			}
			MiteStructurePiece piece = MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + rand.nextInt(var6) + 1, this.boundingBox.minZ + var5, 1, depth);
			if (piece != null) {
				MiteStructureBoundingBox b = piece.boundingBox();
				this.entrances.add(new MiteStructureBoundingBox(this.boundingBox.minX, b.minY, b.minZ, this.boundingBox.minX + 1, b.maxY, b.maxZ));
			}
			var5 += 4;
		}
		var5 = 0;
		while (var5 < this.boundingBox.sizeZ()) {
			var5 += rand.nextInt(this.boundingBox.sizeZ());
			if (var5 + 3 > this.boundingBox.sizeZ()) {
				break;
			}
			MiteStructurePiece piece = MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + rand.nextInt(var6) + 1, this.boundingBox.minZ + var5, 3, depth);
			if (piece != null) {
				MiteStructureBoundingBox b = piece.boundingBox();
				this.entrances.add(new MiteStructureBoundingBox(this.boundingBox.maxX - 1, b.minY, b.minZ, this.boundingBox.maxX, b.maxY, b.maxZ));
			}
			var5 += 4;
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		// canonical agk:111-119：Entrances = NBT int[6] 列表（cg of ce）——真实类型保持，不包 compound（STR-PREP-04）。
		List<int[]> list = new ArrayList<>();
		for (MiteStructureBoundingBox b : this.entrances) {
			list.add(b.toIntArray());
		}
		t.putIntArrayList("Entrances", list);
	}

	/** agk.a(abw,Random,agf):94-107。 */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (touchesLiquid(world, clip)) return false;
		var b = boundingBox;
		fillAbsolute(world, clip, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, 3, 0, true);
		fillAbsolute(world, clip, b.minX, b.minY + 1, b.minZ, b.maxX, Math.min(b.minY + 3, b.maxY), b.maxZ, 0, 0, false);
		for (var entrance : entrances) {
			fillAbsolute(world, clip, entrance.minX, entrance.maxY - 2, entrance.minZ, entrance.maxX, entrance.maxY, entrance.maxZ, 0, 0, false);
		}
		domeAbsolute(world, clip, b.minX, b.minY + 4, b.minZ, b.maxX, b.maxY, b.maxZ, 0, false);
		return true;
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		// agk:122-127 appends on repeated reads; absent or later malformed entries retain earlier state.
		// Consume the int[] list lazily, preserving each preceding appended entrance on failure.
		for (int[] arr : t.requireIntArrayList("Entrances")) {
			this.entrances.add(new MiteStructureBoundingBox(arr));
		}
	}
}
