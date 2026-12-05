package com.mite.content;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * S1-066 canonical 主世界方块 id → 现代 {@link BlockState} 映射（结构前数组实际可能产生的 id）。
 *
 * <p>算法内保留 signed byte 语义；边界查表用 {@link Byte#toUnsignedInt(byte)}。
 * **NF-002 通用映射**：canonical 静水/流水(9/8)与静/流熔岩(11/10)在现代为单一流体方块 + {@code LEVEL}/{@code FALLING} 属性；
 * 解码用 {@code LEVEL=0} 表示 source（9/11）、{@code LEVEL>0} 表示 flow（8/10），因此 {@link #r196IdOf(BlockState)}
 * 可把状态反向判回唯一 id（{@code r196IdOf(decode(id)) == id}，见类注释末的全表）。未知 id 不在此映射，由写入桥写前拒绝（不回退 stone）。
 */
public final class MiteChunkBlockCodec {
	// canonical aqz id（O-026 项 1 引证）：aqz.java:28 stone(1) / :29 grass(2) / :30 dirt(3) / :34 bedrock(7) /
	// :42 water_flow(8) / :43 water_still(9) / :44 lava_flow(10) / :45 lava_still(11) / :46 sand(12) /
	// :47 gravel(13) / :58 sandstone(24) / :64 cobweb(30) / :119 ice(79) / :122 clay(82) /
	// :149 mycelium(110) / :291 mantleOrCore(95)；air(0) 无注册行（abw.java:1139 以 id==0 直接判空）。
	// 值域已与 data/mite/reference/port_to_r196_ids.tsv 逐行核对（stone/1:924、grass/2:456、dirt/3:333、
	// bedrock/7:53、water_flow/8:972、water_still/9:973、lava_flow/10:581、lava_still/11:582、sand/12:844、
	// gravel/13:458、sandstone/24:846、cobweb/30:268、ice/79:521、clay/82:255、mycelium/110:685、
	// mantle_or_core/95:645）；通用 `state(byte)` 的8/9与10/11按 NF-002 单射化；主世界10/11使用 `MiteNetherLavaBlock` 独立身份；95→自有 MiteBlocks 属**声明近似**。
	public static final int AIR = 0;
	public static final int STONE = 1;
	public static final int GRASS = 2;
	public static final int DIRT = 3;
	public static final int BEDROCK = 7;
	public static final int WATER_FLOW = 8;   // aqz.F
	public static final int WATER_STILL = 9;  // aqz.G
	public static final int LAVA_FLOW = 10;   // aqz.H
	public static final int LAVA_STILL = 11;  // aqz.I
	public static final int SAND = 12;
	public static final int GRAVEL = 13;
	public static final int SANDSTONE = 24;
	public static final int COBWEB = 30;
	public static final int ICE = 79;
	public static final int CLAY = 82;
	public static final int MYCELIUM = 110;
	public static final int MANTLE = 95; // aqz.mantleOrCore（地下世界地幔/核心；现代载体近似）

	private static final BlockState[] BY_ID = new BlockState[256];

	static {
		BY_ID[AIR] = Blocks.AIR.defaultBlockState();
		BY_ID[STONE] = Blocks.STONE.defaultBlockState();
		BY_ID[GRASS] = Blocks.GRASS_BLOCK.defaultBlockState();
		BY_ID[DIRT] = Blocks.DIRT.defaultBlockState();
		BY_ID[BEDROCK] = Blocks.BEDROCK.defaultBlockState();
		BY_ID[WATER_FLOW] = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1); // NF-002：flow 用 LEVEL>0
		BY_ID[WATER_STILL] = Blocks.WATER.defaultBlockState(); // NF-002：source 用 LEVEL=0
		BY_ID[LAVA_FLOW] = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 1); // NF-002：flow 用 LEVEL>0
		BY_ID[LAVA_STILL] = Blocks.LAVA.defaultBlockState(); // NF-002：source 用 LEVEL=0
		BY_ID[SAND] = Blocks.SAND.defaultBlockState();
		BY_ID[GRAVEL] = Blocks.GRAVEL.defaultBlockState();
		BY_ID[SANDSTONE] = Blocks.SANDSTONE.defaultBlockState();
		BY_ID[COBWEB] = Blocks.COBWEB.defaultBlockState();
		BY_ID[ICE] = Blocks.ICE.defaultBlockState();
		BY_ID[CLAY] = Blocks.CLAY.defaultBlockState();
		BY_ID[MYCELIUM] = Blocks.MYCELIUM.defaultBlockState();
	}

	/** signed byte → 无符号 id 是否已映射。 */
	public static boolean isKnown(byte value) {
		int id = Byte.toUnsignedInt(value);
		return id == MANTLE || BY_ID[id] != null;
	}

	/** signed byte → BlockState；未知 id 抛异常（不回退 stone）。 */
	public static BlockState state(byte value) {
		int id = Byte.toUnsignedInt(value);
		if (id == MANTLE) {
			// canonical aqz.mantleOrCore：专用地幔方块行为（不可破坏/抗爆/发光/不可搬运）。
			return MiteBlocks.MANTLE.defaultBlockState();
		}
		BlockState s = BY_ID[id];
		if (s == null) {
			throw new IllegalArgumentException("MiteChunkBlockCodec: unmapped block id " + id);
		}
		return s;
	}

	/**
	 * 主世界地形数组专用映射。现代 vanilla 将 flowing/still lava 合并为同一个方块，
	 * 但 R196 洞穴低于 y=10 时写 ID10、metadata 0；必须用独立动态块身份保存 ID10 与 ID11 的区别，
	 * 并让动态块以 LEVEL=0 的源高度开始后续 R196 更新。其它维度仍使用 {@link #state(byte)}。
	 */
	public static BlockState stateForOverworld(byte value) {
		int id = Byte.toUnsignedInt(value);
		if (id == LAVA_FLOW) return MiteBlocks.NETHER_LAVA_FLOW.defaultBlockState();
		if (id == LAVA_STILL) return MiteBlocks.NETHER_LAVA_STILL.defaultBlockState();
		return state(value);
	}
	/**
	 * NF-002：{@link BlockState} → canonical aqz id 的反向判定，即 {@link #state(byte)} 的**单射逆**。
	 *
	 * <p>流体按 canonical 1.6.4 语义区分：现代 {@code LEVEL > 0} 或 {@code FALLING} 对应 R196 的 flow id
	 * （水 8 / 熔岩 10）；{@code LEVEL == 0} 且非 falling 对应 still id（水 9 / 熔岩 11）。canonical 依据：
	 * {@code aqz.java:42-45}（water_flow(8)/water_still(9)/lava_flow(10)/lava_still(11)）与
	 * {@code apc.java} 家族对 fluid metadata 的解释（{@code apc.d(meta)} = (meta>=8 ? 0 : meta+1)/9，即
	 * metadata 0-7 为流动、8 及以上为 falling）。主世界 custom R196 lava blocks 按 block identity 返回 ID10/11，不由 LEVEL 决定。
	 *
	 * <p><b>通用 state(byte) 往返表</b>（{@code r196IdOf(state(id)) == id}；主世界熔岩另走 {@link #stateForOverworld(byte)}）：
	 * <pre>
	 * 0→AIR(default)            →0    1→STONE                    →1    2→GRASS_BLOCK         →2
	 * 3→DIRT                    →3    7→BEDROCK                  →7    8→WATER[LEVEL=1]      →8
	 * 9→WATER(default,LEVEL=0)  →9   10→LAVA[LEVEL=1; generic only] →10   11→LAVA(default)      →11
	 * 12→SAND                  →12   13→GRAVEL                   →13   24→SANDSTONE          →24
	 * 30→COBWEB                →30   79→ICE                      →79   82→CLAY               →82
	 * 110→MYCELIUM            →110   95→MiteBlocks.MANTLE        →95
	 * </pre>
	 * 其余 id 不在 {@link #BY_ID} 内 ⇒ {@link #state(byte)} 抛异常，不参与 round-trip。
	 *
	 * @throws IllegalArgumentException 状态不属于本桥的任何 canonical id（调用方须先自行判定非空/无关方块）
	 */
	public static int r196IdOf(BlockState state) {
		if (state.is(Blocks.WATER)) {
			return isR196Flowing(state) ? WATER_FLOW : WATER_STILL;
		}
		if (state.is(MiteBlocks.NETHER_LAVA_FLOW)) return LAVA_FLOW;
		if (state.is(MiteBlocks.NETHER_LAVA_STILL)) return LAVA_STILL;
		if (state.is(Blocks.LAVA)) {
			return isR196Flowing(state) ? LAVA_FLOW : LAVA_STILL;
		}
		if (state.is(MiteBlocks.MANTLE)) {
			return MANTLE;
		}
		for (int id = 0; id < BY_ID.length; id++) {
			if (state.equals(BY_ID[id])) {
				return id;
			}
		}
		throw new IllegalArgumentException("MiteChunkBlockCodec: unmapped block state " + state);
	}

	/** canonical 1.6.4 fluid metadata：0-7 流动、8+ falling ⇒ 现代 LEVEL>0 或 FALLING。 */
	private static boolean isR196Flowing(BlockState state) {
		return state.getValue(LiquidBlock.LEVEL) > 0
				|| (state.hasProperty(BlockStateProperties.FALLING) && state.getValue(BlockStateProperties.FALLING));
	}

	private MiteChunkBlockCodec() {
	}
}