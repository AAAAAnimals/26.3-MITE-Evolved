package com.mite.content;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code aqz.isSolid(...)} 的端口**统一**映射（工单 **B01**：主线 06/10 共用底座；审计窗产出 → A 窗落码）。
 *
 * <pre>
 * aqz:2234-2240  isSolid(acf,x,y,z) = isAlwaysSolid() ? true : (isNeverSolid() ? false : is_solid[metadata])
 * aqz:2180-2182  isSolid(boolean[] is_solid, int metadata) { return true; }   // **基类恒 true**
 * aqz:391-396    构造期用 isSolid(...) 填 0..15 → is_always_solid / is_never_solid 由该表**派生**
 * </pre>
 *
 * ⇒ R196 语义 = **除显式覆写为 false 的方块外一律「实心」**（栅栏/台阶/楼梯/告示牌等**非整方块**同样算实心）。
 * 全库覆写 `isSolid(boolean[],int)` 共 **22 处**（21 子类 + 基类）：18 个类**常量 false**、`aro` 常量 true、
 * `aqz` 基类 true、`aog`(id107 栅栏门) = `!m_(metadata)` = 非开门才实心、`arf`(id78 雪层) = `getDepth(metadata) > 1`。
 *
 * <p><b>端口为何必须显式建表</b>：现代两个候选谓词都不等价 ——
 * {@code BlockState.isSolid()} 是 @Deprecated legacy 几何启发式（小碰撞形状的植物/火把 → false，**更宽松**）；
 * {@code isCollisionShapeFullBlock} 只认整方块（栅栏/台阶/楼梯/告示牌 → false，**更严格**）。
 * 本表 = canonical 的**继承传播**结果（把 21 个覆写类的**全部子类**一并算入），共 **50 个 R196 id**。
 *
 * <p>端口侧以「**显式 id 列表 + 运行时逐个 {@code BuiltInRegistries.BLOCK} 解析、缺失即跳过**」承载
 * （列表 = `data/mite/reference/port_to_r196_ids.tsv` 的 **block 行** 机械导出并**去歧义**：仅保留
 * 从不映射到「实心」R196 id 的端口 id；别名不存在者在运行时被跳过）。
 */
public final class MiteBlockSolidity {
	private MiteBlockSolidity() {
	}

	/** canonical 覆写链为**常量 false** 的 R196 id（含继承传播），共 50 个。 */
	private static final int[] NON_SOLID_R196_IDS = {
			6, 8, 9, 10, 11, 27, 28, 30, 31, 32, 37, 38, 39, 40, 50, 51, 55, 59, 63, 66, 68, 69, 70, 72, 75, 76, 77,
			83, 90, 104, 105, 106, 115, 119, 131, 132, 141, 142, 143, 147, 148, 157, 171, 234, 235, 236, 237, 238, 246, 249,
	};

