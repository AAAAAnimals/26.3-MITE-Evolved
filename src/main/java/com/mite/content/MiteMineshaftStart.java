package com.mite.content;

import java.util.Random;

/** S1-066 结构准备：矿井 start（canonical {@code agm}，忠实移植；positionStart 为 aiv.a(abw,Random,int)）。 */
public final class MiteMineshaftStart extends MiteStructureStart {
	public MiteMineshaftStart() {
	}

	public MiteMineshaftStart(MiteStructureWorld world, Random rand, int cx, int cz) {
		super(cx, cz);
		MiteMineshaftRoom room = new MiteMineshaftRoom(0, rand, (cx << 4) + 2, (cz << 4) + 2);
		this.children.add(room);
		room.layout(room, this.children, rand);
		this.recomputeBoundingBox();
		this.positionStart(rand, 10);
	}
}
