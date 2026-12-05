package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：村庄水井/扩张起点件（canonical {@code ajj}，id "ViStart"）。
 *
 * <p>字段：{@code world}(a=群系管理器)、{@code desertBiome}(b)、{@code size}(c)、{@code usedEntry}(d)、
 * {@code weightedList}(e)、{@code buildings}(i)、{@code roads}(j)。这些字段 canonical `ajj` **不序列化**（继承 `ajm` 的 HPos/VCount/Desert）。
 *
 * <p>A01-020（canonical {@code ajj.java:7,17-23} + {@code ajm.java:6,12-16}）：{@code ajj.b}（public，本类
 * {@link #desertBiome}）与 {@code ajm.b}（private，基类 {@code Desert}/{@link MiteVillagePiece#desert}）是**两个独立字段**。
 * {@code ajj} 构造器调用 {@code super(null, 0, ...)}，基类构造器因 start 为 null 使 {@code ajm.b} 保持 false；
 * 因此水井件自身**不做沙漠换材**、存档写 {@code Desert=false}。{@code desertBiome} 只供子件构造器继承
 * （{@code ajm.java:15} {@code this.b = par1ComponentVillageStartPiece.b}），普通沙漠建筑照旧换材。
 */
public final class MiteVillageStartPiece extends MiteVillageWellPiece {
	public MiteStructureWorld world;
	/** canonical {@code ajj.b}：村起点所在群系为 Desert/DesertHills；与基类 {@code Desert} 字段互不影响。 */
	public boolean desertBiome;
	public int size;
	public MiteVillageWeightedEntry usedEntry;
	public List<MiteVillageWeightedEntry> weightedList;
	public final List<MiteStructurePiece> buildings = new ArrayList<>();
	public final List<MiteStructurePiece> roads = new ArrayList<>();

	public MiteVillageStartPiece() {
	}

	public MiteVillageStartPiece(MiteStructureWorld world, int unusedZero, Random rand, int x, int z, List<MiteVillageWeightedEntry> weighted, int size) {
		super(null, 0, rand, x, z);
		this.world = world;
		this.weightedList = weighted;
		this.size = size;
		int biome = world.biomeIdAt(x, z);
		// canonical ajj.java:22-23：只写 ajj.b（本类 desertBiome），不触碰 ajm.b/Desert（super(null) 使其恒 false）。
		this.desertBiome = biome == 2 || biome == 17; // acq.d / acq.s
	}

	/** canonical {@code ajj.e():26-28}（返回 acv 群系管理器；此处以 world 承载 areBiomesViable）。 */
	public boolean biomesViable(int x, int z, int radius) {
		return this.world.areBiomesViable(x, z, radius, MiteStructureCandidateRules.VILLAGE_BIOMES);
	}
}
