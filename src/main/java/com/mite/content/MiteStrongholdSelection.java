package com.mite.content;

import java.util.ArrayList;
import java.util.List;

/**
 * S1-066 结构准备：Stronghold 每次 start 尝试独占的选择上下文（canonical {@code ahs} 的静态 {@code c}/{@code d}/{@code a} 适配）。
 *
 * <p>每个 {@link MiteStrongholdStart} 构造时 {@link #reset()}，禁止跨世界/跨尝试共享可变状态。
 */
public final class MiteStrongholdSelection {
	public final List<MiteStrongholdWeight> weights = new ArrayList<>();
	public String forcedKind;

	/** canonical {@code ahs.b():40-49}（重置权重表计数与 forced）。 */
	public void reset() {
		this.weights.clear();
		for (int i = 0; i < MiteStrongholdPieces.TEMPLATE_KIND.length; i++) {
			this.weights.add(new MiteStrongholdWeight(MiteStrongholdPieces.TEMPLATE_KIND[i],
					MiteStrongholdPieces.TEMPLATE_WEIGHT[i], MiteStrongholdPieces.TEMPLATE_MAX[i], MiteStrongholdPieces.TEMPLATE_MIN_DEPTH[i]));
		}
		this.forcedKind = null;
	}
}
