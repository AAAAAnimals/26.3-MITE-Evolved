package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：Stronghold 右转件（canonical {@code aie}，SHRT；覆写与 ahz 相反的连接侧）。
 *
 * <p>原版字节码：`aie` 仅有 no-arg 构造、无静态工厂，`ahs.a(aie.class,…)` 解析到继承的 `ahz.a` → 生成 {@link MiteStrongholdLeftTurn}。
 * 本类仅为 "SHRT" 反序列化保留其原类型与右转 layout；生成期不可达（由工厂 SHRT 分支返回 LeftTurn）。
 */
public final class MiteStrongholdRightTurn extends MiteStrongholdLeftTurn {
	public MiteStrongholdRightTurn() {
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteStrongholdStartPiece s = (MiteStrongholdStartPiece) start;
		if (this.coordBaseMode != 2 && this.coordBaseMode != 3) {
			this.connectB(s, list, rand, 1, 1);
		} else {
			this.connectC(s, list, rand, 1, 1);
		}
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aie.a:15-28 (openings swapped relative to ahz)
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 4, 4, 4, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 1, 1, 0);
		if (this.coordBaseMode != 2 && this.coordBaseMode != 3) {
			fill(world, clip, 0, 1, 1, 0, 3, 3, 0, 0, false);
		} else {
			fill(world, clip, 4, 1, 1, 4, 3, 3, 0, 0, false);
		}
		return true;
	}
}
