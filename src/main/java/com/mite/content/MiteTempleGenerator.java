package com.mite.content;

/**
 * S1-066 结构准备：Temple 生成器（canonical {@code ahh} + {@code ain} 准备实例）。
 *
 * <p>{@link #canSpawn} = canonical {@code ahh.a(int,int)}（{@link MiteStructureCandidateRules#temple}）；
 * {@link #createStart} = canonical {@code ahh.b(int,int)} → {@code new ahi(this.c, this.b, cx, cz)}。
 */
public final class MiteTempleGenerator extends MiteStructureGenerator {
	private final MiteStructureCandidateRules.RegionOffsets offsets = new MiteStructureCandidateRules.RegionOffsets();

	@Override
	public String name() {
		return "Temple";
	}

	@Override
	protected boolean canSpawn(MiteStructureWorld world, int cx, int cz) {
		return MiteStructureCandidateRules.temple(world, cx, cz, offsets);
	}

	@Override
	protected MiteStructureStart createStart(MiteStructureWorld world, int cx, int cz) {
		return new MiteTempleStart(world, this.random, cx, cz);
	}

	/**
	 * canonical {@code ahh.a(int,int,int):69-77}（经 {@code ain.c(x,y,z):58-70}）：该点是否落在
	 * **首个子件为沼泽小屋 {@code ahp}** 的已准备 temple start 的某个子件包围盒内。
	 *
	 * <p>忠实要点：只有沼泽小屋抑制刷怪——{@code ahh.a} 取 {@code start.b().getFirst()} 判
	 * {@code instanceof ahp}；沙漠/丛林金字塔（{@code ahl}/{@code ahm}）即使命中也不抑制
	 * （{@code aet:559} 落回群系原表）。判定顺序同 {@code ain.c}：先 {@code start.d()}（有效）、
	 * 再 start 2D 包围盒含 (x,z)、再逐子件 3D 包围盒含点。
	 *
	 * <p>store 未建立（本世界尚未准备结构）时返回 false，等价 canonical 无 start 命中。
	 */
	public boolean suppressesMonsterSpawnsAt(int x, int y, int z) {
		MiteStructureStore store = this.store();
		if (store == null) {
			return false;
		}
		for (MiteStructureStart start : store.view().values()) {
			if (!start.isValid() || start.boundingBox() == null || start.children().isEmpty()) {
				continue;
			}
			if (!start.boundingBox().intersects2D(x, z, x, z)) { // ain:60 agf.a(x,z,x,z)
				continue;
			}
			if (!(start.children().get(0) instanceof MiteWitchHutPiece)) { // ahh:74 getFirst() instanceof ahp
				continue;
			}
			for (MiteStructurePiece piece : start.children()) {
				MiteStructureBoundingBox box = piece.boundingBox();
				if (box != null && box.contains(x, y, z)) { // ain:62 agf.b(x,y,z)
					return true;
				}
			}
		}
		return false;
	}
}
