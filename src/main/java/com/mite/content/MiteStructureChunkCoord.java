package com.mite.content;

/** S1-066 结构准备：区块坐标（canonical {@code abp}，忠实移植 pack {@code a(x,z)} 与 hashCode/equals）。 */
public final class MiteStructureChunkCoord {
	public final int x;
	public final int z;

	public MiteStructureChunkCoord(int x, int z) {
		this.x = x;
		this.z = z;
	}

	/** canonical {@code abp.a(int,int):10-12}：{@code x & 0xFFFFFFFFL | (z & 0xFFFFFFFFL) << 32}。 */
	public static long pack(int x, int z) {
		return (x & 0xFFFFFFFFL) | (z & 0xFFFFFFFFL) << 32;
	}

	@Override
	public int hashCode() {
		long l = pack(this.x, this.z);
		int lo = (int) l;
		int hi = (int) (l >> 32);
		return lo ^ hi;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof MiteStructureChunkCoord c && c.x == this.x && c.z == this.z;
	}

	public int blockX() {
		return (this.x << 4) + 8;
	}

	public int blockZ() {
		return (this.z << 4) + 8;
	}

	public MiteStructureCoord toBlockCoord(int y) {
		return new MiteStructureCoord(this.blockX(), y, this.blockZ());
	}

	@Override
	public String toString() {
		return "[" + this.x + ", " + this.z + "]";
	}
}
