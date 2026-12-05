package com.mite.content;

/**
 * S1-066 结构准备：轴对齐边界盒（canonical {@code agf}，忠实移植）。
 *
 * <p>字段 {@code minX,minY,minZ,maxX,maxY,maxZ} 对应 canonical {@code a,b,c,d,e,f}。
 * 保留：空盒 {@code a()}=(MAX,MAX,MAX,MIN,MIN,MIN)、{@code a(x,y,z,w,h,d,mode)} 六种朝向、
 * 相交/2D 相交/扩张/平移/包含、尺寸、中心取整（{@code (d-a+1)/2} 整数除法）、int[6] 序列化。
 */
public final class MiteStructureBoundingBox {
	public int minX;
	public int minY;
	public int minZ;
	public int maxX;
	public int maxY;
	public int maxZ;

	public MiteStructureBoundingBox() {
	}

	public MiteStructureBoundingBox(int[] a) {
		if (a.length == 6) {
			this.minX = a[0];
			this.minY = a[1];
			this.minZ = a[2];
			this.maxX = a[3];
			this.maxY = a[4];
			this.maxZ = a[5];
		}
	}

	public MiteStructureBoundingBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
		this.minX = minX;
		this.minY = minY;
		this.minZ = minZ;
		this.maxX = maxX;
		this.maxY = maxY;
		this.maxZ = maxZ;
	}

	public MiteStructureBoundingBox(MiteStructureBoundingBox o) {
		this(o.minX, o.minY, o.minZ, o.maxX, o.maxY, o.maxZ);
	}

	/** canonical {@code agf:60-67}（X/Z + 固定 Y[1..512]）。 */
	public MiteStructureBoundingBox(int minX, int minZ, int maxX, int maxZ) {
		this.minX = minX;
		this.minZ = minZ;
		this.maxX = maxX;
		this.maxZ = maxZ;
		this.minY = 1;
		this.maxY = 512;
	}

	/** canonical {@code agf.a():23-25}。 */
	public static MiteStructureBoundingBox empty() {
		return new MiteStructureBoundingBox(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
	}

	/**
	 * canonical {@code agf.a(x0,y0,z0,offX,offY,offZ,sizeX,sizeY,sizeZ,mode):27-40}（坐标基模式 0..3）。
	 */
	public static MiteStructureBoundingBox oriented(int x0, int y0, int z0, int offX, int offY, int offZ, int sizeX, int sizeY, int sizeZ, int mode) {
		switch (mode) {
			case 0:
				return new MiteStructureBoundingBox(x0 + offX, y0 + offY, z0 + offZ, x0 + sizeX - 1 + offX, y0 + sizeY - 1 + offY, z0 + sizeZ - 1 + offZ);
			case 1:
				return new MiteStructureBoundingBox(x0 - sizeZ + 1 + offZ, y0 + offY, z0 + offX, x0 + offZ, y0 + sizeY - 1 + offY, z0 + sizeX - 1 + offX);
			case 2:
				return new MiteStructureBoundingBox(x0 + offX, y0 + offY, z0 - sizeZ + 1 + offZ, x0 + sizeX - 1 + offX, y0 + sizeY - 1 + offY, z0 + offZ);
			case 3:
				return new MiteStructureBoundingBox(x0 + offZ, y0 + offY, z0 + offX, x0 + sizeZ - 1 + offZ, y0 + sizeY - 1 + offY, z0 + sizeX - 1 + offX);
			default:
				return new MiteStructureBoundingBox(x0 + offX, y0 + offY, z0 + offZ, x0 + sizeX - 1 + offX, y0 + sizeY - 1 + offY, z0 + sizeZ - 1 + offZ);
		}
	}

	/** canonical {@code agf.a(agf):69-71}。 */
	public boolean intersects(MiteStructureBoundingBox o) {
		return this.maxX >= o.minX && this.minX <= o.maxX && this.maxZ >= o.minZ && this.minZ <= o.maxZ && this.maxY >= o.minY && this.minY <= o.maxY;
	}

	/** canonical {@code agf.a(x1,z1,x2,z2):73-75}（2D）。 */
	public boolean intersects2D(int x1, int z1, int x2, int z2) {
		return this.maxX >= x1 && this.minX <= x2 && this.maxZ >= z1 && this.minZ <= z2;
	}

	/** canonical {@code agf.b(agf):77-84}。 */
	public void expand(MiteStructureBoundingBox o) {
		this.minX = Math.min(this.minX, o.minX);
		this.minY = Math.min(this.minY, o.minY);
		this.minZ = Math.min(this.minZ, o.minZ);
		this.maxX = Math.max(this.maxX, o.maxX);
		this.maxY = Math.max(this.maxY, o.maxY);
		this.maxZ = Math.max(this.maxZ, o.maxZ);
	}

	/** canonical {@code agf.a(dx,dy,dz):86-93}。 */
	public void offset(int dx, int dy, int dz) {
		this.minX += dx;
		this.minY += dy;
		this.minZ += dz;
		this.maxX += dx;
		this.maxY += dy;
		this.maxZ += dz;
	}

	/** canonical {@code agf.b(x,y,z):95-97}。 */
	public boolean contains(int x, int y, int z) {
		return x >= this.minX && x <= this.maxX && z >= this.minZ && z <= this.maxZ && y >= this.minY && y <= this.maxY;
	}

	public int sizeX() {
		return this.maxX - this.minX + 1;
	}

	public int sizeY() {
		return this.maxY - this.minY + 1;
	}

	public int sizeZ() {
		return this.maxZ - this.minZ + 1;
	}

	public int centerX() {
		return this.minX + this.sizeX() / 2;
	}

	public int centerY() {
		return this.minY + this.sizeY() / 2;
	}

	public int centerZ() {
		return this.minZ + this.sizeZ() / 2;
	}

	public int[] toIntArray() {
		return new int[] { this.minX, this.minY, this.minZ, this.maxX, this.maxY, this.maxZ };
	}

	@Override
	public String toString() {
		return "(" + this.minX + ", " + this.minY + ", " + this.minZ + "; " + this.maxX + ", " + this.maxY + ", " + this.maxZ + ")";
	}
}
