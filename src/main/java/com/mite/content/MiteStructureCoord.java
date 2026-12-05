package com.mite.content;

/** S1-066 结构准备：整数三维坐标（canonical {@code aco}，忠实移植：final int a/b/c、equals/hashCode）。 */
public final class MiteStructureCoord {
	public final int x;
	public final int y;
	public final int z;

	public MiteStructureCoord(int x, int y, int z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof MiteStructureCoord c)) {
			return false;
		}
		return c.x == this.x && c.y == this.y && c.z == this.z;
	}

	@Override
	public int hashCode() {
		return this.x * 8976890 + this.y * 981131 + this.z;
	}

	@Override
	public String toString() {
		return "(" + this.x + "," + this.y + "," + this.z + ")";
	}
}