	/** 上述 id 对应的端口方块 id（由 `port_to_r196_ids.tsv` block 行机械导出并去歧义；不存在者在运行时跳过）。 */
	private static final String[] NON_SOLID_PORT_IDS = {
			"minecraft:activator_rail", "minecraft:attached_melon_stem", "minecraft:attached_pumpkin_stem", "minecraft:birch_sapling", "minecraft:black_carpet", "minecraft:blue_carpet", "minecraft:brown_carpet", "minecraft:brown_mushroom",
			"minecraft:bush", "minecraft:bushes", "minecraft:button", "minecraft:carrot_dead", "minecraft:carrots", "minecraft:cobweb", "minecraft:crops", "minecraft:crops_dead",
			"minecraft:cyan_carpet", "minecraft:dead_bush", "minecraft:deadbush", "minecraft:detector_rail", "minecraft:end_portal", "minecraft:fern", "minecraft:fire",
			"minecraft:flower", "minecraft:flowers/", "minecraft:flowers/dandelion", "minecraft:golden_rail", "minecraft:gray_carpet", "minecraft:green_carpet", "minecraft:heavy_weighted_pressure_plate", "minecraft:invisible",
			"minecraft:jungle_sapling", "minecraft:large_fern", "minecraft:lava", "minecraft:lava_flow", "minecraft:lava_still", "minecraft:lever", "minecraft:light_blue_carpet", "minecraft:light_gray_carpet",
			"minecraft:light_weighted_pressure_plate", "minecraft:lime_carpet", "minecraft:magenta_carpet", "minecraft:melon_stem", "minecraft:mushroom_brown", "minecraft:mushroom_red", "minecraft:nether_portal", "minecraft:nether_stalk",
			"minecraft:not_gate", "minecraft:oak_button", "minecraft:oak_pressure_plate", "minecraft:oak_sapling", "minecraft:oak_sign", "minecraft:oak_wall_sign", "minecraft:onions", "minecraft:onions_dead",
			"minecraft:orange_carpet", "minecraft:pink_carpet", "minecraft:portal", "minecraft:potato_dead", "minecraft:potatoes", "minecraft:powered_rail", "minecraft:pressure_plate",
			"minecraft:pumpkin_stem", "minecraft:purple_carpet", "minecraft:rail", "minecraft:rail_activator", "minecraft:rail_detector", "minecraft:rail_golden", "minecraft:rail_normal", "minecraft:red_carpet",
			"minecraft:red_mushroom", "minecraft:redstone_dust", "minecraft:redstone_torch", "minecraft:redstone_torch_off", "minecraft:redstone_torch_on", "minecraft:redstone_wall_torch", "minecraft:redstone_wire", "minecraft:reeds",
			"minecraft:sapling", "minecraft:short_grass", "minecraft:sign", "minecraft:spark", "minecraft:spruce_sapling", "minecraft:stone_button", "minecraft:stone_pressure_plate", "minecraft:sugar_cane",
			"minecraft:tallgrass", "minecraft:torch", "minecraft:torch_on", "minecraft:trip_wire", "minecraft:trip_wire_source", "minecraft:tripwire", "minecraft:tripwire_hook", "minecraft:vine",
			"minecraft:wall_torch", "minecraft:water", "minecraft:water_flow", "minecraft:water_still", "minecraft:web", "minecraft:weighted_plate_heavy", "minecraft:weighted_plate_light", "minecraft:wheat",
			"minecraft:white_carpet", "minecraft:wool_carpet", "minecraft:yellow_carpet", "mite:activator_rail", "mite:bush", "mite:bushes", "mite:button", "mite:carrot_dead",
			"mite:carrots", "mite:crops", "mite:crops_dead", "mite:dandelion", "mite:deadbush", "mite:detector_rail", "mite:fire", "mite:flower",
			"mite:flowers/", "mite:flowers/dandelion", "mite:golden_rail", "mite:invisible", "mite:lava", "mite:lava_flow", "mite:lava_still", "mite:lever",
			"mite:melon_stem", "mite:mushroom_brown", "mite:mushroom_red", "mite:nether_stalk", "mite:nether_wart", "mite:not_gate", "mite:onions", "mite:onions_dead",
			"mite:portal", "mite:potato_dead", "mite:potatoes", "mite:pressure_plate", "mite:pumpkin_stem", "mite:rail", "mite:rail_activator", "mite:rail_detector",
			"mite:rail_golden", "mite:rail_normal", "mite:redstone_dust", "mite:redstone_torch_off", "mite:redstone_torch_on", "mite:reeds", "mite:sapling", "mite:sign",
			"mite:spark", "mite:tallgrass", "mite:torch", "mite:torch_on", "mite:trip_wire", "mite:trip_wire_source", "mite:vine", "mite:water",
			"mite:water_flow", "mite:water_still", "mite:web", "mite:weighted_plate_heavy", "mite:weighted_plate_light", "mite:wheat", "mite:wool_carpet",
			// --- 2026-10-15 A 窗补齐（canonical 复核发现遗漏：旧表只有「别名/子类型化名」，真实端口 id 缺失 ⇒
			//     这 14 个端口 id 在 B01 统一后的 9+ 个消费点被**误判为实心**）---
			// id 37/38 的 MITE 花载体（`MiteBlocks.FLOWERS` 共 7 种；`BlockPlant:8-12/82-83` 非实心）
			// —— R196 **无**独立 vanilla 花 id（GM 2026-10-15 §3 裁决「一律移除」）⇒ 只列忠实载体：
			"mite:flower_rose", "mite:flower_orchid", "mite:flower_allium", "mite:flower_tulip",
			"mite:flower_dahlia", "mite:flower_daisy", "mite:flower_dandelion",
			// id 115（`apl` nether wart，继承 `BlockPlant.isSolid=false`）：现代真实 id 为 `nether_wart`（旧表只有 R196 名 `nether_stalk`）：
			"minecraft:nether_wart",
			// id 32（`ant` metadata 1 = witherwood）：端口为**独立方块**（旧表只有 metadata 0 的 dead_bush/deadbush）：
			"mite:witherwood",
	};

	private static Set<Block> nonSolid;
	private static boolean initialized;

	private static synchronized void init() {
		if (initialized) {
			return;
		}

		initialized = true;
		Set<Block> set = new HashSet<>();

		for (String id : NON_SOLID_PORT_IDS) {
			try {
				BuiltInRegistries.BLOCK.get(Identifier.parse(id)).ifPresent(ref -> set.add(ref.value()));
			} catch (RuntimeException ignored) {
				// 别名/非法 id ⇒ 跳过（canonical 无对应方块）
			}
		}

		nonSolid = set;
	}

