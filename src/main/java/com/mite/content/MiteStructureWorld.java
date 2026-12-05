package com.mite.content;

/**
 * S1-066 结构准备：世界查询适配（显式来源，**不猜现代默认**）。
 *
 * <p>对应 canonical {@code abw} 的以下读取（原类/方法/表达式见注释）。生产接入时由 {@code MiteOverworldChunkGenerator}
 * 侧提供真实值；当前不挂现代世界生命周期，作为准备服务的显式输入契约。
 */
public interface MiteStructureWorld {
	/** canonical {@code abw.H()} / {@code abw.N().b()}（= world shared randomSeed）。 */
	long worldSeed();

	/** 世界身份（**不能仅 seed**；用于存储隔离与错误绑定拒绝）。 */
	String worldId();

	/** canonical {@code abw.a(blockX,blockZ)} 返回群系 id（{@code acq.N}）。 */
	int biomeIdAt(int blockX, int blockZ);

	/** canonical {@code abw.getDayOfWorld()}（{@code abw:5218}）。 */
	int dayOfWorld();

	/** canonical {@code abw.x.getVillageConditions()}（signed byte）。 */
	int villageConditions();

	/** canonical {@code atv.isInTournamentMode()}（isInTournamentMode 为禁移植防作弊系统的一部分；此处置于输入契约，不移植判定）。 */
	boolean isInTournamentMode();

	/** canonical {@code abw.x.c()} 世界出生点 X。 */
	int spawnX();

	/** canonical {@code abw.x.e()} 世界出生点 Z。 */
	int spawnZ();

	/** canonical {@code acq.canHaveMineshafts()}：{@code isHillyOrMountainous()}（e/o/s/t/u/v/x）。 */
	boolean canHaveMineshafts(int biomeId);

	/**
	 * canonical {@code acv.a(int,int,int,List):133-156}（areBiomesViable）：粗层格点；Village 半径 0，工厂内部用 `var13/2+4`。
	 */
	boolean areBiomesViable(int blockX, int blockZ, int radius, int[] biomeIds);

	/**
	 * canonical Stronghold {@code abw.u().a((cx<<4)+8,(cz<<4)+8,112,List,**random**)} = {@code acv.findBiome}：
	 * 同一个 {@code var3} Random 贯穿；返回最近命中方块坐标 {@code {x,z}}；无命中返回 {@code null}（调用方保留原环坐标）。
	 */
	int[] findStrongholdBiome(int blockX, int blockZ, int radius, int[] biomeIds, java.util.Random rand);

	/** canonical {@code abw.getDistanceFromWorldSpawn(blockX,blockZ)}（Temple 用；见 {@link MiteTempleDistance}）。 */
	default double distanceFromWorldSpawn(int blockX, int blockZ) {
		return MiteTempleDistance.distanceFromWorldSpawnBlock(blockX, blockZ, this.spawnX(), this.spawnZ());
	}
}
