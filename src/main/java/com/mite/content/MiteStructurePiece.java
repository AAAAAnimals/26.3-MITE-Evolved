package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：结构组件基类（canonical {@code ait}，**准备相关子集**）。
 *
 * <p>保留：`boundingBox`({@code f})、`coordBaseMode`({@code g})、`depth`({@code h})、id/BB/O/GD 的
 * {@link #serialize()}/{@link #read} 往返、子类字段钩子 `writeFields`/`readFields`、`layout` 默认空、
 * `findIntersecting`、`center()`。
 *
 * <p>**不含方块放置**：canonical `ait.a(abw,Random,agf)` 及所有 `placeBlock*`/`generateStructureChestContents`
 * 属 population 放置段（本批不做，见授权 §6）。坐标变换 `a/b/c(int,int)` 亦仅放置使用，未收录。
 */
public abstract class MiteStructurePiece {
	protected MiteStructureBoundingBox boundingBox;
	protected int coordBaseMode = -1;
	protected int depth;

	public MiteStructurePiece() {
	}

	protected MiteStructurePiece(int depth) {
		this.depth = depth;
		this.coordBaseMode = -1;
	}

	/** canonical {@code ait.b():17-25}。 */
	public MiteStructureTag serialize() {
		MiteStructureTag t = new MiteStructureTag();
		t.putString("id", MiteStructureRegistry.idForPiece(this));
		t.putIntArray("BB", this.boundingBox.toIntArray());
		t.putInt("O", this.coordBaseMode);
		t.putInt("GD", this.depth);
		this.writeFields(t);
		return t;
	}

	/** canonical {@code ait.a(abw,by):29-37}（字段存在时类型严格，缺失字段沿NBT getter默认值）。 */
	public void read(MiteStructureTag t) {
		if (t.contains("BB")) this.boundingBox = new MiteStructureBoundingBox(t.requireIntArray("BB"));
		this.coordBaseMode = t.requireInt("O");
		this.depth = t.requireInt("GD");
		this.readFields(t);
	}

	protected abstract void writeFields(MiteStructureTag t);

	protected abstract void readFields(MiteStructureTag t);

	/** canonical {@code ait.a(ait,List,Random):41-42}（默认无扩张）。 */
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> pieces, Random random) {
	}

	public MiteStructureBoundingBox boundingBox() {
		return this.boundingBox;
	}

	public int depth() {
		return this.depth;
	}

	/** canonical {@code ait.a(List,agf):54-62}。 */
	public static MiteStructurePiece findIntersecting(List<MiteStructurePiece> pieces, MiteStructureBoundingBox bb) {
		for (MiteStructurePiece p : pieces) {
			if (p.boundingBox() != null && p.boundingBox().intersects(bb)) {
				return p;
			}
		}
		return null;
	}

	/** canonical {@code ait.a():64-66}。 */
	public MiteStructureCoord center() {
		return new MiteStructureCoord(this.boundingBox.centerX(), this.boundingBox.centerY(), this.boundingBox.centerZ());
	}

	/** ait.a(abw,Random,agf)。未实现的组件明确失败，避免假成功或删除存档组件。 */
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		throw new UnsupportedOperationException("R196 placement not yet ported: " + getClass().getSimpleName());
	}

	protected int worldX(int x, int z) {
		return switch (coordBaseMode) {
			case 0, 2 -> boundingBox.minX + x;
			case 1 -> boundingBox.maxX - z;
			case 3 -> boundingBox.minX + z;
			default -> x;
		};
	}
	protected int worldY(int y) { return coordBaseMode == -1 ? y : y + boundingBox.minY; }
	protected int worldZ(int x, int z) {
		return switch (coordBaseMode) {
			case 0 -> boundingBox.minZ + z;
			case 1, 3 -> boundingBox.minZ + x;
			case 2 -> boundingBox.maxZ - z;
			default -> z;
		};
	}
	protected int blockAt(MiteStructurePlacementWorld world, int x, int y, int z, MiteStructureBoundingBox clip) {
		int wx = worldX(x, z), wy = worldY(y), wz = worldZ(x, z);
		return clip.contains(wx, wy, wz) ? world.block(wx, wy, wz) : 0;
	}
	protected void placeBlock(MiteStructurePlacementWorld world, int id, int metadata, int x, int y, int z, MiteStructureBoundingBox clip) {
		int wx = worldX(x, z), wy = worldY(y), wz = worldZ(x, z);
		if (clip.contains(wx, wy, wz)) world.set(wx, wy, wz, id, metadata, 2);
	}
	/** R196 ait absolute-coordinate overload used by agk/agj; no coord-base transform. */
	protected void placeAbsolute(MiteStructurePlacementWorld world, int id, int metadata, int x, int y, int z, MiteStructureBoundingBox clip) {
		if (clip.contains(x, y, z)) world.set(x, y, z, id, metadata, 2);
	}
	protected int blockAtAbsolute(MiteStructurePlacementWorld world, int x, int y, int z, MiteStructureBoundingBox clip) {
		return clip.contains(x, y, z) ? world.block(x, y, z) : 0;
	}
	protected void fillAbsolute(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1, int y1, int z1, int x2, int y2, int z2, int edge, int inside, boolean existingOnly) {
		for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (!existingOnly || blockAtAbsolute(world, x, y, z, clip) != 0) {
				int id = y != y1 && y != y2 && x != x1 && x != x2 && z != z1 && z != z2 ? inside : edge;
				placeAbsolute(world, id, 0, x, y, z, clip);
			}
		}
	}
	protected void domeAbsolute(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1, int y1, int z1, int x2, int y2, int z2, int id, boolean existingOnly) {
		float sx = x2 - x1 + 1, sy = y2 - y1 + 1, sz = z2 - z1 + 1;
		float cx = x1 + sx / 2.0F, cz = z1 + sz / 2.0F;
		for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			float nx = (x - cx) / (sx * 0.5F), ny = (y - y1) / sy, nz = (z - cz) / (sz * 0.5F);
			if ((!existingOnly || blockAtAbsolute(world, x, y, z, clip) != 0) && nx * nx + ny * ny + nz * nz <= 1.05F)
				placeAbsolute(world, id, 0, x, y, z, clip);
		}
	}
	/** R196 ait.c:325-365, stair branch; no random consumption. */
	protected int stairMetadata(int metadata) {
		return switch (coordBaseMode) {
			case 0 -> metadata == 2 ? 3 : metadata == 3 ? 2 : metadata;
			case 1 -> switch (metadata) { case 0 -> 2; case 1 -> 3; case 2 -> 0; case 3 -> 1; default -> metadata; };
			case 3 -> switch (metadata) { case 0 -> 2; case 1 -> 3; case 2 -> 1; case 3 -> 0; default -> metadata; };
			default -> metadata;
		};
	}
	/** R196 ait.c:164-205, ladder-specific metadata rotation; distinct from stairs. */
	protected int ladderMetadata(int metadata) {
		return switch (coordBaseMode) {
			case 0 -> metadata == 2 ? 3 : metadata == 3 ? 2 : metadata;
			case 1 -> switch (metadata) { case 2 -> 4; case 3 -> 5; case 4 -> 2; case 5 -> 3; default -> metadata; };
			case 3 -> switch (metadata) { case 2 -> 5; case 3 -> 4; case 4 -> 2; case 5 -> 3; default -> metadata; };
			default -> metadata;
		};
	}
	/** R196 ait.c door metadata branch; lower-half placement retains facing bits. */
	protected int doorMetadata(int metadata) {
		return switch (coordBaseMode) {
			// canonical ait.c:366-373：g==0 时 0<->2 互换（1/3 原样）。
			case 0 -> metadata == 0 ? 2 : metadata == 2 ? 0 : metadata;
			case 1 -> (metadata + 1) & 3;
			case 3 -> (metadata + 3) & 3;
			default -> metadata;
		};
	}
	/** R196 r.f = {2,3,0,1}; horizontal facing used by tripwire/redstone/vine/repeater/piston/dispenser. */
	private static final int[] R_F = {2, 3, 0, 1};
	/** R196 s.a = {1,0,3,2,5,4}; used by the lever (apb) branch of ait.c. */
	private static final int[] S_A = {1, 0, 3, 2, 5, 4};

	/**
	 * canonical {@code ait.c(int,int):153-348}：按方块 id 与 coordBaseMode 变换 metadata。
	 *
	 * <p>覆盖 rail(66)、wood/iron door(64/71)、stairs(aM 67/ay 53/bH 114/bC 109/bV 128)、ladder(65)、
	 * button(77)、lever(69，s.a 分支)、tripwire hook(131)/redstone wire(55)/repeater(93)/vine(106)/piston(29/33)/
	 * dispenser(23)（r.f 分支）。{@code aqz.ae/aa/U} 均为 {@code anw}（{@code ast}/{@code any}），故与原码一致地
	 * 落入 r.f 分支而非 s.a 分支；仅 lever({@code apb extends BlockMounted}) 不在 {@code anw} 上，走 s.a 分支。
	 */
	protected int adjustedMetadata(int blockId, int metadata) {
		if (blockId == 66) {
			if (coordBaseMode == 1 || coordBaseMode == 3) return metadata == 1 ? 0 : 1;
			return metadata;
		}
		if (blockId == 64 || blockId == 71) {
			return doorMetadata(metadata);
		}
		if (blockId == 67 || blockId == 53 || blockId == 114 || blockId == 109 || blockId == 128) {
			return stairMetadata(metadata);
		}
		if (blockId == 65) {
			return ladderMetadata(metadata);
		}
		if (blockId == 77) {
			if (coordBaseMode == 0) {
				if (metadata == 3) return 4;
				if (metadata == 4) return 3;
			} else if (coordBaseMode == 1) {
				if (metadata == 3) return 1;
				if (metadata == 4) return 2;
				if (metadata == 2) return 3;
				if (metadata == 1) return 4;
			} else if (coordBaseMode == 3) {
				if (metadata == 3) return 2;
				if (metadata == 4) return 1;
				if (metadata == 2) return 3;
				if (metadata == 1) return 4;
			}
			return metadata;
		}
		if (blockId == 69) {
			if (coordBaseMode == 0) {
				if (metadata == 2 || metadata == 3) return S_A[metadata];
			} else if (coordBaseMode == 1) {
				if (metadata == 2) return 4;
				if (metadata == 3) return 5;
				if (metadata == 4) return 2;
				if (metadata == 5) return 3;
			} else if (coordBaseMode == 3) {
				if (metadata == 2) return 5;
				if (metadata == 3) return 4;
				if (metadata == 4) return 2;
				if (metadata == 5) return 3;
			}
			return metadata;
		}
		// ait:248: only tripwire hook (bY) or the anw family reaches r.f.
		boolean directionalFamily = switch (blockId) {
			case 23, 26, 29, 33, 34, 36, 54, 61, 62, 86, 91, 93, 94, 107, 130, 131,
					146, 149, 150, 158, 218, 219, 220, 221, 222, 223, 224, 225,
					239, 240, 241, 242, 243, 244, 250, 251, 255 -> true;
			default -> false;
		};
		if (!directionalFamily) return metadata;
		if (coordBaseMode == 0) {
			if (metadata == 0 || metadata == 2) return R_F[metadata];
		} else if (coordBaseMode == 1) {
			if (metadata == 2) return 1;
			if (metadata == 0) return 3;
			if (metadata == 1) return 2;
			if (metadata == 3) return 0;
		} else if (coordBaseMode == 3) {
			if (metadata == 2) return 3;
			if (metadata == 0) return 1;
			if (metadata == 1) return 2;
			if (metadata == 3) return 0;
		}
		return metadata;
	}
	/** R196 ait.b:614-631: initial clip check only; replace air, liquid and lily pads down to Y=2. */
	protected void fillDown(MiteStructurePlacementWorld world, int id, int metadata, int x, int y, int z, MiteStructureBoundingBox clip) {
		int wx = worldX(x, z), wy = worldY(y), wz = worldZ(x, z);
		if (!clip.contains(wx, wy, wz)) return;
		while (wy > 1) {
			int block = world.block(wx, wy, wz);
			if (block != 0 && !world.liquid(wx, wy, wz) && block != 111) break;
			world.set(wx, wy, wz, id, metadata, 2);
			wy--;
		}
	}
	/** ait.a(world,clip):68-118，按底顶/前后/左右原顺序扫描液体。 */
	protected boolean touchesLiquid(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip) {
		int x1 = Math.max(boundingBox.minX - 1, clip.minX), y1 = Math.max(boundingBox.minY - 1, clip.minY);
		int z1 = Math.max(boundingBox.minZ - 1, clip.minZ), x2 = Math.min(boundingBox.maxX + 1, clip.maxX);
		int y2 = Math.min(boundingBox.maxY + 1, clip.maxY), z2 = Math.min(boundingBox.maxZ + 1, clip.maxZ);
		for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (world.liquid(x, y1, z) || world.liquid(x, y2, z)) return true;
		}
		for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) {
			if (world.liquid(x, y, z1) || world.liquid(x, y, z2)) return true;
		}
		for (int z = z1; z <= z2; z++) for (int y = y1; y <= y2; y++) {
			if (world.liquid(x1, y, z) || world.liquid(x2, y, z)) return true;
		}
		return false;
	}
	/** ait矩形填充，无metadata的原重载。 */
	protected void fill(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1, int y1, int z1, int x2, int y2, int z2, int edge, int inside, boolean existingOnly) {
		for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (!existingOnly || blockAt(world, x, y, z, clip) != 0) {
				int id = y != y1 && y != y2 && x != x1 && x != x2 && z != z1 && z != z2 ? inside : edge;
				placeBlock(world, id, 0, x, y, z, clip);
			}
		}
	}
	/** canonical {@code ait.a(world,bb,x1,y1,z1,x2,y2,z2,edgeId,edgeMeta,insideId,insideMeta,existingOnly):421-434}. */
	protected void fillMetadata(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1, int y1, int z1, int x2, int y2, int z2,
			int edgeId, int edgeMeta, int insideId, int insideMeta, boolean existingOnly) {
		for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (existingOnly && blockAt(world, x, y, z, clip) == 0) continue;
			if (y != y1 && y != y2 && x != x1 && x != x2 && z != z1 && z != z2) {
				placeBlock(world, insideId, insideMeta, x, y, z, clip);
			} else {
				placeBlock(world, edgeId, edgeMeta, x, y, z, clip);
			}
		}
	}
	/** ait:576-600，float及1.05F边界保留。 */
	protected void dome(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1, int y1, int z1, int x2, int y2, int z2, int id, boolean existingOnly) {
		float sx = x2 - x1 + 1, sy = y2 - y1 + 1, sz = z2 - z1 + 1;
		float cx = x1 + sx / 2.0F, cz = z1 + sz / 2.0F;
		for (int y = y1; y <= y2; y++) {
			float ny = (y - y1) / sy;
			for (int x = x1; x <= x2; x++) {
				float nx = (x - cx) / (sx * 0.5F);
				for (int z = z1; z <= z2; z++) {
					float nz = (z - cz) / (sz * 0.5F);
					if ((!existingOnly || blockAt(world, x, y, z, clip) != 0) && nx * nx + ny * ny + nz * nz <= 1.05F)
						placeBlock(world, id, 0, x, y, z, clip);
				}
			}
		}
	}

	/** canonical {@code ait.a(world,bb):68-118}: the shell contains a liquid-material block. */
	protected boolean containsLiquid(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip) {
		int x1 = Math.max(this.boundingBox.minX - 1, clip.minX), y1 = Math.max(this.boundingBox.minY - 1, clip.minY);
		int z1 = Math.max(this.boundingBox.minZ - 1, clip.minZ), x2 = Math.min(this.boundingBox.maxX + 1, clip.maxX);
		int y2 = Math.min(this.boundingBox.maxY + 1, clip.maxY), z2 = Math.min(this.boundingBox.maxZ + 1, clip.maxZ);
		for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (world.liquid(x, y1, z) || world.liquid(x, y2, z)) return true;
		}
		for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) {
			if (world.liquid(x, y, z1) || world.liquid(x, y, z2)) return true;
		}
		for (int z = z1; z <= z2; z++) for (int y = y1; y <= y2; y++) {
			if (world.liquid(x1, y, z) || world.liquid(x2, y, z)) return true;
		}
		return false;
	}

	/** canonical {@code ait.a(world,bb,random,chance,x1,y1,z1,x2,y2,z2,edge,inside,existingOnly):448-461}. */
	protected void fillChance(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip, Random random, float chance,
			int x1, int y1, int z1, int x2, int y2, int z2, int edge, int inside, boolean existingOnly) {
		for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (random.nextFloat() > chance || (existingOnly && blockAt(world, x, y, z, clip) == 0)) continue;
			if (y != y1 && y != y2 && x != x1 && x != x2 && z != z1 && z != z2) placeBlock(world, inside, 0, x, y, z, clip);
			else placeBlock(world, edge, 0, x, y, z, clip);
		}
	}

	/** canonical {@code ait.placeBlockRelativeWithDefaultMetadata:359-374}. */
	protected boolean placeRelativeDefault(MiteStructurePlacementWorld world, int id, int dx, int dy, int dz, MiteStructureBoundingBox clip) {
		int wx = worldX(dx, dz), wy = worldY(dy), wz = worldZ(dx, dz);
		if (!clip.contains(wx, wy, wz)) return false;
		world.set(wx, wy, wz, id, 0, 2);
		return true;
	}

	/** canonical {@code ait.placeBlockWithChanceAndDefaultMetadata:469-483}. */
	protected boolean placeWithChance(MiteStructurePlacementWorld world, Random random, float chance,
			int dx, int dy, int dz, int id, MiteStructureBoundingBox clip) {
		return random.nextFloat() < chance && placeRelativeDefault(world, id, dx, dy, dz, clip);
	}

	/** canonical {@code ait.a(world,bb,x1,y1,z1,x2,y2,z2,existingOnly,random,material):436-446}. */
	protected void fillMaterial(MiteStructurePlacementWorld world, MiteStructureBoundingBox clip,
			int x1, int y1, int z1, int x2, int y2, int z2, boolean existingOnly, Random random, MiteStructureBlockSelector material) {
		for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if (existingOnly && blockAt(world, x, y, z, clip) == 0) continue;
			material.select(random, x, y, z, y == y1 || y == y2 || x == x1 || x == x2 || z == z1 || z == z2);
			placeBlock(world, material.block(), material.metadata(), x, y, z, clip);
		}
	}

	/** canonical {@code ait.placeBlockRelativeWithAdjustedMetadata:376-387}. */
	protected void placeRelativeAdjusted(MiteStructurePlacementWorld world, int id, int dx, int dy, int dz, int metadataInBaseMode2, MiteStructureBoundingBox clip) {
		int wx = worldX(dx, dz), wy = worldY(dy), wz = worldZ(dx, dz);
		if (!clip.contains(wx, wy, wz)) return;
		if (id == 0) {
			world.set(wx, wy, wz, 0, 0, 2);
			return;
		}
		// ait.placeBlockRelativeWithAdjustedMetadata -> abw:1077-1092 uses the block's
		// facing conversion, not ait.c. For the small-house torch (ajf:105), that is
		// arg:33-69 -> BlockMounted:98-100 -> EnumDirection:175-194 (A01-019).
		int adjusted = id == 50 ? adjustedTorchMetadata(metadataInBaseMode2) : adjustedMetadata(id, metadataInBaseMode2);
		world.set(wx, wy, wz, id, adjusted, 2);
	}

	/** R196 arg:33-69 / EnumDirection:175-194; upright torches retain metadata 5. */
	private int adjustedTorchMetadata(int metadata) {
		return switch (coordBaseMode) {
			case 0 -> switch (metadata) { case 3 -> 4; case 4 -> 3; default -> metadata; };
			case 1 -> switch (metadata) { case 1 -> 3; case 2 -> 4; case 3 -> 1; case 4 -> 2; default -> metadata; };
			case 3 -> switch (metadata) { case 1 -> 3; case 2 -> 4; case 3 -> 2; case 4 -> 1; default -> metadata; };
			default -> metadata;
		};
	}

	/**
	 * 结构组件 {@code placeBlockRelativeWithAdjustedMetadata} 使用的既有坐标基变换（原始子集：rail/door/stair/ladder）。
	 * torch/button/lever/dispenser 等仍为明确近似，未逐项等价（见 CONTINUATION-GATE 登记）。
	 */
	protected int coordBaseMetadata(int blockId, int metadata) {
		return switch (blockId) {
			// canonical ait:153-161：铁路只在 coordBaseMode 1/3 且 meta==1 时改 0，其余一律改 1（0/1 互换，2/3 归 1）。
			case 66 -> (coordBaseMode == 1 || coordBaseMode == 3) ? (metadata == 1 ? 0 : 1) : metadata; // aqz.aL rail
			case 64, 71 -> doorMetadata(metadata);   // aqz.aJ/aQ doors
			case 67, 53, 109 -> stairMetadata(metadata); // aqz.aM/ay/bC stairs
			case 65 -> ladderMetadata(metadata);     // aqz.aK ladder
			default -> metadata;
		};
	}

	/** canonical {@code ait.b(world,x,y,z,bb):505-515}: clear blocks upward while not air. */
	protected void clearUpward(MiteStructurePlacementWorld world, int dx, int dy, int dz, MiteStructureBoundingBox clip) {
		int wx = worldX(dx, dz), wy = worldY(dy), wz = worldZ(dx, dz);
		if (!clip.contains(wx, wy, wz)) return;
		while (wy < 255 && world.block(wx, wy, wz) != 0) {
			world.set(wx, wy, wz, 0, 0, 2);
			wy++;
		}
	}

	/**
	 * A01-006（追加方法，不改既有行）：canonical 走廊火把助手路径
	 * {@code placeBlockWithChanceAndDefaultMetadata}（ait.java:554-573）→
	 * {@code placeBlockRelativeWithDefaultMetadata}（ait.java:396-407，走
	 * {@code world.setBlockWithDefaultMetadata}）→ {@code abw.setBlockWithDefaultMetadata}（abw.java:1054-1074，
	 * 取 {@code block.getDefaultMetadata}）→ {@code BlockMounted.getDefaultMetadata}（BlockMounted.java:69-85，
	 * 支撑方向序 DOWN,WEST,EAST,NORTH,SOUTH,UP 逐一试默认 metadata）。
	 * 相对坐标已按 {@code worldX/worldY/worldZ} 转世界坐标；id 固定为火把 {@code aqz.av.cF = 50}。
	 */
	protected boolean placeRelativeTorchWithDefaultMetadata(MiteStructurePlacementWorld world,
			int dx, int dy, int dz, MiteStructureBoundingBox clip) {
		int wx = worldX(dx, dz), wy = worldY(dy), wz = worldZ(dx, dz);
		if (!clip.contains(wx, wy, wz)) return false;
		world.torchWithDefaultMetadata(wx, wy, wz);
		return true;
	}
}
