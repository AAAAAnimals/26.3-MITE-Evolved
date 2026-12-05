package com.mite.content;

import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：结构 start 基类（canonical {@code aiv}，忠实移植准备相关子集）。
 *
 * <p>保留：`children`({@code a} LinkedList)、`boundingBox`({@code b})、`chunkX/chunkZ`({@code c}/{@code d})、
 * `recomputeBoundingBox()`({@code c()}) 的 {@link MiteStructureBoundingBox#empty()} + 逐子扩张、
 * `isValid()`({@code d()}) 默认 true、`serialize(cx,cz)`({@code a(int,int)}) 的
 * id/ChunkX/ChunkZ/BB/Children 往返、子类字段钩子。
 *
 * <p>**不含方块放置**：canonical {@code aiv.a(abw,Random,agf)}（逐子放置并回写 store）属 population 段，未收录。
 */
public abstract class MiteStructureStart {
	protected final LinkedList<MiteStructurePiece> children = new LinkedList<>();
	protected MiteStructureBoundingBox boundingBox;
	protected int chunkX;
	protected int chunkZ;

	public MiteStructureStart() {
	}

	public MiteStructureStart(int chunkX, int chunkZ) {
		this.chunkX = chunkX;
		this.chunkZ = chunkZ;
	}

	public MiteStructureBoundingBox boundingBox() {
		return this.boundingBox;
	}

	public List<MiteStructurePiece> children() {
		return this.children;
	}

	/** canonical {@code aiv.c():38-44}。 */
	protected void recomputeBoundingBox() {
		this.boundingBox = MiteStructureBoundingBox.empty();
		for (MiteStructurePiece p : this.children) {
			this.boundingBox.expand(p.boundingBox());
		}
	}

	/** canonical {@code aiv.d():117-119}。 */
	public boolean isValid() {
		return true;
	}

	/** aiv.a(abw,Random,agf):27-36。失败组件从原LinkedList移除；不重算包围盒。 */
	public void place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		var iterator = children.iterator();
		while (iterator.hasNext()) {
			MiteStructurePiece piece = iterator.next();
			if (piece.boundingBox().intersects(clip) && !piece.place(world, random, clip)) iterator.remove();
		}
	}

	public int chunkX() {
		return this.chunkX;
	}

	public int chunkZ() {
		return this.chunkZ;
	}

	/** canonical {@code aiv.a(int,int):46-61}。 */
	public MiteStructureTag serialize(int cx, int cz) {
		MiteStructureTag t = new MiteStructureTag();
		t.putString("id", MiteStructureRegistry.idForStart(this));
		t.putInt("ChunkX", cx);
		t.putInt("ChunkZ", cz);
		t.putIntArray("BB", this.boundingBox.toIntArray());
		List<MiteStructureTag> kids = new LinkedList<>();
		for (MiteStructurePiece p : this.children) {
			kids.add(p.serialize());
		}
		t.putList("Children", kids);
		this.writeFields(t);
		return t;
	}

	/** canonical {@code aiv.a(abw,by):66-80}（字段存在时类型严格，缺失字段沿NBT getter默认值）。 */
	public void read(MiteStructureTag t) {
		this.chunkX = t.requireInt("ChunkX");
		this.chunkZ = t.requireInt("ChunkZ");
		if (t.contains("BB")) this.boundingBox = new MiteStructureBoundingBox(t.requireIntArray("BB"));
		for (MiteStructureTag kid : t.requireCompoundList("Children")) {
			String id = kid.requireString("id");
			MiteStructurePiece p = MiteStructureRegistry.createPiece(id);
			if (p == null) {
				System.getLogger(MiteStructureStart.class.getName()).log(System.Logger.Level.WARNING,
						"Skipping Piece with id " + id);
			} else {
				p.read(kid);
			}
			// aiv:76 deliberately appends air.b's null result; no filtering.
			this.children.add(p);
		}
		this.readFields(t);
	}

	protected void writeFields(MiteStructureTag t) {
	}

	protected void readFields(MiteStructureTag t) {
	}

	/** canonical {@code aiv.a(abw,Random,int):85-98}（终点式垂直定位；不使用 world）。 */
	public void positionStart(Random rand, int y) {
		int var4 = 63 - y;
		int var5 = this.boundingBox.sizeY() + 1;
		if (var5 < var4) {
			var5 += rand.nextInt(var4 - var5);
		}
		int var6 = var5 - this.boundingBox.maxY;
		this.boundingBox.offset(0, var6, 0);
		for (MiteStructurePiece p : this.children) {
			p.boundingBox().offset(0, var6, 0);
		}
	}

	/** canonical {@code aiv.a(abw,Random,int,int):100-115}（区间式垂直定位；不使用 world）。 */
	public void positionStart(Random rand, int minY, int maxY) {
		int var5 = maxY - minY + 1 - this.boundingBox.sizeY();
		int var6;
		if (var5 > 1) {
			var6 = minY + rand.nextInt(var5);
		} else {
			var6 = minY;
		}
		int var7 = var6 - this.boundingBox.minY;
		this.boundingBox.offset(0, var7, 0);
		for (MiteStructurePiece p : this.children) {
			p.boundingBox().offset(0, var7, 0);
		}
	}
}
