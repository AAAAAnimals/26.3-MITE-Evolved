package com.mite.content;

/**
 * S1-066 结构准备：Stronghold 组件权重条目（canonical {@code aib} + {@code aht}(depth>4) + {@code ahu}(depth>5)）。
 * {@code minDepth<0} 表示无额外深度门。
 */
public final class MiteStrongholdWeight {
	public final String kind;
	public final int weight;
	public int count;
	public final int maxCount;
	public final int minDepth;

	public MiteStrongholdWeight(String kind, int weight, int maxCount, int minDepth) {
		this.kind = kind;
		this.weight = weight;
		this.maxCount = maxCount;
		this.minDepth = minDepth;
	}

	/** canonical {@code aib.a(int)}（+ aht/ahu 覆写）。 */
	public boolean canPlaceAt(int depth) {
		return (this.maxCount == 0 || this.count < this.maxCount) && (this.minDepth < 0 || depth > this.minDepth);
	}

	/** canonical {@code aib.a()}。 */
	public boolean hasRemaining() {
		return this.maxCount == 0 || this.count < this.maxCount;
	}
}
