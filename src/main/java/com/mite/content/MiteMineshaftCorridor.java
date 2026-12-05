package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：矿井直道组件（canonical {@code agi}，布局 STR-PREP-01 修正为 agh/agi 原式；不含放置）。 */
public final class MiteMineshaftCorridor extends MiteStructurePiece {
	private boolean hasRails;
	private boolean spiderCorridor;
	private boolean hasPlacedSpider;
	private int numSections;

	/** agi.a:165-254。宝箱/刷怪笼/火把契约未接入时明确失败，不能跳过随机消费。 */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (touchesLiquid(world, clip)) return false;
		int end = numSections * 5 - 1;
		fill(world, clip, 0, 0, 0, 2, 1, end, 0, 0, false);
		chanceFill(world, clip, random, 0.8F, 2, 2, end, 0);
		if (spiderCorridor) chanceFill(world, clip, random, 0.6F, 0, 1, end, 30);
		for (int section = 0; section < numSections; section++) {
			int z = 2 + section * 5;
			fill(world, clip, 0, 0, z, 0, 1, z, 85, 0, false);
			fill(world, clip, 2, 0, z, 2, 1, z, 85, 0, false);
			if (random.nextInt(4) == 0) {
				fill(world, clip, 0, 2, z, 0, 2, z, 5, 0, false);
				fill(world, clip, 2, 2, z, 2, 2, z, 5, 0, false);
			} else fill(world, clip, 0, 2, z, 2, 2, z, 5, 0, false);
			chanceBlock(world, clip, random, 0.1F, 0, 2, z - 1, 30, 0);
			chanceBlock(world, clip, random, 0.1F, 2, 2, z - 1, 30, 0);
			chanceBlock(world, clip, random, 0.1F, 0, 2, z + 1, 30, 0);
			chanceBlock(world, clip, random, 0.1F, 2, 2, z + 1, 30, 0);
			chanceBlock(world, clip, random, 0.05F, 0, 2, z - 2, 30, 0);
			chanceBlock(world, clip, random, 0.05F, 2, 2, z - 2, 30, 0);
			chanceBlock(world, clip, random, 0.05F, 0, 2, z + 2, 30, 0);
			chanceBlock(world, clip, random, 0.05F, 2, 2, z + 2, 30, 0);
			if (world.dayOfWorld() >= 10) {
				torch(world, clip, random, z - 1);
				torch(world, clip, random, z + 1);
			} else { random.nextFloat(); random.nextFloat(); }
			if (random.nextInt(100) == 0) {
				if (world.mineshaftChest(random, worldX(2, z - 1), worldY(0), worldZ(2, z - 1), coordBaseMode, clip)) {
				// R196 agi.generateStructureChestContents adds the entity in the same call.
					world.spawnChestMinecart();
				}
			}
			if (random.nextInt(100) == 0) {
				if (world.mineshaftChest(random, worldX(0, z + 1), worldY(0), worldZ(0, z + 1), coordBaseMode, clip)) {
					world.spawnChestMinecart();
				}
			}
			if (spiderCorridor && !hasPlacedSpider) {
				int y = worldY(0), localZ = z - 1 + random.nextInt(3), x = worldX(1, localZ), wz = worldZ(1, localZ);
				if (clip.contains(x, y, wz)) {
					hasPlacedSpider = true;
					world.set(x, y, wz, 52, 0, 2);
					world.caveSpiderSpawner(x, y, wz);
				}
			}
		}
		for (int x = 0; x <= 2; x++) for (int z = 0; z <= end; z++) {
			if (blockAt(world, x, -1, z, clip) == 0) placeBlock(world, 5, 0, x, -1, z, clip);
		}
		if (hasRails) for (int z = 0; z <= end; z++) {
			int id = blockAt(world, 1, -1, z, clip);
			if (id > 0 && world.opaqueCube(worldX(1, z), worldY(-1), worldZ(1, z))) {
				chanceBlock(world, clip, random, 0.7F, 1, 0, z, 66, coordBaseMode == 1 || coordBaseMode == 3 ? 1 : 0);
			}
		}
		return true;
	}
	private void chanceFill(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, Random random,
			float chance, int minY, int maxY, int end, int id) {
		for (int y = minY; y <= maxY; y++) for (int x = 0; x <= 2; x++) for (int z = 0; z <= end; z++) {
			if (random.nextFloat() <= chance) placeBlock(world, id, 0, x, y, z, clip);
		}
	}
	private void chanceBlock(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, Random random,
			float chance, int x, int y, int z, int id, int metadata) {
		if (random.nextFloat() < chance) placeBlock(world, id, metadata, x, y, z, clip);
	}
	private void torch(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, Random random, int z) {
		if (random.nextFloat() < 0.05F) {
			int x = worldX(1, z), y = worldY(2), wz = worldZ(1, z);
			if (clip.contains(x, y, wz)) world.torchWithDefaultMetadata(x, y, wz);
		}
	}

	public MiteMineshaftCorridor() {
	}

	public MiteMineshaftCorridor(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.hasRails = rand.nextInt(3) == 0;
		this.spiderCorridor = !this.hasRails && rand.nextInt(23) == 0;
		if (this.coordBaseMode != 2 && this.coordBaseMode != 0) {
			this.numSections = bb.sizeX() / 5;
		} else {
			this.numSections = bb.sizeZ() / 5;
		}
	}

	/** canonical {@code agi.a(List,Random,x,y,z,dir):42-72}。 */
	public static MiteStructureBoundingBox createBox(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir) {
		MiteStructureBoundingBox bb = new MiteStructureBoundingBox(x, y, z, x, y + 2, z);
		int len;
		for (len = rand.nextInt(3) + 2; len > 0; len--) {
			int d = len * 5;
			switch (dir) {
				case 0:
					bb.maxX = x + 2;
					bb.maxZ = z + (d - 1);
					break;
				case 1:
					bb.minX = x - (d - 1);
					bb.maxZ = z + 2;
					break;
				case 2:
					bb.maxX = x + 2;
					bb.minZ = z - (d - 1);
					break;
				case 3:
					bb.maxX = x + (d - 1);
					bb.maxZ = z + 2;
					break;
				default:
					break;
			}
			if (MiteStructurePiece.findIntersecting(list, bb) == null) {
				break;
			}
		}
		return len > 0 ? bb : null;
	}

	/** canonical {@code agi.a(ait,List,Random):74-137}（每式逐句；无 entrances/无房间四边扩张）。 */
	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		int depth = this.depth();
		int var5 = rand.nextInt(4);
		switch (this.coordBaseMode) {
			case 0:
				if (var5 <= 1) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.maxZ + 1, this.coordBaseMode, depth);
				} else if (var5 == 2) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.maxZ - 3, 1, depth);
				} else {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.maxZ - 3, 3, depth);
				}
				break;
			case 1:
				if (var5 <= 1) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ, this.coordBaseMode, depth);
				} else if (var5 == 2) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ - 1, 2, depth);
				} else {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.maxZ + 1, 0, depth);
				}
				break;
			case 2:
				if (var5 <= 1) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ - 1, this.coordBaseMode, depth);
				} else if (var5 == 2) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ, 1, depth);
				} else {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ, 3, depth);
				}
				break;
			case 3:
				if (var5 <= 1) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ, this.coordBaseMode, depth);
				} else if (var5 == 2) {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX - 3, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.minZ - 1, 2, depth);
				} else {
					MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX - 3, this.boundingBox.minY - 1 + rand.nextInt(3), this.boundingBox.maxZ + 1, 0, depth);
				}
				break;
			default:
				break;
		}
		if (depth < 8) {
			if (this.coordBaseMode != 2 && this.coordBaseMode != 0) {
				for (int var6 = this.boundingBox.minX + 3; var6 + 3 <= this.boundingBox.maxX; var6 += 5) {
					int var7 = rand.nextInt(5);
					if (var7 == 0) {
						MiteMineshaftPieces.create(start, list, rand, var6, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, depth + 1);
					} else if (var7 == 1) {
						MiteMineshaftPieces.create(start, list, rand, var6, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, depth + 1);
					}
				}
			} else {
				for (int var6 = this.boundingBox.minZ + 3; var6 + 3 <= this.boundingBox.maxZ; var6 += 5) {
					int var7 = rand.nextInt(5);
					if (var7 == 0) {
						MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, var6, 1, depth + 1);
					} else if (var7 == 1) {
						MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, var6, 3, depth + 1);
					}
				}
			}
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		t.putBoolean("hr", this.hasRails);
		t.putBoolean("sc", this.spiderCorridor);
		t.putBoolean("hps", this.hasPlacedSpider);
		t.putInt("Num", this.numSections);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		this.hasRails = t.requireBoolean("hr");
		this.spiderCorridor = t.requireBoolean("sc");
		this.hasPlacedSpider = t.requireBoolean("hps");
		this.numSections = t.requireInt("Num");
	}
}
