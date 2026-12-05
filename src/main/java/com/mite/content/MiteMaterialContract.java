package com.mite.content;

import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * S1-063 湖体材质契约：canonical {@code akc} 材料语义（{@code a()}=isSolid 默认 true、{@code d()}=is_liquid；
 * {@code aka}空气/火、{@code akb}水熔岩、{@code ajz}植物雪层电路地毯藤、{@code akf}传送门 → false）的
 * **显式、带来源** 现代方块分类。**无游戏依赖**：输入为方块注册名（{@code namespace:path}），供生产 adapter 与纯 Java 探针共用。
 *
 * <p><b>2026-10-15（A 窗，C 窗审计出项）修正</b>：本类**不再是事实源** —— 上面几张 id 集仅作**历史枚举/无注册表环境的回退**；
 * 未命中的注册名一律交 {@link #classifyByRegistry(String)}（真实 {@code BuiltInRegistries.BLOCK} + {@link MiteBlockSolidity}
 * = R196 {@code aqz.isSolid} 的唯一正确映射）。⇒ 本类因此**带上 Minecraft 类依赖**（`BuiltInRegistries`/`Identifier`/`BlockState`）；
 * 需要**纯 Java**（无游戏依赖）的离线探针请用既有快照副本 `reference/single-port/validation/s1-063-material/**`，
 * 或只调用历史枚举语义（此时未命中项返回 `UNKNOWN`，**不代表"实心"**）。
 *
 * <p>来源分离：{@code *_CANONICAL} 有 canonical 原类依据；{@code *_APPROX} 现代独有/扩展（近似同材料，
 * 不冒称原版）；{@code UNKNOWN} 未枚举**且注册表不可判定**的注册名（行为近似实体，{@code isCanonical()==false}）。不用裸后缀归类。
 *
 * <p>已核原类：{@code akc.k=ajz(plants)}(蒲公英 aqz.ai→ane、可可 aqz.bU→anm；其余现代单格花未证逐项原种对应 → APPROX)、
 * {@code akc.r=ajz(carpet)}(aqz.cC→aru)、{@code akc.D=akf}(传送门 aps:12)、{@code akc.q=ajz(circuits)}(火把 aqz.av→arg)、
 * {@code akc.l=ajz(vine)}、{@code akc.x=ajz(snow)}(aqz.aX)、{@code akc.a=aka}(空气/火)。
 */
/*
 * O-041 行级定裁（canonical 依据）：本表 154 处 minecraft: id 中 **98 处在派生 canonical 映射内**
 * （data/mite/reference/port_to_r196_ids.tsv）⇒ 结论 same ⇒ **只补注释、不改逻辑**；
 * **56 处不在映射内**（deepslate/1.16+ 家族、mangrove/cherry/pale_oak、tuff/calcite/dripstone/basalt/blackstone、
 * mud/packed_mud、soul_fire/soul_torch、kelp/seagrass/bamboo 等 modern-only 方块）⇒ 结论 missing/unknown ⇒ 处置=**登记**
 * （见 reviews/reports-20261016/G1-041-report.md §3；删除需逐行确认调用点，禁凭感觉删）。
 */public final class MiteMaterialContract {
	/** 分类：材料行为 + 来源。 */
	public enum Cat {
		SOLID_CANONICAL, SOLID_APPROX, NON_SOLID_CANONICAL, NON_SOLID_APPROX, LIQUID, UNKNOWN;

		public boolean isSolid() {
			return this == SOLID_CANONICAL || this == SOLID_APPROX || this == UNKNOWN;
		}

		public boolean isLiquid() {
			return this == LIQUID;
		}

		public boolean isCanonical() {
			return this == SOLID_CANONICAL || this == NON_SOLID_CANONICAL || this == LIQUID;
		}
	}

	private MiteMaterialContract() {
	}

	private static final Set<String> LIQUID = Set.of("minecraft:water", "minecraft:lava");

	/** 已证 canonical {@code aka}/{@code ajz}/{@code akf}（含火把 aqz.av→akc.q、花 aqz.ai→akc.k、可可 aqz.bU→akc.k、
	 * 地毯 aqz.cC→akc.r、雪层 aqz.aX、藤 akc.l、传送门 aps→akc.D）。 */
	private static final Set<String> NON_SOLID_CANONICAL = Set.of(
			"minecraft:air", "minecraft:cave_air", "minecraft:void_air", "minecraft:fire",
			"minecraft:torch", "minecraft:wall_torch", "minecraft:redstone_torch", "minecraft:redstone_wall_torch",
			"minecraft:redstone_wire", "minecraft:repeater", "minecraft:comparator", "minecraft:lever",
			"minecraft:tripwire", "minecraft:tripwire_hook",
			"minecraft:vine", "minecraft:snow", "minecraft:sugar_cane",
			"minecraft:short_grass", "minecraft:fern", "minecraft:dead_bush",
			"minecraft:wheat", "minecraft:carrots", "minecraft:potatoes",
			"minecraft:brown_mushroom", "minecraft:red_mushroom",
			"minecraft:oak_sapling", "minecraft:spruce_sapling", "minecraft:birch_sapling", "minecraft:jungle_sapling",
			"minecraft:cocoa",
			"minecraft:nether_portal",
			"minecraft:white_carpet", "minecraft:orange_carpet", "minecraft:magenta_carpet", "minecraft:light_blue_carpet",
			"minecraft:yellow_carpet", "minecraft:lime_carpet", "minecraft:pink_carpet", "minecraft:gray_carpet",
			"minecraft:light_gray_carpet", "minecraft:cyan_carpet", "minecraft:purple_carpet", "minecraft:blue_carpet",
			"minecraft:brown_carpet", "minecraft:green_carpet", "minecraft:red_carpet", "minecraft:black_carpet");

	/** 现代独有/未证非实体（近似 ajz/aka；不冒称 canonical；含未证双高植物与 1.7+/1.9+ 内容）。 */
	private static final Set<String> NON_SOLID_APPROX = Set.of(
			"minecraft:soul_fire", "minecraft:soul_torch", "minecraft:soul_wall_torch",
			"minecraft:kelp", "minecraft:kelp_plant", "minecraft:seagrass", "minecraft:tall_seagrass",
			"minecraft:bamboo", "minecraft:mangrove_propagule", "minecraft:sweet_berry_bush",
			"minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:attached_melon_stem", "minecraft:attached_pumpkin_stem",
			"minecraft:acacia_sapling", "minecraft:dark_oak_sapling", "minecraft:cherry_sapling", "minecraft:pale_oak_sapling",
			"minecraft:tall_grass", "minecraft:large_fern", "minecraft:beetroots",
			// 2026-10-15 A 窗（GM §3「一律移除」）：**全部** vanilla 花 id（poppy/blue_orchid/azure_bluet/*tulip/
			// oxeye_daisy/cornflower/lily_of_the_valley/wither_rose/sunflower/lilac/rose_bush/peony/pink_petals/
			// torchflower/pitcher_plant/closed_eyeblossom/open_eyeblossom）已移除 —— R196 无独立 vanilla 花 id，
			// 忠实载体 = `mite:flower_*` ⇒ 本枚举集**不再列任何 vanilla 花**（防死引用；守卫 R196NoRemovedVanillaRefCheck）。
			"minecraft:end_portal", "minecraft:end_gateway");

	/** 已证 canonical {@code akc} 默认（isSolid=true）现代等价（石/土/矿/原木/树叶/冰/玻璃/台阶，含端口 MITE 矿石注册名）。 */
	private static final Set<String> SOLID_CANONICAL = Set.of(
			"minecraft:stone", "minecraft:cobblestone", "minecraft:dirt", "minecraft:grass_block", "minecraft:mycelium",
			"minecraft:gravel", "minecraft:sand", "minecraft:sandstone", "minecraft:clay", "minecraft:ice",
			"minecraft:snow_block", "minecraft:glass", "minecraft:obsidian",
			"minecraft:coal_ore", "minecraft:iron_ore", "minecraft:gold_ore", "minecraft:redstone_ore",
			"minecraft:diamond_ore", "minecraft:lapis_ore", "minecraft:infested_stone",
			"minecraft:oak_log", "minecraft:spruce_log", "minecraft:birch_log", "minecraft:jungle_log",
			"minecraft:oak_leaves", "minecraft:spruce_leaves", "minecraft:birch_leaves", "minecraft:jungle_leaves",
			"minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:jungle_planks",
			"minecraft:stone_slab", "minecraft:cobblestone_slab", "minecraft:sandstone_slab",
			"minecraft:oak_slab", "minecraft:spruce_slab", "minecraft:birch_slab", "minecraft:jungle_slab",
			"minecraft:stone_stairs", "minecraft:cobblestone_stairs", "minecraft:sandstone_stairs",
			"minecraft:oak_stairs", "minecraft:spruce_stairs", "minecraft:birch_stairs", "minecraft:jungle_stairs",
			"mite:copper_ore", "mite:silver_ore", "mite:mithril_ore", "mite:adamantium_ore");

	/** 现代独有/扩展地形与原版对应，或未证来源（近似 akc 实体；不冒称 canonical）。 */
	private static final Set<String> SOLID_APPROX = Set.of(
			"minecraft:coarse_dirt", "minecraft:podzol", "minecraft:red_sand", "minecraft:packed_ice", "minecraft:blue_ice",
			"minecraft:deepslate", "minecraft:tuff", "minecraft:calcite", "minecraft:andesite", "minecraft:diorite",
			"minecraft:granite", "minecraft:mud", "minecraft:packed_mud", "minecraft:copper_ore",
			"minecraft:deepslate_coal_ore", "minecraft:deepslate_iron_ore", "minecraft:deepslate_copper_ore",
			"minecraft:deepslate_gold_ore", "minecraft:deepslate_redstone_ore", "minecraft:deepslate_diamond_ore",
			"minecraft:deepslate_lapis_ore",
			"minecraft:acacia_log", "minecraft:dark_oak_log", "minecraft:mangrove_log", "minecraft:cherry_log",
			"minecraft:pale_oak_log",
			"minecraft:acacia_planks", "minecraft:dark_oak_planks", "minecraft:mangrove_planks", "minecraft:cherry_planks",
			"minecraft:pale_oak_planks",
			"minecraft:acacia_leaves", "minecraft:dark_oak_leaves", "minecraft:mangrove_leaves", "minecraft:cherry_leaves",
			"minecraft:pale_oak_leaves",
			"mite:nether_gold_ore");

	public static Cat classify(String id) {
		if (id == null || id.isEmpty()) {
			return Cat.UNKNOWN;
		}

		if (LIQUID.contains(id)) {
			return Cat.LIQUID;
		}

		if (NON_SOLID_CANONICAL.contains(id)) {
			return Cat.NON_SOLID_CANONICAL;
		}

		if (NON_SOLID_APPROX.contains(id)) {
			return Cat.NON_SOLID_APPROX;
		}

		if (SOLID_CANONICAL.contains(id)) {
			return Cat.SOLID_CANONICAL;
		}

		if (SOLID_APPROX.contains(id)) {
			return Cat.SOLID_APPROX;
		}

		// 单一事实源（2026-10-15 A 窗，C 窗审计出项）：手写表**只作历史枚举**，
		// 未枚举注册名一律交「真实注册表 + R196 `aqz.isSolid` 端口映射」判定
		// （{@link MiteBlockSolidity}；其表由 `port_to_r196_ids.tsv` block 行机械导出 + 运行时逐个解析，
		// canonical 覆写 22 处 / 非实心 id 50 个，含 `mite:onions*`/`mite:witherwood`/`mite:flower_*`/
		// `minecraft:nether_wart` 等**真实注册名**）。旧表缺真实名 ⇒ 曾落 UNKNOWN（`isSolid()==true`）与 R196 相反。
		Cat fromRegistry = classifyByRegistry(id);

		if (fromRegistry != null) {
			return fromRegistry;
		}

		return Cat.UNKNOWN;
	}

	/**
	 * 真实注册表路径（**事实源**）：id → 方块 → {@link MiteBlockSolidity#isSolid(BlockState)}。
	 *
	 * <p>返回 {@code null} 表示"本环境无法判定"（未 bootstrap / 纯 Java 探针 / id 非法 / 无此注册名），
	 * 由调用方决定回退（当前实现回退到上面的历史枚举集，最后 UNKNOWN）—— **不静默当作实心**。
	 */
	private static Cat classifyByRegistry(String id) {
		Identifier key;

		try {
			key = Identifier.parse(id);
		} catch (RuntimeException e) {
			return null;
		}

		try {
			// 26.3 `Registry.get(Identifier)` 返回 `Optional<Holder.Reference<Block>>`（非 Optional<Block>）⇒ 取 ref.value()。
			Block block = BuiltInRegistries.BLOCK.get(key).map(ref -> ref.value()).orElse(null);

			if (block == null) {
				return null;
			}

			BlockState state = block.defaultBlockState();

			// 流体（水/岩浆，含流动与含水方块）→ LIQUID；其余按 R196 实心/非实心（植物/电路/门/雪层/告示牌…）
			if (block instanceof net.minecraft.world.level.block.LiquidBlock || !state.getFluidState().isEmpty()) {
				return Cat.LIQUID;
			}

			return MiteBlockSolidity.isSolid(state) ? Cat.SOLID_CANONICAL : Cat.NON_SOLID_CANONICAL;
		} catch (RuntimeException e) {
			// 注册表未冻结/bootstrap 中 ⇒ 不可判定
			return null;
		}
	}
}
