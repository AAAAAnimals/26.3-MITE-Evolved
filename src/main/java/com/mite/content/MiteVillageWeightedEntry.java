package com.mite.content;

/**
 * S1-066 结构准备：村庄加权条目（canonical {@code ajd}）。
 *
 * <p>{@code kind} = piece 类型 token（替代 canonical Class 键）；{@code weight} = {@code b}；{@code count}/{@code maxCount} = {@code c}/{@code d}。
 */
public final class MiteVillageWeightedEntry {
	public final String kind;
	public final int weight;
	public int count;
	public int maxCount;

	public MiteVillageWeightedEntry(String kind, int weight, int maxCount) {
		this.kind = kind;
		this.weight = weight;
		this.maxCount = maxCount;
	}

	/** canonical {@code ajd.a(int):13-15}。 */
	public boolean canPlaceAt(int depth) {
		return this.maxCount == 0 || this.count < this.maxCount;
	}

	/** canonical {@code ajd.a():17-19}。 */
	public boolean hasRemaining() {
		return this.maxCount == 0 || this.count < this.maxCount;
	}
}
