package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：Stronghold start（canonical {@code ahr}）。
 *
 * <p>每次尝试：重置选择上下文 → 创建起始件 {@code aii} 并入 children → layout → 随机 remove 待处理队列直至空 →
 * 合并 BB → {@code positionStart(rand,10)}。
 */
public final class MiteStrongholdStart extends MiteStructureStart {
	public MiteStrongholdStart() {
	}

	public MiteStrongholdStart(MiteStructureWorld world, Random rand, int cx, int cz) {
		super(cx, cz);
		MiteStrongholdSelection sel = new MiteStrongholdSelection();
		sel.reset();
		MiteStrongholdStartPiece start = new MiteStrongholdStartPiece(0, rand, (cx << 4) + 2, (cz << 4) + 2);
		start.selection = sel;
		this.children.add(start);
		start.layout(start, this.children, rand);
		List<MiteStructurePiece> pending = start.pending;
		while (!pending.isEmpty()) {
			int idx = rand.nextInt(pending.size());
			MiteStructurePiece p = pending.remove(idx);
			p.layout(start, this.children, rand);
		}
		this.recomputeBoundingBox();
		this.positionStart(rand, 10);
	}
}
