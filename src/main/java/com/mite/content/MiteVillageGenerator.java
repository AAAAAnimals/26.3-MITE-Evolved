package com.mite.content;

/**
 * S1-066 结构准备：村庄生成器（canonical {@code aiw} + {@code aix} start 构造）。
 *
 * <p>{@link #createStart} → {@code new aix(this.c, this.b, cx, cz, this.f)}（在此为 {@link MiteVillageStart}）。
 */
public final class MiteVillageGenerator extends MiteStructureGenerator {
	private final MiteStructureCandidateRules.RegionOffsets offsets = new MiteStructureCandidateRules.RegionOffsets();

	private final int size;

	public MiteVillageGenerator() {
		this(0);
	}

	public MiteVillageGenerator(int size) {
		this.size = size;
	}

	@Override
	public String name() {
		return "Village";
	}

	@Override
	protected boolean canSpawn(MiteStructureWorld world, int cx, int cz) {
		return MiteStructureCandidateRules.village(world, cx, cz, offsets);
	}

	@Override
	protected MiteStructureStart createStart(MiteStructureWorld world, int cx, int cz) {
		return new MiteVillageStart(world, this.random, cx, cz, this.size);
	}
}
