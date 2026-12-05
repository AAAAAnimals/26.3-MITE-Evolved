package com.mite.content;

/**
 * S1-066 结构准备：Stronghold 生成器（canonical {@code ahq}）。
 *
 * <p>候选环共享 Random 缓存（{@link MiteStructureCandidateRules#strongholdRing}），命中同环坐标才生成；
 * {@link #createStart} = canonical {@code ahq.b(int,int):94-101}：同一 Random 连续重试，直至 children 非空且起点 portal 引用非 null
 * （**不重新播种、不设次数上限**）。
 */
public final class MiteStrongholdGenerator extends MiteStructureGenerator {
	private int[][] ring;

	@Override
	public String name() {
		return "Stronghold";
	}

	@Override
	protected boolean canSpawn(MiteStructureWorld world, int cx, int cz) {
		if (this.ring == null) {
			this.ring = MiteStructureCandidateRules.strongholdRing(world);
		}
		return MiteStructureCandidateRules.strongholdInRing(this.ring, cx, cz);
	}

	@Override
	protected MiteStructureStart createStart(MiteStructureWorld world, int cx, int cz) {
		MiteStrongholdStart start = new MiteStrongholdStart(world, this.random, cx, cz);
		while (start.children().isEmpty() || ((MiteStrongholdStartPiece) start.children().get(0)).portal == null) {
			start = new MiteStrongholdStart(world, this.random, cx, cz);
		}
		return start;
	}
}
