package com.mite.content;

import java.util.Random;

/**
 * S1-066 结构准备：Temple start（canonical {@code ahi}，忠实移植）。
 *
 * <p>canonical {@code ahi:7-31}：按列群系分派组件——{@code acq.w/acq.x}(Jungle=21/JungleHills=22)→丛林神庙(ahm)，
 * {@code acq.h}(Swampland=6)→沼泽小屋(ahp)，否则→沙漠/丛林金字塔(ahl)；ahm/ahl 受出生点距离门
 * {@code distance_from_world_spawn >= 2000.0}（{@code ahi:17/25}），ahp 无门。最后 {@code c()} 重算 BB。
 *
 * <p>**未移植**：canonical {@code MITEConstant.forced_biome_for_scattered_feature_testing}（强制测试字段，
 * test-only 覆盖；语义=测试用强制群系，非玩法，未启用，交 Astra 记录）。
 */
public final class MiteTempleStart extends MiteStructureStart {
	public MiteTempleStart() {
	}

	public MiteTempleStart(MiteStructureWorld world, Random rand, int cx, int cz) {
		super(cx, cz);
		int biome = world.biomeIdAt(cx * 16 + 8, cz * 16 + 8);
		double distanceFromWorldSpawn = world.distanceFromWorldSpawn(cx * 16, cz * 16);
		if (biome == 21 || biome == 22) { // acq.w / acq.x
			MiteJungleTemplePiece piece = new MiteJungleTemplePiece(rand, cx * 16, cz * 16);
			if (distanceFromWorldSpawn >= 2000.0) {
				this.children.add(piece);
			}
		} else if (biome == 6) { // acq.h
			this.children.add(new MiteWitchHutPiece(rand, cx * 16, cz * 16));
		} else { // ahl
			MiteDesertTemplePiece piece = new MiteDesertTemplePiece(rand, cx * 16, cz * 16);
			if (distanceFromWorldSpawn >= 2000.0) {
				this.children.add(piece);
			}
		}
		this.recomputeBoundingBox();
	}
}
