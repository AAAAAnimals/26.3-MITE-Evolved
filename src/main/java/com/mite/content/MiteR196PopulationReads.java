package com.mite.content;

/**
 * R196 population 读邻区块的作用域标记（E-02/E-03）。
 *
 * <p>canonical {@code aet.populate:452-528} / {@code acu.genMinable} / {@code aci.performWorldGenSpawning}
 * 以 (x+8, z+8) 起 16×16 区域工作，本就读写相邻区块（R196 population 只在 2×2 区块都已生成后进行）。
 * 26.3 的 {@code WorldGenRegion.warnIfReadOutsideWriteZone} 对每一次这种读取都格式化并写一条 ERROR，
 * 远距离生成时一会话可达 18 万条、日志 18 MB 并拖慢生成。读取本身合法（依赖区块已加载，否则
 * {@code getChunk} 会直接抛错），因此只在本作用域内抑制该告警，不改变任何读取/随机数顺序。
 */
public final class MiteR196PopulationReads {
	private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

	private MiteR196PopulationReads() {
	}

	public static void begin() {
		DEPTH.get()[0]++;
	}

	public static void end() {
		int[] depth = DEPTH.get();
		if (depth[0] > 0) depth[0]--;
	}

	public static boolean active() {
		return DEPTH.get()[0] > 0;
	}
}
