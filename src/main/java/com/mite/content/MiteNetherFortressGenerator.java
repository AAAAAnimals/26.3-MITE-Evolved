package com.mite.content;

/** R196 agn using the shared aer/ain prepare, population clipping and owned storage implementation. */
public final class MiteNetherFortressGenerator extends MiteStructureGenerator {
	@Override public String name() { return "Fortress"; }
	@Override protected boolean canSpawn(MiteStructureWorld world, int cx, int cz) {
		return MiteNetherFortressRules.isFeatureChunk(random, world.worldSeed(), cx, cz);
	}
	@Override protected MiteStructureStart createStart(MiteStructureWorld world, int cx, int cz) {
		return new MiteNetherFortressStart(random, cx, cz);
	}
}
