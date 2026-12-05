package com.mite.content;

import java.util.Random;

/** R196 aiu/aig: Stronghold fill material. Picks stone bricks or infested stone per position. */
public final class MiteStrongholdMaterial implements MiteStructureBlockSelector {
	/** canonical aqz.br stone bricks, aqz.bq infested stone. */
	public static final int STONE_BRICKS = 98, INFESTED_STONE = 97;

	private int block;
	private int metadata;

	/** aig.a:11-30. */
	public void select(Random random, int x, int y, int z, boolean edge) {
		if (edge) {
			block = STONE_BRICKS;
			float roll = random.nextFloat();
			if (roll < 0.2F) {
				metadata = 2;
			} else if (roll < 0.5F) {
				metadata = 1;
			} else if (roll < 0.55F) {
				block = INFESTED_STONE;
				metadata = 2;
			} else {
				metadata = 0;
			}
		} else {
			block = 0;
			metadata = 0;
		}
	}

	public int block() { return block; }

	public int metadata() { return metadata; }
}
