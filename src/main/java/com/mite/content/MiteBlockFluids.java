package com.mite.content;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code aqz.blocksFluids(...)} 的端口统一映射（**B01 底座延伸**：主线 06/10 共用方块属性层）。
 *
 * <pre>
 * abw:6185      return block.always_blocks_fluids ? true
 *                    : (block.never_blocks_fluids ? false : block.blocksFluids(this.h(x, y, z)));
 * aqz:2204-2206 public boolean blocksFluids(boolean[] blocks_fluids, int metadata) { return this.isSolid(metadata); }
 * aqz:421       if (this.blocks_fluids[metadata] = this.blocksFluids(this.blocks_fluids, metadata)) { ... }
 * </pre>
 *
 * ⇒ **基类默认 = {@code isSolid(metadata)}**（不是恒 true），全库覆写 {@code blocksFluids(boolean[],int)} 共 **14 处**：
 * <ul>
 *   <li>**常量 true（12 个类）**：{@code amx}（压力板族，子类 {@code apw}/{@code arq}）、{@code amy}（铁轨族，
 *       {@code anu}/{@code apv}/{@code aqa}）、{@code anf}（按钮族，{@code aqr}/{@code arr}）、{@code aog}(107 栅栏门)、
 *       {@code apb}(69 拉杆)、{@code aps}(90 传送门)、{@code aqe}(83 甘蔗)、{@code aqj}(63/68 告示牌)、
 *       {@code aqw}(119 末地传送门)、{@code ark}(131 绊线钩)、{@code aro}(111 睡莲)
 *       ⇒ 继承传播后共 **18 个 R196 id**：27,28,63,66,68,69,70,72,77,83,90,107,111,119,131,143,147,148；</li>
 *   <li>**常量 false**：{@code aoj}（花盆族：140 flowerPot、**248** flowerPotMulti）；</li>
 *   <li>**状态相关**：{@code arf}(78 雪层) = {@code getDepth(metadata) > 5}（注意与 {@code isSolid} 的 {@code > 1} **不同**）。</li>
 * </ul>
 *
 * <p><b>为什么必须显式建表</b>：现代两个候选谓词都不等价 —— {@code BlockState.liquid()} 只排液体；
 * {@code isCollisionShapeFullBlock} 只认整方块。R196 语义下**压力板/铁轨/按钮/拉杆/告示牌/传送门/甘蔗/睡莲/
 * 绊线钩在 {@code isSolid=false} 的同时仍然 `blocksFluids=true`**（熔岩/水流不冲入），
 * 而**花盆 {@code isSolid=true} 却 `blocksFluids=false`**（流体可流过）⇒ 用整方块判定的旧实现两向都有偏差。
 *
 * <p>承载方式与 {@link MiteBlockSolidity} 同构：显式端口 id 列表（由
 * `data/mite/reference/port_to_r196_ids.tsv` 的 block 行机械导出）+ 运行时 {@code BuiltInRegistries.BLOCK}
 * 逐个解析、缺失即跳过。
 *
 * <p><b>登记</b>：① {@code MiteBlockProperties.blocksFluids}（工单 #35 参考数据 dump 层）仍保留
 * 「基类默认式 = 有碰撞体积」表述，未改（改动会牵动 `R196ReferenceDumpCheck`）；② {@code arf}
 * {@code getDepth} ↔ 现代 {@code SnowLayerBlock.LAYERS} 的换算沿用 {@link MiteBlockSolidity} 既有口径。
 */
public final class MiteBlockFluids {
	private MiteBlockFluids() {
	}

	/** canonical 覆写链为**常量 true** 的 R196 id（含继承传播），共 **19** 个。 */
	private static final int[] FLUID_BLOCKING_R196_IDS = {
			27, 28, 63, 66, 68, 69, 70, 72, 77, 83, 90, 107, 111, 119, 131, 143, 147, 148, 157,
	};

