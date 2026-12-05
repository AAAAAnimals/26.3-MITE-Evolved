package com.mite.content;

/**
 * R196 Temple（沙漠/丛林金字塔）出生点距离门 —— 精确数值规则（S1-044）。
 *
 * <p>canonical {@code ahi.java:7-31}（Temple 结构 START 构造器）：
 * <pre>
 * double distance_from_world_spawn = par1World.getDistanceFromWorldSpawn(par3 * 16, par4 * 16); // ahi:14
 * ... if (var5 == acq.w || var5 == acq.x) { new ahm(...); if (distance_from_world_spawn >= 2000.0) this.a.add(...); } // ahi:15-18
 *     else if (var5 == acq.h) { new ahp(...); this.a.add(...); }                                                 // ahi:20-22（无距离门）
 *     else { new ahl(...); if (distance_from_world_spawn >= 2000.0) this.a.add(...); }                            // ahi:23-26
 * </pre>
 *
 * <p>距离数值链（canonical 原类/方法/表达式，逐级对应，**不得**替换为 double 平方距离比较、{@code Math.hypot}、世界原点距离或 chunk 中心距离）：
 * <ol>
 *   <li>{@code abw.java:6074-6076} {@code getDistanceFromWorldSpawn(int,int)} → {@code ls.a(getDistanceSqFromWorldSpawn(x,z))}；</li>
 *   <li>{@code abw.java:6066-6068} {@code getDistanceSqFromWorldSpawn(int,int)} →
 *       {@code getDistanceSqFromDeltas(x - this.x.c(), 0.0F, z - this.x.e())}；
 *       实参 {@code (int, float, int)} 因中间 {@code 0.0F} 选择 **{@code getDistanceSqFromDeltas(float,float,float)}** 重载
 *       （原始 JAR javap：{@code i2f; fconst_0; i2f; invokestatic getDistanceSqFromDeltas:(FFF)D}）；</li>
 *   <li>{@code abw.java:428-430} {@code getDistanceSqFromDeltas(float,float,float)} → {@code dx*dx + dy*dy + dz*dz}
 *       （**float** 乘法/加法），返回值**提升为 double**；</li>
 *   <li>{@code ls.java:18-20} {@code a(double)} → {@code (float) Math.sqrt(par0)}（**float** 结果，再提升为 double）。</li>
 * </ol>
 *
 * <p><b>已接入（2026-10-16 F1-027 更正旧注释）</b>：端口自建结构世界已携带出生点
 * （`MiteStructureWorld:48-50 getDistanceFromWorldSpawn` → 本 helper；消费点含
 * `MiteBiomeDecorator:250` 与村庄/神庙结构路径），故旧注释所述
 * 「现代 {@code GenerationContext} 不暴露出生点 ⇒ 不在结构生成路径调用」**不再成立**。
 */
public final class MiteTempleDistance {
	/** canonical {@code ahi.java:17/25} 门槛：{@code distance_from_world_spawn >= 2000.0}。 */
	public static final double TEMPLE_SPAWN_DISTANCE_THRESHOLD = 2000.0;

	private MiteTempleDistance() {
	}

	/**
	 * 忠实复刻 canonical {@code getDistanceFromWorldSpawn(int,int)}（ahi:14 → abw:6074 → abw:6066 → abw:428 → ls:18）。
	 *
	 * <p>运算顺序与类型严格保持：{@code int chunk*16} → {@code int 减法}（保留 int 溢出语义，不钳制）→
	 * {@code i2f} → {@code float} 乘加 → 提升 {@code double} → {@code (float)Math.sqrt} → 提升 {@code double}。
	 *
	 * @param chunkX 结构 chunk x（canonical {@code par3}）
	 * @param chunkZ 结构 chunk z（canonical {@code par4}）
	 * @param spawnX 世界出生点 x（canonical {@code this.x.c()}）
	 * @param spawnZ 世界出生点 z（canonical {@code this.x.e()}）
	 */
	public static double distanceFromWorldSpawn(int chunkX, int chunkZ, int spawnX, int spawnZ) {
		return distanceFromWorldSpawnBlock(chunkX * 16, chunkZ * 16, spawnX, spawnZ);
	}

	/**
	 * canonical {@code abw.getDistanceFromWorldSpawn(blockX,blockZ):6074-6076}（**方块坐标**，ahi:14 的实参形式）。
	 */
	public static double distanceFromWorldSpawnBlock(int blockX, int blockZ, int spawnX, int spawnZ) {
		int dxInt = blockX - spawnX;
		int dzInt = blockZ - spawnZ;
		float dx = (float) dxInt;                 // abw bytecode: i2f
		float dy = 0.0F;                          // abw bytecode: fconst_0
		float dz = (float) dzInt;                 // abw bytecode: i2f
		float sq = dx * dx + dy * dy + dz * dz;   // abw:429 float 乘法/加法（左结合）
		double sqd = (double) sq;                 // abw:429 返回 double（float → double 提升）
		float dist = (float) Math.sqrt(sqd);      // ls:19 (float) Math.sqrt(double)
		return (double) dist;                     // abw:6075 返回 double（float → double 提升）
	}

	/**
	 * canonical {@code ahi.java:17/25} 的加入条件：{@code distance_from_world_spawn >= 2000.0}。
	 * （仅 ahm/ahl 分支受此门；{@code acq.h}→ahp 分支**无**此门。）
	 */
	public static boolean passesSpawnDistanceGate(int chunkX, int chunkZ, int spawnX, int spawnZ) {
		return distanceFromWorldSpawn(chunkX, chunkZ, spawnX, spawnZ) >= TEMPLE_SPAWN_DISTANCE_THRESHOLD;
	}
}
