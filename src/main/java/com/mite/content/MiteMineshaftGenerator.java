package com.mite.content;

/** S1-066 结构准备：矿井生成器（canonical {@code agg} + {@code ain} 准备实例）。 */
public final class MiteMineshaftGenerator extends MiteStructureGenerator {
	@Override
	public String name() {
		return "Mineshaft";
	}

	@Override
	protected boolean canSpawn(MiteStructureWorld world, int cx, int cz) {
		return MiteStructureCandidateRules.mineshaft(world, this.random, cx, cz);
	}

	@Override
	protected MiteStructureStart createStart(MiteStructureWorld world, int cx, int cz) {
		return new MiteMineshaftStart(world, this.random, cx, cz);
	}
}