	/** 上述 id 对应的端口方块 id（由 `port_to_r196_ids.tsv` block 行机械导出；不存在者在运行时跳过）。 */
	private static final String[] FLUID_BLOCKING_PORT_IDS = {
			"minecraft:activator_rail",
			"minecraft:button", "minecraft:detector_rail", "minecraft:end_portal", "minecraft:fence_gate", "minecraft:golden_rail", "minecraft:heavy_weighted_pressure_plate", "minecraft:lever", "minecraft:light_weighted_pressure_plate",
			"minecraft:lily_pad", "minecraft:nether_portal", "minecraft:oak_button", "minecraft:oak_fence_gate", "minecraft:oak_pressure_plate", "minecraft:oak_sign", "minecraft:oak_wall_sign", "minecraft:portal",
			"minecraft:powered_rail", "minecraft:pressure_plate", "minecraft:rail", "minecraft:rail_detector", "minecraft:rail_golden", "minecraft:rail_normal", "minecraft:reeds", "minecraft:sign",
			"minecraft:stone_button", "minecraft:stone_pressure_plate", "minecraft:sugar_cane", "minecraft:trip_wire_source", "minecraft:tripwire_hook", "minecraft:waterlily", "minecraft:weighted_plate_heavy", "minecraft:weighted_plate_light",
			"mite:button", "mite:activator_rail", "mite:detector_rail", "mite:fence_gate", "mite:golden_rail", "mite:lever", "mite:portal", "mite:pressure_plate", "mite:rail",
			"mite:rail_detector", "mite:rail_golden", "mite:rail_normal", "mite:reeds", "mite:sign", "mite:trip_wire_source", "mite:waterlily", "mite:weighted_plate_heavy",
			"mite:weighted_plate_light",
	};
	/** canonical {@code aoj}（花盆族）覆写为**常量 false**：id 140 flowerPot、248 flowerPotMulti。 */
	private static final int[] NON_FLUID_BLOCKING_R196_IDS = {140, 248};

	private static final String[] NON_FLUID_BLOCKING_PORT_IDS = {
			"minecraft:flower_pot", "minecraft:flower_pot_multi", "mite:flower_pot", "mite:flower_pot_multi",
	};

	private static Set<Block> fluidBlocking;
	private static Set<Block> nonFluidBlocking;
	private static boolean initialized;

	private static synchronized void init() {
		if (initialized) {
			return;
		}

		initialized = true;
		Set<Block> blocking = new HashSet<>();
		Set<Block> nonBlocking = new HashSet<>();

		for (String id : FLUID_BLOCKING_PORT_IDS) {
			try {
				BuiltInRegistries.BLOCK.get(Identifier.parse(id)).ifPresent(ref -> blocking.add(ref.value()));
			} catch (RuntimeException ignored) {
				// 别名/非法 id ⇒ 跳过（canonical 无对应方块）
			}
		}

		for (String id : NON_FLUID_BLOCKING_PORT_IDS) {
			try {
				BuiltInRegistries.BLOCK.get(Identifier.parse(id)).ifPresent(ref -> nonBlocking.add(ref.value()));
			} catch (RuntimeException ignored) {
				// 同上
			}
		}

		fluidBlocking = blocking;
		nonFluidBlocking = nonBlocking;
	}

	/**
	 * canonical {@code block.blocksFluids(metadata)}（含 {@code always_/never_blocks_fluids} 派生）：
	 * 覆写为 true 者恒 true；花盆族恒 false；雪层按 {@code getDepth > 5}；其余回落到
	 * {@link MiteBlockSolidity#isSolid}（基类默认 {@code isSolid}）。
	 */
	public static boolean blocksFluids(BlockState state) {
		if (state == null) {
			return true;
		}

		Block block = state.getBlock();

		// canonical arf:206-208（id78 雪层）= getDepth(metadata) > 5（现代 LAYERS 1..8）。
		if (block instanceof SnowLayerBlock) {
			return state.getValue(SnowLayerBlock.LAYERS) > 5;
		}

		init();

		if (fluidBlocking.contains(block)) {
			return true;
		}

		if (nonFluidBlocking.contains(block)) {
			return false;
		}

		return MiteBlockSolidity.isSolid(state);
	}

	/** 供守卫/自检：已解析到的「恒阻挡流体」方块数（未初始化时先初始化）。 */
	public static int resolvedBlockingCount() {
		init();
		return fluidBlocking.size();
	}

	/** 供守卫/自检：canonical 恒阻挡流体的 R196 id 列表长度。 */
	public static int canonicalBlockingIdCount() {
		return FLUID_BLOCKING_R196_IDS.length;
	}

	/** 供守卫/自检：canonical 恒不阻挡流体的 R196 id 列表长度。 */
	public static int canonicalNonBlockingIdCount() {
		return NON_FLUID_BLOCKING_R196_IDS.length;
	}
}
