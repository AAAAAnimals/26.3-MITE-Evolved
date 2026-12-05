package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：Stronghold 工厂（canonical {@code ahs}，忠实移植）。
 *
 * <p>原版 JAR javap 裁决：包级 wrapper {@code a(aii,List,Random,int×5)} 字节码直接 {@code invokestatic c(...)}（即 {@link #spawn}）。
 * {@code a(Class)} 写静态 {@code d}（即 {@link #force}）。{@code ahz/aht/ahu} 权重与 {@code ahs.c/d} 逐式保留。
 * 静态可变选择表适配为每次 start 独占的 {@link MiteStrongholdSelection}（不跨世界共享）。
 *
 * <p>映射：SHS=Straight(aij) / SHPH=Prison(aid) / SHLT=LeftTurn(ahz) / SHRT=RightTurn(aie) /
 * SHRC=RoomCrossing(aif) / SHSSD=StairsDown2(aik) / SHSD=StairsDown(aih) / SH5C=FiveCrossing(ahy) /
 * SHCC=ChestCorridor(ahw) / SHLi=Library(aia) / SHPR=PortalRoom(aic)。
 */
public final class MiteStrongholdPieces {
	public static final String[] TEMPLATE_KIND = { "SHS", "SHPH", "SHLT", "SHRT", "SHRC", "SHSSD", "SHSD", "SH5C", "SHCC", "SHLi", "SHPR" };
	public static final int[] TEMPLATE_WEIGHT = { 40, 5, 20, 20, 10, 5, 5, 5, 5, 10, 20 };
	public static final int[] TEMPLATE_MAX = { 0, 5, 0, 0, 6, 5, 5, 4, 4, 2, 1 };
	public static final int[] TEMPLATE_MIN_DEPTH = { -1, -1, -1, -1, -1, -1, -1, -1, -1, 4, 5 };

	private MiteStrongholdPieces() {
	}

	/** canonical {@code ahs.a():24-38}（内部 id 注册）。 */
	public static void register() {
		MiteStructureRegistry.registerPiece("SHCC", MiteStrongholdChestCorridor.class, MiteStrongholdChestCorridor::new);
		MiteStructureRegistry.registerPiece("SHFC", MiteStrongholdFillerCorridor.class, MiteStrongholdFillerCorridor::new);
		MiteStructureRegistry.registerPiece("SH5C", MiteStrongholdFiveCrossing.class, MiteStrongholdFiveCrossing::new);
		MiteStructureRegistry.registerPiece("SHLT", MiteStrongholdLeftTurn.class, MiteStrongholdLeftTurn::new);
		MiteStructureRegistry.registerPiece("SHLi", MiteStrongholdLibrary.class, MiteStrongholdLibrary::new);
		MiteStructureRegistry.registerPiece("SHPR", MiteStrongholdPortalRoom.class, MiteStrongholdPortalRoom::new);
		MiteStructureRegistry.registerPiece("SHPH", MiteStrongholdPrison.class, MiteStrongholdPrison::new);
		MiteStructureRegistry.registerPiece("SHRT", MiteStrongholdRightTurn.class, MiteStrongholdRightTurn::new);
		MiteStructureRegistry.registerPiece("SHRC", MiteStrongholdRoomCrossing.class, MiteStrongholdRoomCrossing::new);
		MiteStructureRegistry.registerPiece("SHSD", MiteStrongholdStairsDown.class, MiteStrongholdStairsDown::new);
		MiteStructureRegistry.registerPiece("SHStart", MiteStrongholdStartPiece.class, MiteStrongholdStartPiece::new);
		MiteStructureRegistry.registerPiece("SHS", MiteStrongholdStraight.class, MiteStrongholdStraight::new);
		MiteStructureRegistry.registerPiece("SHSSD", MiteStrongholdStairsDown2.class, MiteStrongholdStairsDown2::new);
	}

	/** canonical {@code ahs.a(Class):66-93}（按类型生成）。SHRT 走继承 ahz 静态 → 生成 LeftTurn（按字节码忠实）。 */
	private static MiteStrongholdPiece createByKind(MiteStrongholdStartPiece start, List<MiteStructurePiece> list, Random rand, String kind, int x, int y, int z, int dir, int depth) {
		switch (kind) {
			case "SHS":
				return MiteStrongholdStraight.create(list, rand, x, y, z, dir, depth);
			case "SHPH":
				return MiteStrongholdPrison.create(list, rand, x, y, z, dir, depth);
			case "SHLT":
				return MiteStrongholdLeftTurn.create(list, rand, x, y, z, dir, depth);
			case "SHRT":
				return MiteStrongholdLeftTurn.create(list, rand, x, y, z, dir, depth); // aie.a 继承 ahz.a → new ahz
			case "SHRC":
				return MiteStrongholdRoomCrossing.create(list, rand, x, y, z, dir, depth);
			case "SHSSD":
				return MiteStrongholdStairsDown2.create(list, rand, x, y, z, dir, depth);
			case "SHSD":
				return MiteStrongholdStairsDown.create(list, rand, x, y, z, dir, depth);
			case "SH5C":
				return MiteStrongholdFiveCrossing.create(list, rand, x, y, z, dir, depth);
			case "SHCC":
				return MiteStrongholdChestCorridor.create(list, rand, x, y, z, dir, depth);
			case "SHLi":
				return MiteStrongholdLibrary.create(list, rand, x, y, z, dir, depth);
			case "SHPR":
				return MiteStrongholdPortalRoom.create(list, rand, x, y, z, dir, depth);
			default:
				return null;
		}
	}

	/** canonical {@code ahs.d():51-64}：返回总权重，或 -1（无剩余非无限条目）。 */
	private static int weightSum(MiteStrongholdSelection sel) {
		boolean any = false;
		int total = 0;
		for (MiteStrongholdWeight w : sel.weights) {
			if (w.maxCount > 0 && w.count < w.maxCount) {
				any = true;
			}
			total += w.weight;
		}
		return any ? total : -1;
	}

	/** canonical {@code ahs.b(aii,List,Random,int×5):95-137}。 */
	private static MiteStrongholdPiece createWeighted(MiteStrongholdStartPiece start, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStrongholdSelection sel = start.selection;
		int total = weightSum(sel);
		if (total <= 0) {
			return null;
		}
		if (sel.forcedKind != null) {
			MiteStrongholdPiece forced = createByKind(start, list, rand, sel.forcedKind, x, y, z, dir, depth);
			sel.forcedKind = null;
			if (forced != null) {
				return forced;
			}
		}
		int n = 0;
		while (n < 5) {
			n++;
			int r = rand.nextInt(total);
			for (MiteStrongholdWeight w : sel.weights) {
				r -= w.weight;
				if (r < 0) {
					if (!w.canPlaceAt(depth) || w == start.lastEntry) {
						break;
					}
					MiteStrongholdPiece p = createByKind(start, list, rand, w.kind, x, y, z, dir, depth);
					if (p != null) {
						w.count++;
						start.lastEntry = w;
						if (!w.hasRemaining()) {
							sel.weights.remove(w);
						}
						return p;
					}
				}
			}
		}
		MiteStructureBoundingBox bb = MiteStrongholdFillerCorridor.createBox(list, rand, x, y, z, dir);
		return bb != null && bb.minY > 1 ? new MiteStrongholdFillerCorridor(depth, rand, bb, dir) : null;
	}

	/** canonical wrapper {@code ahs.a(aii,...)}（→ {@code c}）：depth>50 门 + ±112 界，成功后加入 list 与 start.pending。 */
	public static MiteStructurePiece spawn(MiteStrongholdStartPiece start, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		if (depth > 50) {
			return null;
		}
		if (Math.abs(x - start.boundingBox().minX) <= 112 && Math.abs(z - start.boundingBox().minZ) <= 112) {
			MiteStrongholdPiece p = createWeighted(start, list, rand, x, y, z, dir, depth + 1);
			if (p != null) {
				list.add(p);
				start.pending.add(p);
			}
			return p;
		}
		return null;
	}

	/** canonical {@code ahs.a(Class)}（写静态 forced）：设置本尝试上下文的下一个强制类别。 */
	public static void force(MiteStrongholdStartPiece start, String kind) {
		start.selection.forcedKind = kind;
	}
}
