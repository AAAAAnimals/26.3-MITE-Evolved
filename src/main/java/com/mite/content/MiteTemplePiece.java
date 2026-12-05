package com.mite.content;

import java.util.Random;

/**
 * S1-066 结构准备：Temple 组件基类（canonical {@code aho}，忠实移植准备相关子集）。
 *
 * <p>构造（canonical {@code aho:12-26}）：{@code width/height/depth} + {@code coordBaseMode=rand.nextInt(4)}，
 * 模式 0/2 → BB(x,y,z, x+w-1, y+h-1, z+d-1)，否则 → BB(x,y,z, x+d-1, y+h-1, z+w-1)（水平对调）。
 * 序列化（canonical {@code aho.a/b}）：Width/Height/Depth/HPos。
 *
 * <p>{@code horizontalPos}({@code d}) 的落地高度重算由放置入口调用 {@link #alignToGround}。
 */
public abstract class MiteTemplePiece extends MiteStructurePiece {
	protected int width;
	protected int height;
	protected int depth;
	protected int horizontalPos = -1;

	/** aho.a:44-68；HPos沿用原存档字段，仅首次在当前裁剪内求平均。 */
	protected boolean alignToGround(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, int offset) {
		if (horizontalPos >= 0) return true;
		int sum = 0, count = 0;
		for (int z = boundingBox.minZ; z <= boundingBox.maxZ; z++) {
			for (int x = boundingBox.minX; x <= boundingBox.maxX; x++) {
				if (clip.contains(x, 64, z)) {
					sum += Math.max(world.topSolid(x, z), world.providerAverageGroundLevel());
					count++;
				}
			}
		}
		if (count == 0) return false;
		horizontalPos = sum / count;
		boundingBox.offset(0, horizontalPos - boundingBox.minY + offset, 0);
		return true;
	}

	protected MiteTemplePiece() {
	}

	protected MiteTemplePiece(Random rand, int x, int y, int z, int w, int h, int d) {
		super(0);
		this.width = w;
		this.height = h;
		this.depth = d;
		this.coordBaseMode = rand.nextInt(4);
		switch (this.coordBaseMode) {
			case 0:
			case 2:
				this.boundingBox = new MiteStructureBoundingBox(x, y, z, x + w - 1, y + h - 1, z + d - 1);
				break;
			default:
				this.boundingBox = new MiteStructureBoundingBox(x, y, z, x + d - 1, y + h - 1, z + w - 1);
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		t.putInt("Width", this.width);
		t.putInt("Height", this.height);
		t.putInt("Depth", this.depth);
		t.putInt("HPos", this.horizontalPos);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		this.width = t.requireInt("Width");
		this.height = t.requireInt("Height");
		this.depth = t.requireInt("Depth");
		this.horizontalPos = t.requireInt("HPos");
	}

	/**
	 * R196 {@code ait.generateStructureChestContents:634-661} 的调用点封装：**先** {@code yc.bY.b(random)}
	 * （table 追加的随机附魔书）**再** {@code 2 + nextInt(5)}，二者作为实参先于方法体内裁剪判断消费；
	 * 随后由世界适配器按裁剪决定是否放置/填箱（含 artifact 前置 {@code nextFloat}）。
	 */
	protected boolean placeTempleChest(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip,
			int x, int y, int z, String baseModeDirection2, java.util.List<MiteStructureChestLoot.Entry> baseTable,
			float[] artifactChances) {
		MiteUnderworldLoot.BookRoll book = MiteUnderworldLoot.rollEnchantedBook(random).book();
		int rolls = 2 + random.nextInt(5);
		int wx = worldX(x, z), wy = worldY(y), wz = worldZ(x, z);
		return world.templeChest(random, wx, wy, wz, chestFacingMetadata(baseModeDirection2), book, baseTable, rolls, artifactChances, clip);
	}

	/** R196 {@code ait.a(dispenser):663-688} 调用点（发射器坐标基 metadata 变换后再放置并填表）。 */
	protected boolean placeTempleDispenser(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip,
			int x, int y, int z, int baseModeMetadata, java.util.List<MiteStructureChestLoot.Entry> table, int count) {
		int wx = worldX(x, z), wy = worldY(y), wz = worldZ(x, z);
		return world.templeDispenser(random, wx, wy, wz, dispenserFacingMetadata(baseModeMetadata), table, count, clip);
	}

	/** canonical {@code ank.getMetadataForDirectionFacing(0, direction.adjustForCoordBaseMode(g))}：箱子 world metadata（2=N,3=S,4=W,5=E）。 */
	protected int chestFacingMetadata(String baseModeDirection2) {
		String adjusted = adjustDirectionForCoordBaseMode(baseModeDirection2);
		return switch (adjusted) {
			case "NORTH" -> 2;
			case "SOUTH" -> 3;
			case "WEST" -> 4;
			case "EAST" -> 5;
			default -> 3;
		};
	}

	/** canonical {@code any.getMetadataForDirectionFacing(baseModeMetadata, direction.adjustForCoordBaseMode(g))}：发射器 world metadata（0=DOWN..5=EAST）。 */
	protected int dispenserFacingMetadata(int baseModeMetadata) {
		String base = switch (baseModeMetadata) {
			case 0 -> "DOWN";
			case 1 -> "UP";
			case 2 -> "NORTH";
			case 3 -> "SOUTH";
			case 4 -> "WEST";
			case 5 -> "EAST";
			default -> "NORTH";
		};
		String adjusted = adjustDirectionForCoordBaseMode(base);
		return switch (adjusted) {
			case "DOWN" -> 0;
			case "UP" -> 1;
			case "NORTH" -> 2;
			case "SOUTH" -> 3;
			case "WEST" -> 4;
			case "EAST" -> 5;
			default -> 2;
		};
	}

	/** canonical {@code EnumDirection.adjustForCoordBaseMode:175-194}（DOWN/UP 及 coordBaseMode 2 保持不变）。 */
	private String adjustDirectionForCoordBaseMode(String d) {
		switch (coordBaseMode) {
			case 0:
				if (d.equals("NORTH") || d.equals("SOUTH")) return d.equals("NORTH") ? "SOUTH" : "NORTH";
				return d;
			case 1:
				return switch (d) {
					case "NORTH" -> "WEST";
					case "SOUTH" -> "EAST";
					case "WEST" -> "NORTH";
					case "EAST" -> "SOUTH";
					default -> d;
				};
			case 3:
				return switch (d) {
					case "NORTH" -> "EAST";
					case "SOUTH" -> "WEST";
					case "WEST" -> "NORTH";
					case "EAST" -> "SOUTH";
					default -> d;
				};
			default:
				return d; // coordBaseMode == 2
		}
	}
}
