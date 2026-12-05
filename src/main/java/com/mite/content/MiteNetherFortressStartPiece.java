package com.mite.content;

import java.util.Random;

/** R196 ahg: root crossing with its distinct NeStart serialization identity. */
public final class MiteNetherFortressStartPiece extends MiteNetherFortressCrossing {
	public MiteNetherFortressStartPiece() { }
	public MiteNetherFortressStartPiece(Random random, int x, int z) {
		super(0, new MiteStructureBoundingBox(x, 64, z, x + 18, 73, z + 18), random.nextInt(4));
	}
}
