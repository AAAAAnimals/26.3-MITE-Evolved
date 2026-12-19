package com.mite.content;

import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 合成难度。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code RecipeHelper.addRecipe:12-65}：配方难度 = **Σ 各组分** 的 {@code getCraftingDifficultyAsComponent}。</li>
 *   <li>{@code yc.setCraftingDifficultyAsComponent} 逐物品显式值；{@code ItemIngot.getCraftingDifficultyAsComponent}
 *       = {@code material.durability × 100}；{@code ItemNugget} = 锭/9；{@code ItemRock} = {@code material.durability × (quartz?225:100)}；
 *       {@code ItemShard} = 岩石/({@code flint?4:9})；{@code ItemBowl/ItemCoin/xx/yw/...} = 25；{@code ItemBrick} = 100。</li>
 *   <li>{@code ItemBlock.getCraftingDifficultyAsComponent:199-207}（R196 方块物品）：取
 *       {@code aqz.getCraftingDifficultyAsComponent:1883-1886} = {@code getBlockHardness(metadata) × 100}，
 *       硬度 < 0（不可破坏）时返回 -1 并回退物品级显式值。</li>
 *   <li>{@code yc.getLowestCraftingDifficultyToProduce:1364-1382}：min over 参与判定配方的 {@code difficulty/产出数}；
 *       {@code aaf.checkRecipe:150-163} 对含 rusted_iron 的未定值物品从铜同级 peer 复制。</li>
 * </ul>
 *
 * <p><b>2026-10-14 更新（C3 阻塞解除）</b>：R196 运行期全量 dump（{@code getLowestCraftingDifficultyToProduce}）
 * 已由统筹产出并随包发货（{@code /data/mite/r196_lowest_crafting_difficulty.txt}，667 行），
 * 经 {@code port_to_r196_ids.tsv}（R196 共享 id 空间）对齐到端口 id。{@link #componentDifficulty} 的
 * 未列条目由「返回 -1」改为「取该 dump 精确值」——对应 {@code RecipeHelper.addRecipe:24-29} /
 * {@code aaf.checkRecipe:178-186} 的 {@code getCraftingDifficultyAsComponent < 0 → getLowestCraftingDifficultyToProduce()}。
 * <p>登记：①产出数 >1 时 R196 的 per-unit 折算未在配方难度处应用（端口在 {@code getLowestCraftingDifficultyToProduce}
 * 语义处使用）；②dump 为「类初始化下的真实计算值」，**未游戏验证**。
 */
public final class MiteCraftingDifficulty {
	private MiteCraftingDifficulty() {
	}

	/** 仅登记 R196 反编译中显式 {@code setDifficulty}/{@code scaleDifficulty} 的条目（保留兼容）。
	 * <p><b>注意</b>：{@link #get} 当前**无调用方**（端口难度走 Σ 组分模型，见类注释登记①）；键名与端口注册名对齐（此前 {@code minecraft:flint_knife} 与实际 {@code mite:flint_knife} 不符）。 */
	private static final Map<String, Float> DIFFICULTY = Map.ofEntries(
			Map.entry("mite:sinew_from_leather", 50.0F),
			Map.entry("mite:flint_knife", 25.0F),
			Map.entry("mite:wood_cudgel", 8.0F));

	/** R196 显式 {@code setCraftingDifficultyAsComponent}（端口物品 id → 值）。 */
	private static final Map<String, Float> COMPONENT_DIFFICULTY = Map.ofEntries(
			Map.entry("minecraft:stick", 25.0F),
			Map.entry("minecraft:string", 25.0F),
			Map.entry("minecraft:feather", 25.0F),
			Map.entry("minecraft:gunpowder", 25.0F),
			Map.entry("minecraft:wheat", 25.0F),
			Map.entry("minecraft:leather", 100.0F),
			Map.entry("minecraft:clay_ball", 25.0F),
			Map.entry("minecraft:sugar_cane", 100.0F),
			Map.entry("minecraft:paper", 25.0F),
			Map.entry("minecraft:glowstone_dust", 25.0F),
			Map.entry("minecraft:bone", 100.0F),
			Map.entry("minecraft:blaze_rod", 200.0F),
			Map.entry("minecraft:blaze_powder", 25.0F),
			Map.entry("minecraft:nether_star", 100.0F),
			Map.entry("minecraft:nether_brick", 100.0F), // ItemBrick
			Map.entry("mite:sinew", 25.0F),
			Map.entry("mite:flour", 25.0F),
			Map.entry("mite:bowl", 25.0F), // ItemBowl
			// ItemBowl 构造器（ItemBowl.java:4）对所有碗设 setCraftingDifficultyAsComponent(25.0F)
			Map.entry("mite:bowl_milk", 25.0F),
			Map.entry("mite:bowl_water", 25.0F),
			// ItemCoin 25
			Map.entry("mite:copper_coin", 25.0F),
			Map.entry("mite:silver_coin", 25.0F),
			Map.entry("mite:gold_coin", 25.0F),
			// —— 2026-10-12 全量核对 R196 `setCraftingDifficultyAsComponent` 显式调用（见注释出处）——
			Map.entry("minecraft:coal", 25.0F), // wt
			Map.entry("minecraft:egg", 25.0F), // xm（extends xx）
			Map.entry("minecraft:ender_pearl", 100.0F), // xq
			Map.entry("minecraft:experience_bottle", 25.0F), // xr
			Map.entry("minecraft:redstone", 25.0F), // ys
			// R196 ``xl``（青金石）组件 25（SF-0048）；``wv``（已填地图）组件 100（八纸扩图 300 之基）
			Map.entry("minecraft:lapis_lazuli", 25.0F),
			Map.entry("minecraft:filled_map", 100.0F),
			Map.entry("minecraft:snowball", 25.0F), // zd
			Map.entry("minecraft:milk_bucket", 100.0F), // yi（ItemVessel milk）
			Map.entry("minecraft:bucket", 25.0F), // wr（ItemVessel）
			Map.entry("minecraft:water_bucket", 25.0F),
			Map.entry("minecraft:lava_bucket", 25.0F),
			// GD-8: 原版 `minecraft:bowl` 同名物已移除 ⇒ 其配方难度由上方既有 `mite:bowl` 条目（25.0F）承载；
			// 此处**不得**再列 `mite:bowl`（`Map.ofEntries` 同 map 内重复键 ⇒ class-init IllegalArgumentException ⇒ 服务器 tick 崩）。
			Map.entry("minecraft:brick", 100.0F), // ItemBrick
			Map.entry("minecraft:slime_ball", 100.0F), // ItemGelatinousSphere
			// ItemGelatinousSphere.java:4,12-16: all five subtype components cost 100.0F.
			Map.entry("mite:gelatinous_sphere_green", 100.0F),
			Map.entry("mite:gelatinous_sphere_ochre", 100.0F),
			Map.entry("mite:gelatinous_sphere_crimson", 100.0F),
			Map.entry("mite:gelatinous_sphere_gray", 100.0F),
			Map.entry("mite:gelatinous_sphere_black", 100.0F),
			Map.entry("mite:bottle_of_disenchanting", 25.0F), // ItemBottleOfDisenchanting
			Map.entry("minecraft:black_dye", 25.0F), // xl（16 色染料）
			Map.entry("minecraft:red_dye", 25.0F),
			Map.entry("minecraft:green_dye", 25.0F),
			Map.entry("minecraft:brown_dye", 25.0F),
			Map.entry("minecraft:blue_dye", 25.0F),
			Map.entry("minecraft:purple_dye", 25.0F),
			Map.entry("minecraft:cyan_dye", 25.0F),
			Map.entry("minecraft:light_gray_dye", 25.0F),
			Map.entry("minecraft:gray_dye", 25.0F),
			Map.entry("minecraft:pink_dye", 25.0F),
			Map.entry("minecraft:lime_dye", 25.0F),
			Map.entry("minecraft:yellow_dye", 25.0F),
			Map.entry("minecraft:light_blue_dye", 25.0F),
			Map.entry("minecraft:magenta_dye", 25.0F),
			Map.entry("minecraft:orange_dye", 25.0F),
			Map.entry("minecraft:white_dye", 25.0F),
			Map.entry("minecraft:bone_meal", 25.0F), // xl:35, subtype WHITE
			// —— 2026-10-14 C4 金属桶族（wr:14 setCraftingDifficultyAsComponent(25F)：空/水/岩浆/石；
			//    yi:8 = 100F：牛奶）——
			Map.entry("mite:bucket_copper", 25.0F),
			Map.entry("mite:bucket_copper_water", 25.0F),
			Map.entry("mite:bucket_copper_lava", 25.0F),
			Map.entry("mite:bucket_copper_stone", 25.0F),
			Map.entry("mite:bucket_copper_milk", 100.0F),
			Map.entry("mite:bucket_silver", 25.0F),
			Map.entry("mite:bucket_silver_water", 25.0F),
			Map.entry("mite:bucket_silver_lava", 25.0F),
			Map.entry("mite:bucket_silver_stone", 25.0F),
			Map.entry("mite:bucket_silver_milk", 100.0F),
			Map.entry("mite:bucket_gold", 25.0F),
			Map.entry("mite:bucket_gold_water", 25.0F),
			Map.entry("mite:bucket_gold_lava", 25.0F),
			Map.entry("mite:bucket_gold_stone", 25.0F),
			Map.entry("mite:bucket_gold_milk", 100.0F),
			Map.entry("mite:bucket_mithril", 25.0F),
			Map.entry("mite:bucket_mithril_water", 25.0F),
			Map.entry("mite:bucket_mithril_lava", 25.0F),
			Map.entry("mite:bucket_mithril_stone", 25.0F),
			Map.entry("mite:bucket_mithril_milk", 100.0F),
			Map.entry("mite:bucket_adamantium", 25.0F),
			Map.entry("mite:bucket_adamantium_water", 25.0F),
			Map.entry("mite:bucket_adamantium_lava", 25.0F),
			Map.entry("mite:bucket_adamantium_stone", 25.0F),
			Map.entry("mite:bucket_adamantium_milk", 100.0F),
			Map.entry("mite:bucket_iron_stone", 25.0F),
			// C4 附带修正（原缺口）：古金属桶亦为 wr:14/yi:8，此前未列 ⇒ 补 25/100。
			Map.entry("mite:bucket_ancient_metal", 25.0F),
			Map.entry("mite:bucket_ancient_metal_water", 25.0F),
			Map.entry("mite:bucket_ancient_metal_lava", 25.0F),
			Map.entry("mite:bucket_ancient_metal_stone", 25.0F),
			Map.entry("mite:bucket_ancient_metal_milk", 100.0F),
			// R196 recipe_components: Item[49] 黑曜石 component difficulty = 240（端口公式给 200，黑曜石工具因此差 4x40）
			Map.entry("minecraft:obsidian", 240.0F),
			// ——— FS-CRAFT-01（2026-10-22）：R196 `r196-recipe_components` dump 的逐项值 ———
			// Item[322][0] 金苹果 = 25；Item[263][1] 木炭 = 25；Item[353] 糖 = 25；Item[295] 小麦种子 = 25；
			// Item[1183] 奶酪 / [1185] 面团 / [1186] 巧克力 = 25；
			// Item[1220/1221/1222] 铜/银/金币已在表内，[1277/1278/1279] 古代金属/秘银/艾德曼币补 25。
			Map.entry("minecraft:golden_apple", 25.0F),
			Map.entry("minecraft:charcoal", 25.0F),
			Map.entry("minecraft:sugar", 25.0F),
			Map.entry("minecraft:wheat_seeds", 25.0F),
			Map.entry("mite:cheese", 25.0F),
			Map.entry("mite:dough", 25.0F),
			Map.entry("mite:chocolate", 25.0F),
			Map.entry("mite:ancient_metal_coin", 25.0F),
			Map.entry("mite:mithril_coin", 25.0F),
			Map.entry("mite:adamantium_coin", 25.0F));

	/** R196 {@code EnumEquipmentMaterial.durability}（材质名 → 耐久），供锭/岩/粒/碎片公式。 */
	private static final Map<String, Float> MATERIAL_DURABILITY = Map.ofEntries(
			Map.entry("leather", 1.0F),
			Map.entry("wood", 0.5F),
			Map.entry("flint", 1.0F),
			Map.entry("obsidian", 2.0F),
			Map.entry("rusted_iron", 4.0F),
			Map.entry("copper", 4.0F),
			Map.entry("silver", 4.0F),
			Map.entry("gold", 4.0F),
			Map.entry("iron", 8.0F),
			Map.entry("ancient_metal", 16.0F),
			Map.entry("mithril", 64.0F),
			Map.entry("adamantium", 256.0F),
			Map.entry("netherrack", 4.0F),
			Map.entry("glass", 2.0F),
			Map.entry("quartz", 4.0F),
			Map.entry("emerald", 8.0F),
			Map.entry("diamond", 16.0F));

	/** R196 {@code aph} 方块族（{@code aph.java:1-15} + {@code apu extends aph}）的材质名：组分 = 耐久×100×9。 */
	private static final java.util.Set<String> APH_BLOCK_MATERIALS = java.util.Set.of(
			"iron", "gold", "diamond", "emerald", "copper", "silver", "mithril", "adamantium", "ancient_metal",
			"redstone");

	/** R196 {@code yc.getLowestCraftingDifficultyToProduce} 的旧按配方 id 表（保留兼容）。 */
	public static float get(String recipeId) {
		return recipeId == null ? 0.0F : DIFFICULTY.getOrDefault(recipeId, 0.0F);
	}

	/** 端口 item id → R196 运行期 {@code getLowestCraftingDifficultyToProduce}（惰性构建，见 {@link #lowestByPortId}）。 */
	private static volatile Map<String, Float> LOWEST_BY_PORT;

	/**
	 * 由 R196 运行期全量 dump（{@code /data/mite/r196_lowest_crafting_difficulty.txt}，格式
	 * {@code Item[<r196Id>] <name> <value>}，{@code MAX} = 无值）与 {@code port_to_r196_ids.tsv}
	 * （{@code port_id \t kind \t r196_id ...}）对齐，构建端口 id → 精确值映射。
	 *
	 * <p><b>登记</b>：R196 id 为**共享 id 空间**（方块 1..255、物品随其后），故按 {@code port_to_r196_ids.tsv}
	 * 的 {@code r196_id} 列对齐，不按端口 id 直接混用；同端口 id 多候选取 tsv 已去重（R1&gt;R2&gt;R3&gt;R4）首行。
	 */
	private static Map<String, Float> lowestByPortId() {
		Map<String, Float> cached = LOWEST_BY_PORT;

		if (cached != null) {
			return cached;
		}

		synchronized (MiteCraftingDifficulty.class) {
			if (LOWEST_BY_PORT != null) {
				return LOWEST_BY_PORT;
			}

			Map<Integer, Float> byR196 = new java.util.HashMap<>();
			readResourceLines("/data/mite/r196_lowest_crafting_difficulty.txt", line -> {
				int close = line.indexOf(']');

				if (!line.startsWith("Item[") || close < 0) {
					return;
				}

				int id;
				try {
					id = Integer.parseInt(line.substring(5, close));
				} catch (NumberFormatException e) {
					return;
				}

				String rest = line.substring(close + 1).trim();
				int sp = rest.lastIndexOf(' ');

				if (sp < 0) {
					return;
				}

				String value = rest.substring(sp + 1).trim();

				if ("MAX".equals(value)) {
					return; // Float.MAX_VALUE → 无值（R196 告警/peer）
				}

				try {
					byR196.put(id, Float.parseFloat(value));
				} catch (NumberFormatException e) {
					// 跳过异常行
				}
			});

			Map<String, Float> byPort = new java.util.HashMap<>();
			readResourceLines("/data/mite/reference/port_to_r196_ids.tsv", line -> {
				if (line.isEmpty() || line.charAt(0) == '#') {
					return;
				}

				String[] parts = line.split("\t", -1);

				if (parts.length < 3) {
					return;
				}

				int r196;
				try {
					r196 = Integer.parseInt(parts[2].trim());
				} catch (NumberFormatException e) {
					return;
				}

				// R196 共享 id 空间：方块 1..255 用原 id；**物品 = 构造参数 + 256**（`yc(id)` → dump `Item[id+256]`，
				// 如 yc.F=stick(24) → Item[280]、yc.ingotCopper(706) → Item[962]）。故 item 行须加 256。
				if ("item".equals(parts[1].trim())) {
					r196 += 256;
				}

				Float value = byR196.get(r196);

				if (value != null && value > 0.0F) {
					byPort.putIfAbsent(parts[0], value);
				}
			});

			LOWEST_BY_PORT = byPort;
			return byPort;
		}
	}

	private static void readResourceLines(String path, java.util.function.Consumer<String> sink) {
		// OPT-26: shared read-once cache (same lines, same order, empty lines skipped as before).
		for (String line : MiteReferenceTables.lines(path)) {
			if (!line.isEmpty()) {
				sink.accept(line);
			}
		}
	}

	/** R196 组分难度；未列入者返回 -1（对应 R196 的未定值告警）。 */
	public static float componentDifficulty(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0.0F;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return -1.0F;
		}

		String full = id.toString();

		// R196 ItemBlock.getCraftingDifficultyAsComponent（zh.java:199-207）：
		//   float difficulty = getBlock().getCraftingDifficultyAsComponent(metadata);
		//   return difficulty < 0.0F ? super.getCraftingDifficultyAsComponent(stack) : difficulty;
		// 其中 aqz.getCraftingDifficultyAsComponent（aqz.java:1883-1886）：
		//   float hardness = getBlockHardness(metadata); return hardness < 0.0F ? -1.0F : hardness * 100.0F;
		// 方块分支优先于物品级显式值（super 只在硬度 < 0 时兜底）。
		// R196 ``ys``（红石粉）是**普通物品**（组件 25，ys.java:2-5）；现代它是 ``redstone_wire`` 的 BlockItem，
		// 若走下面的方块分支会得到「导线硬度 0 × 100 = 0」⇒ 必须在方块分支前短路（SF-0047）。
		if ("minecraft:redstone".equals(full)) {
			return 25.0F;
		}
		// zi extends Item, unlike the host sugar-cane BlockItem; yc.aL explicitly costs 100.
		if ("minecraft:sugar_cane".equals(full)) return 100.0F;

		if (stack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem) {
			net.minecraft.world.level.block.Block block = blockItem.getBlock();
			net.minecraft.resources.Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
			String blockPath = blockId == null ? "" : blockId.getPath();

			// R196 apz.java:93-94（石英块 3 子型）：ItemRock.getCraftingDifficultyAsComponent(quartz) * 4
			// = (4 × 225) × 4 = **3600**（≠ 硬度 0.8×100）。
			if ("quartz_block".equals(blockPath) || "chiseled_quartz_block".equals(blockPath)
					|| "quartz_pillar".equals(blockPath)) {
				return 3600.0F;
			}

			// R196 aph.java:10-15（铁/金/钻石/绿宝石/铜/银/秘银/艾德曼/古代金属/红石块，含 apu extends aph）：
			//   isMetal() ? ItemIngot(material).difficulty * 9 : ItemRock(material).difficulty * (quartz ? 4 : 9)
			// 即 material.durability × 100 × 9（钻石/绿宝石同式）；redstone 材质 durability 0 ⇒ 0（R196 dump 一致）。
			if (blockPath.endsWith("_block")) {
				String material = blockPath.substring(0, blockPath.length() - "_block".length());

				if (APH_BLOCK_MATERIALS.contains(material)) {
					return MATERIAL_DURABILITY.getOrDefault(material, 0.0F) * 900.0F;
				}
			}

			var componentState = stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
					net.minecraft.world.item.component.BlockItemStateProperties.EMPTY).apply(block.defaultBlockState());
			float hardness = MiteStartingBlockHardness.of(componentState,
					block.defaultDestroyTime());

			if (hardness >= 0.0F) {
				return hardness * 100.0F;
			}
		}

		Float explicit = COMPONENT_DIFFICULTY.get(full);

		if (explicit != null) {
			return explicit;
		}

		String path = id.getPath();

		// R196 ItemArrow 全族 = 40
		if (path.endsWith("_arrow")) {
			return 40.0F;
		}

		// R196 planks (all wood types) component difficulty = 80 (dump Item[5][0..] = 80).
		if (path.endsWith("_planks")) {
			return 80.0F;
		}

		String material = materialOf(path);

		// R196 锁链（chain link）组分难度 = material.durability * 400 / 9（保留未取整 float）。
		// 排除锁链护甲（*_helmet_chain 等），否则会把护甲也当成链环。
		if (path.endsWith("_chain") && !path.contains("helmet") && !path.contains("chestplate")
				&& !path.contains("leggings") && !path.contains("boots")) {
			Float chainDurability = MATERIAL_DURABILITY.get(material);

			if (chainDurability != null) {
				return chainDurability * 400.0F / 9.0F;
			}
		}
		if (material != null) {
			float durability = MATERIAL_DURABILITY.getOrDefault(material, -1.0F);

			if (durability >= 0.0F) {
				if (path.endsWith("_ingot")) {
					return durability * 100.0F; // ItemIngot
				}

				if (path.endsWith("_nugget")) {
					return durability * 100.0F / 9.0F; // ItemNugget
				}

				if (path.endsWith("_shard")) {
					float rock = durability * (("quartz".equals(material)) ? 225.0F : 100.0F);
					return rock / (("flint".equals(material)) ? 4.0F : 9.0F); // ItemShard
				}
			}
		}

		// R196 RecipeHelper.addRecipe:24-29 / aaf.checkRecipe:178-186：组分显式值缺失（<0）时取
		// getLowestCraftingDifficultyToProduce()——端口以 R196 运行期全量 dump 精确对齐（替换此前 -1 兜底）。
		Float lowest = lowestByPortId().get(full);

		if (lowest != null) {
			return lowest;
		}

		// R196 RecipeHelper.addRecipe:30-42：未定值且含 rusted_iron 材质 → 从铜同级 peer 复制
		// （{@code yc.getMatchingItem(item.getClass(), akc.copper)}），并按
		// {@code item.getMaterialForDurability().durability / peer.getMaterialForDurability().durability} 折算。
		// rusted_iron 与 copper 耐久同为 4 → 比例恒 1。
		if (path.startsWith("rusted_iron_")) {
			String peerPath = "mite:copper_" + path.substring("rusted_iron_".length());
			Float peerExplicit = COMPONENT_DIFFICULTY.get(peerPath);

			if (peerExplicit != null) {
				return peerExplicit * (MATERIAL_DURABILITY.getOrDefault("rusted_iron", 4.0F)
						/ MATERIAL_DURABILITY.getOrDefault("copper", 4.0F));
			}

			net.minecraft.world.item.Item peer = BuiltInRegistries.ITEM
					.getOptional(Identifier.parse(peerPath)).orElse(null);

			if (peer != null) {
				float peerValue = componentDifficulty(new ItemStack(peer));

				if (peerValue >= 0.0F) {
					return peerValue * (MATERIAL_DURABILITY.getOrDefault("rusted_iron", 4.0F)
							/ MATERIAL_DURABILITY.getOrDefault("copper", 4.0F));
				}
			}
		}

		return -1.0F;
	}

	/**
	 * R196 {@code yc.getLowestCraftingDifficultyToProduce:1364-1382}：该物品（各配方难度/产出数）的最小值。
	 * 端口由运行期 dump 精确给出；dump 为 {@code MAX}/未映射 → {@code Float.MAX_VALUE}（R196 该情形会告警并
	 * 令品质上限退化为最小品质，见 {@code uf:2385-2396}）。**不**回退到 {@link #componentDifficulty}（其语义为
	 * 组分而非「生产该物的最低难度」）。
	 */
	public static float lowestCraftingDifficultyToProduce(ItemStack stack) {
		if (stack.isEmpty()) {
			return Float.MAX_VALUE;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return Float.MAX_VALUE;
		}

		Float value = lowestByPortId().get(id.toString());
		return value != null ? value : Float.MAX_VALUE;
	}

	/** R196 {@code RecipeHelper.addRecipe}：配方难度 = Σ 非空组分难度（未定值组分记 0 并登记）。 */
	public static float recipeDifficulty(Iterable<ItemStack> components) {
		float difficulty = 0.0F;

		for (ItemStack stack : components) {
			if (stack.isEmpty()) {
				continue;
			}

			float component = componentDifficulty(stack);

			if (component > 0.0F) {
				difficulty += component;
			}
		}

		return difficulty;
	}

	/**
	 * canonical {@code aah.setDifficulty}（**覆盖** Σ）——按 R196 配方 id 登记，端口配方 id 同构。
	 * 依据：{@code RecipesMITE:182}（`yc.sinew`×4 ← 皮革 = 50）、`:221`（cheese ← 4 奶桶 = 6400）、
	 * `:287`（币 ← 粒 = 100）、`:298/303`（工台 → 燧石/黑曜石小刀 = 25）。
	 */
	private static final Map<String, Float> RECIPE_EXPLICIT = Map.ofEntries(
			// RecipesMITE:165; the thin snow component contributes 5 in the R196 recipe dump.
			Map.entry("mite:snowball_from_thin_snow", 5.0F),
			Map.entry("mite:sinew_from_leather", 50.0F),
			Map.entry("mite:cheese", 6400.0F),
			Map.entry("mite:copper_coin", 100.0F),
			Map.entry("mite:silver_coin", 100.0F),
			Map.entry("mite:gold_coin", 100.0F),
			Map.entry("mite:mithril_coin", 100.0F),
			Map.entry("mite:adamantium_coin", 100.0F),
			Map.entry("mite:ancient_metal_coin", 100.0F),
			Map.entry("mite:flint_knife_from_tool_table", 25.0F),
			Map.entry("mite:obsidian_knife_from_tool_table", 25.0F),
			// aaf:80/81/83：矿车族（R196 与 vanilla 同为「矿车 + 箱子/熔炉/漏斗」⇒ 沿用原版配方 id）
			Map.entry("minecraft:chest_minecart", 25.0F),
			Map.entry("minecraft:furnace_minecart", 25.0F),
			Map.entry("minecraft:hopper_minecart", 100.0F),
			// RecipesMITE:134-156 `bucket_of_stone_dismantling_based_items`（经 `aaf.addShapelessRecipes:515-516`
			// 读**难度列**）：石桶 → 各材质空桶，难度 = **100**（≠ Σ(石桶 25)）。
			// 2026-10-15 A 窗（roll10 §04:72②）：原表**缺**这 7 条 ⇒ 端口按 Σ=25 结算（偏差）。
			Map.entry("mite:bucket_copper_from_stone_bucket", 100.0F),
			Map.entry("mite:bucket_silver_from_stone_bucket", 100.0F),
			Map.entry("mite:bucket_gold_from_stone_bucket", 100.0F),
			Map.entry("mite:bucket_iron_from_stone_bucket", 100.0F),
			Map.entry("mite:bucket_mithril_from_stone_bucket", 100.0F),
			Map.entry("mite:bucket_adamantium_from_stone_bucket", 100.0F),
			Map.entry("mite:bucket_ancient_metal_from_stone_bucket", 100.0F),
			// RecipesMITE:225/250/228-231/258：奶/水桶 ↔ 碗 转换族（**7 材质 × {1..4}**），全部 setDifficulty(25)。
			// canonical `:207-232`/`:235-259`：milk_buckets/water_buckets 各 7 项 = {copper,silver,gold,iron(vanilla),ancient_metal,mithril,adamantium}。
			// 2026-10-15 A 窗（roll10）**补齐**：原表仅 vanilla(iron) + ancient_metal ⇒ **缺 copper/silver/gold/mithril/adamantium**（各 4 数量 + from_bowls，共 +50 条）。
			Map.entry("mite:bowl_milk_from_milk_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_milk_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_milk_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_milk_bucket_4", 25.0F),
			Map.entry("mite:bowl_milk_from_copper_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_copper_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_copper_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_copper_bucket_4", 25.0F),
			Map.entry("mite:bowl_milk_from_silver_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_silver_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_silver_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_silver_bucket_4", 25.0F),
			Map.entry("mite:bowl_milk_from_gold_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_gold_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_gold_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_gold_bucket_4", 25.0F),
			Map.entry("mite:bowl_milk_from_mithril_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_mithril_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_mithril_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_mithril_bucket_4", 25.0F),
			Map.entry("mite:bowl_milk_from_adamantium_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_adamantium_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_adamantium_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_adamantium_bucket_4", 25.0F),
			Map.entry("mite:bowl_milk_from_ancient_metal_bucket", 25.0F),
			Map.entry("mite:bowl_milk_from_ancient_metal_bucket_2", 25.0F),
			Map.entry("mite:bowl_milk_from_ancient_metal_bucket_3", 25.0F),
			Map.entry("mite:bowl_milk_from_ancient_metal_bucket_4", 25.0F),
			Map.entry("mite:milk_bucket_from_bowls", 25.0F),
			Map.entry("mite:bucket_copper_milk_from_bowls", 25.0F),
			Map.entry("mite:bucket_silver_milk_from_bowls", 25.0F),
			Map.entry("mite:bucket_gold_milk_from_bowls", 25.0F),
			Map.entry("mite:bucket_mithril_milk_from_bowls", 25.0F),
			Map.entry("mite:bucket_adamantium_milk_from_bowls", 25.0F),
			Map.entry("mite:bucket_ancient_metal_milk_from_bowls", 25.0F),
			Map.entry("mite:bowl_water_from_water_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_water_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_water_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_water_bucket_4", 25.0F),
			Map.entry("mite:bowl_water_from_copper_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_copper_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_copper_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_copper_bucket_4", 25.0F),
			Map.entry("mite:bowl_water_from_silver_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_silver_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_silver_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_silver_bucket_4", 25.0F),
			Map.entry("mite:bowl_water_from_gold_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_gold_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_gold_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_gold_bucket_4", 25.0F),
			Map.entry("mite:bowl_water_from_mithril_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_mithril_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_mithril_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_mithril_bucket_4", 25.0F),
			Map.entry("mite:bowl_water_from_adamantium_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_adamantium_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_adamantium_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_adamantium_bucket_4", 25.0F),
			Map.entry("mite:bowl_water_from_ancient_metal_bucket", 25.0F),
			Map.entry("mite:bowl_water_from_ancient_metal_bucket_2", 25.0F),
			Map.entry("mite:bowl_water_from_ancient_metal_bucket_3", 25.0F),
			Map.entry("mite:bowl_water_from_ancient_metal_bucket_4", 25.0F),
			Map.entry("mite:water_bucket_from_bowls", 25.0F),
			Map.entry("mite:bucket_copper_water_from_bowls", 25.0F),
			Map.entry("mite:bucket_silver_water_from_bowls", 25.0F),
			Map.entry("mite:bucket_gold_water_from_bowls", 25.0F),
			Map.entry("mite:bucket_mithril_water_from_bowls", 25.0F),
			Map.entry("mite:bucket_adamantium_water_from_bowls", 25.0F),
			Map.entry("mite:bucket_ancient_metal_water_from_bowls", 25.0F),
			// RecipesMITE:66-92 `fishing_rod_based_items` 第 2 张表（9 钓竿 + 胡萝卜 → 9 胡萝卜钓竿，
			// **难度列 = 40**，由 `aaf.addShapelessRecipes:515-516` 读出 ⇒ ≠ Σ）。
			// 2026-10-16 A 窗 b11.6/b11.7：COS 族落地（8 款 mite 件；铁款 = 原版 `minecraft:carrot_on_a_stick`）。
			Map.entry("mite:flint_carrot_on_a_stick", 40.0F),
			Map.entry("mite:obsidian_carrot_on_a_stick", 40.0F),
			Map.entry("mite:copper_carrot_on_a_stick", 40.0F),
			Map.entry("mite:silver_carrot_on_a_stick", 40.0F),
			Map.entry("mite:gold_carrot_on_a_stick", 40.0F),
			Map.entry("mite:mithril_carrot_on_a_stick", 40.0F),
			Map.entry("mite:adamantium_carrot_on_a_stick", 40.0F),
			Map.entry("mite:ancient_metal_carrot_on_a_stick", 40.0F),
			// GD-8 铁款 COS（GM roll13 选项(a)）：合成（同材质钓竿 + 胡萝卜，难度 40）+ 拆解（→ 同材质钓竿，难度 40）
			Map.entry("mite:iron_carrot_on_a_stick", 40.0F),
			Map.entry("mite:iron_fishing_rod_from_carrot_on_a_stick", 40.0F),
			// RecipesMITE:93-119 `carrot_on_a_stick_dismantling_based_items`（COS → 同材质钓竿，**难度列 = 40**）
			Map.entry("mite:flint_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:obsidian_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:copper_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:silver_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:gold_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:mithril_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:adamantium_fishing_rod_from_carrot_on_a_stick", 40.0F),
			Map.entry("mite:ancient_metal_fishing_rod_from_carrot_on_a_stick", 40.0F));

	/**
	 * canonical {@code aah.scaleDifficulty}（Σ × factor）。已登记：`aaf:62`（糖 ×8）、`RecipesMITE:159/160`
	 * （Sacred 砂岩 ← Regular/Smooth + 金粒 ×8/×4）。其余（如 `aaf:80/81/83`）见 {@code RECIPE_EXPLICIT}（覆盖非乘算）。
	 */
	private static final Map<String, Float> RECIPE_SCALED = Map.ofEntries(
			// aaf:62：`new ye(yc.ba,1)`（糖 ← 1 甘蔗，`yc.aL`=reeds，`setCraftingDifficultyAsComponent(100.0F)`）`.scaleDifficulty(8.0F)`
			// ⇒ Σ(甘蔗=100) × 8 = **800**；26.3 配方 id 为 sugar_from_sugar_cane，sugar 只是结果物品 id。
			Map.entry("minecraft:sugar_from_sugar_cane", 8.0F),
			// RecipesMITE:159：`new ye(aqz.V,1,3)`（Sacred ← Regular `aqz.V` metadata 0）`+ yc.bs`（金粒）`.scaleDifficulty(8.0F)`
			Map.entry("mite:sacred_sandstone_from_sandstone", 8.0F),
			// RecipesMITE:160：`new ye(aqz.V,1,3)`（Sacred ← Smooth metadata 2）`+ yc.bs`（金粒）`.scaleDifficulty(4.0F)`
			Map.entry("mite:sacred_sandstone_from_smooth_sandstone", 4.0F));

	/**
	 * canonical {@code aah.setDifficulty} 的**显式覆盖**（无登记返回 {@code null}）；供只需覆盖值、
	 * 不需要 Σ 的调用点使用（如 {@code MiteContainerMenuClickMixin}）。
	 */
	public static Float explicitOverride(String recipeId) {
		return recipeId == null ? null : RECIPE_EXPLICIT.get(recipeId);
	}

	private static final java.util.regex.Pattern COIN_DISMANTLING = java.util.regex.Pattern.compile(
			"mite:(copper|silver|gold|ancient_metal|mithril|adamantium)_nugget_from_coin(?:_[2-9])?");

	/**
	 * 有 canonical 显式覆盖/乘算时按**配方 id**取值，否则回退 Σ 组分（{@link #recipeDifficulty(Iterable)}）。
	 * {@code recipeId} 为 {@code null}（未解析到配方）时等价于纯 Σ。
	 */
	public static float recipeDifficulty(String recipeId, Iterable<ItemStack> components) {
		if (recipeId != null) {
			// RecipesMITE:283–287: every 1..9 coin dismantling recipe has fixed difficulty 25.
			if (recipeId.contains("_nugget_from_coin") && COIN_DISMANTLING.matcher(recipeId).matches()) {
				return 25.0F;
			}

			// RecipesMITE:221: cheese ← 4 奶桶，setDifficulty(6400) —— R196 是**同一配方**按材质/批量展开，
			// 端口展开成 mite:cheese_from_<material>bucket_1..9（MiteCraftingGate:78 传 recipe.id()），
			// 故此处按前缀命中；否则回退 Σ 组分（≈25×奶桶数），制作周期/经验费/品质上限全错。
			if (recipeId.startsWith("mite:cheese_from_")) {
				return 6400.0F;
			}

			Float explicit = RECIPE_EXPLICIT.get(recipeId);

			if (explicit != null) {
				return explicit;
			}

			Float scale = RECIPE_SCALED.get(recipeId);

			if (scale != null) {
				return recipeDifficulty(components) * scale;
			}
		}

		return recipeDifficulty(components);
	}

	private static String materialOf(String path) {
		for (String material : MATERIAL_DURABILITY.keySet()) {
			if (path.startsWith(material + "_")) {
				return material;
			}
		}

		return null;
	}
}
