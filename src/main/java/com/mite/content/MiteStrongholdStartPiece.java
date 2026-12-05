package com.mite.content;

import java.util.ArrayList;
import java.util.List;

/**
 * S1-066 结构准备：Stronghold 起始件（canonical {@code aii}，SHStart；含待处理队列与 portal 引用）。
 *
 * <p>字段 {@code lastEntry}(a)、{@code portal}(b)、{@code pending}(c) 与 canonical `ajj` 类似**不序列化**（继承 aih/ail 的 Source/EntryDoor/BB/O/GD）。
 * {@code selection} 为本项目适配的每次尝试独占选择上下文（替代 canonical {@code ahs} 静态可变表）。
 */
public final class MiteStrongholdStartPiece extends MiteStrongholdStairsDown {
	public MiteStrongholdWeight lastEntry;
	public MiteStrongholdPortalRoom portal;
	public final List<MiteStructurePiece> pending = new ArrayList<>();
	public MiteStrongholdSelection selection;

	public MiteStrongholdStartPiece() {
	}

	public MiteStrongholdStartPiece(int depth, java.util.Random rand, int x, int z) {
		super(0, rand, x, z);
	}

	@Override
	public MiteStructureCoord center() {
		return this.portal != null ? this.portal.center() : super.center();
	}
}