	/**
	 * canonical {@code abw.isAirOrPassableBlock(int x, int y, int z, boolean include_liquid)}（{@code abw:5537-5555}）：
	 * <pre>
	 * if (y &lt; 0 || y &gt; 255) return true;          // 越界 ⇒ 可通行
	 * if (block_id == 0) return true;              // 空气 ⇒ 可通行
	 * else return !include_liquid &amp;&amp; block.isLiquid() ? false : !block.isSolid(...);
	 * </pre>
	 * 消费点：工作台 {@code arv:84}（{@code include_liquid = false}）、箱子 {@code ank:267/269}（{@code true}）。
	 * <b>O-184</b>：本方法为**统一实现**（箱子门已用；工作台 mixin 内的等价内联分支待后续合并，见报告登记）。
	 */
	public static boolean isAirOrPassableBlock(Level level, BlockPos pos, boolean includeLiquid) {
		if (level.isOutsideBuildHeight(pos.getY())) {
			return true;
		}

		BlockState state = level.getBlockState(pos);

		if (state.isAir()) {
			return true;
		}

		if (!includeLiquid && !state.getFluidState().isEmpty()) {
			return false;
		}

		return !isSolid(state);
	}

	/**
	 * canonical {@code aqz.isSolid(acf,x,y,z)}：
	 * 默认 **true**；两个**状态相关**的覆写按状态判定；其余查表（覆写链为 false 者 false）。
	 */
	public static boolean isSolid(BlockState state) {
		// canonical aqz:2226-2231：空气没有 Block，block == null 时非实心。
		if (state == null || state.isAir()) {
			return false;
		}

		Block block = state.getBlock();

		// apc:450-452: both moving/stationary R196 liquids are never solid.
		// The new nether_lava_* carriers are not old TSV aliases; classify by
		// carrier type, including before the registry-derived set is initialized.
		if (block instanceof MiteNetherLavaBlock) {
			return false;
		}

		// canonical aog:154-155（id107 栅栏门）= !m_(metadata)，m_ = (metadata & 4) != 0 = 开门 ⇒ 开门不实心。
		if (block instanceof FenceGateBlock) {
			return !state.getValue(FenceGateBlock.OPEN);
		}

		// canonical arf:202（id78 雪层）= getDepth(metadata) > 1 ⇒ 仅厚度 > 1 的雪层实心（现代 LAYERS 1..8）。
		if (block instanceof SnowLayerBlock) {
			return state.getValue(SnowLayerBlock.LAYERS) > 1;
		}

		init();
		return !nonSolid.contains(block);
	}

	/** 供守卫/自检：已解析到的非实心方块数（未初始化时先初始化）。 */
	public static int resolvedNonSolidCount() {
		init();
		return nonSolid.size();
	}

	/** 供守卫/自检：canonical 非实心 id 列表长度。 */
	public static int canonicalIdCount() {
		return NON_SOLID_R196_IDS.length;
	}

	/**
	 * canonical {@code aqz.is_always_solid}（{@code aqz:382-408}）：该方块 **0..15 全部 metadata 皆实心**。
	 *
	 * <p>端口 = **非「状态相关」且不在 never-solid 表**。canonical 的「状态相关」覆写只有两处
	 * （{@code aog:154-155} 栅栏门 / {@code arf:202} 雪层）⇒ 现代 {@link FenceGateBlock} / {@link SnowLayerBlock}。
	 */
	public static boolean isAlwaysSolid(BlockState state) {
		return state != null && !stateDependent(state.getBlock()) && !neverSolid(state.getBlock());
	}

	/**
	 * canonical {@code aqz.is_never_solid}（{@code aqz:382-408}）：该方块 **0..15 全部 metadata 皆不实心**。
	 * 端口 = **非「状态相关」且在 never-solid 表**。
	 */
	public static boolean isNeverSolid(BlockState state) {
		return state != null && !stateDependent(state.getBlock()) && neverSolid(state.getBlock());
	}

	/** canonical 的「状态相关」覆写类（`aog` 栅栏门 / `arf` 雪层）：其 {@code is_always_solid}/{@code is_never_solid} **皆为 false**。 */
	private static boolean stateDependent(Block block) {
		return block instanceof FenceGateBlock || block instanceof SnowLayerBlock;
	}

	private static boolean neverSolid(Block block) {
		// Keep isAlwaysSolid/isNeverSolid consistent with isSolid for both carriers.
		if (block instanceof MiteNetherLavaBlock) {
			return true;
		}
		init();
		return nonSolid.contains(block);
	}
}
