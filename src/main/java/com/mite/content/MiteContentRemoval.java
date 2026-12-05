package com.mite.content;

import com.mite.MiteMod;
import com.mite.registry.MiteRegistryRemover;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Marks post-R196 content unavailable without unbinding 26.3 static holders.
 * The creative output filters listed items; the registry keeps their components bound.
 */
public final class MiteContentRemoval {
	/** 兜底清单（资源缺失时用），仅作验证。 */
	private static final List<String> FALLBACK = List.of(
			"minecraft:barrier", "minecraft:light", "minecraft:structure_void", "minecraft:jigsaw"
	);

	private MiteContentRemoval() {
	}

	/**
	 * 端口必须保留的现代物品（R196 内容清单若再次列入须在此排除）。
	 *
	 * <p>依据（2026-10-13，均为 R196 侧证据）：
	 * <ul>
	 *   <li>{@code minecraft:splash_potion}：R196 以 {@code minecraft:potion}（id 373）的伤害值承载可投掷
	 *       （splash）语义——{@code ni}／{@code MitePotionHelper} 的 {@code 16384} 位，沼泽小屋 6 常量含
	 *       「投掷中毒 I」⇒ 端口以现代 {@code minecraft:splash_potion} 承载（{@code MitePotions.createStack:26}）。
	 *       物理注销后 {@code new ItemStack(Items.SPLASH_POTION)} 抛 {@code Components not bound yet}
	 *       （2026-10-13 生产实例实测：女巫小屋宝箱生成崩溃）。</li>
	 *   <li>铁/金 工具与护甲：R196 侧证据 ①{@code R196-REFERENCE-IDS.tsv} 铁锹/铁镐/铁斧/铁锄=id 0/1/2/36
	 *       （材质 {@code akc.f}）、金剑/金锹/金镐/金斧/金锄=id 27/28/29/30/38；②端口自述
	 *       {@code MiteTools:50-52}「铁/金的镐/锹/斧/锄/剑仍是原版物品 id」、{@code MiteArmor}
	 *       「R196 gold plain armor = vanilla golden armor（yc.an/ao/ap/aq ids 58-61）」；
	 *       ③canonical {@code yc.java:13/14/15/23/38/31/32/33/34/39}（{@code yc.h/i/j/s/R}、{@code yc.I/J/K/L/T}）
	 *       ——（zh_CN 名称探针仅作辅证，见上「判据口径」）。
	 *       <b>GD-8 更正（2026-10-16，GM roll13 §2⑨）</b>：此处旧述「**木锹=id 13**」已撤回 —— R196 用**自编号**
	 *       （{@code yc.java:24 u = new ItemShovel(13, akc.d)}），故木锹的 R196 载体是**自有件** `mite:wood_shovel`
	 *       （同族另见 `mite:bowl`/`mite:bowl_mushroom_stew`/`mite:iron_fishing_rod`/`mite:iron_carrot_on_a_stick`），
	 *       原版同名物按 GD-8 **移除**；本表只保留**确实由原版 id 承载**的铁/金 工具与护甲。</li>
	 *   <li><b>判据口径（2026-10-13 统筹纠偏）</b>：物品是否存在**只以权威依据**为准 ——
	 *       {@code tasks/R196-REFERENCE-IDS.tsv}（id↔refName↔贴图）、canonical {@code yc.java} 字段表、
	 *       {@code nt.entries} 等；**R196 原 dump 的 zh_CN 名称探针是子串匹配，命中 ≠ 存在**（见下 arrow 反例）。
	 *   <li>{@code minecraft:arrow}：⚠️ <b>2026-10-13 假阳性已纠正，恢复注销</b>：探针「箭」88 次命中**全部来自
	 *       R196 的 10 个 MITE 箭名**（燧石箭/黑曜石箭/铜/银/金/铁/秘银/艾德曼/锈铁/远古金属箭，{@code yc:271-282}
	 *       {@code arrowFlint(784)…arrowObsidian(793)}），子串含「箭」⇒ 不代表原版箭存在。
	 *       权威反证：① {@code R196-REFERENCE-IDS.tsv} **无 arrow 行**；② {@code yc.java} **无} {@code 262}／
	 *       {@code Item.arrow}／{@code .b("arrow")}；③ R196 的箭配方是 9 条 MITE 箭（{@code aam.java:18-47}）。
	 *       端口既有记录亦同：{@code tasks/MAINLINE-07-COMBAT-AND-EQUIPMENT.md:27/67}「9 条箭配方、{@code minecraft:arrow} 物品移除」。</li>
	 *   <li>{@code minecraft:allium}：⚠️ <b>2026-10-15 **撤出**本表</b>（原列于此系误判「女巫掉落表需要它」）：
	 *       R196「绒球葱」= {@code aqz.aj}（{@code BlockFlowerMulti}）子类型 2，端口**忠实载体 = {@code mite:flower_allium}**
	 *       （worldgen 载体 {@code MiteBiomeDecorator.redFlower(2)}；C 窗 2026-10-15 游戏内实测其物品名即 R196 名「绒球葱」）
	 *       ⇒ vanilla {@code minecraft:allium} 属**现代独有**、**保持移除**；女巫掉落第 16 项已改指 {@code mite:flower_allium}。</li>
	 *   <li>{@code minecraft:stone_sword}：⚠️ <b>已按 2026-10-13 用户实测撤回保留</b>：R196 dump 探针「石剑」= 0 命中、
	 *       TSV 无石剑 ⇒ R196 **无**石剑（与石/钻石 工具同理）；端口 {@code R196SkeletonEquipmentMixin:33}
	 *       依 R196 {@code tr.a(oi):214-218} 以之构造装备，但根因修复后（{@code MappedRegistryMixin} 补绑空组件）
	 *       已不会崩溃 ⇒ 恢复注销（该装备物品的正确性另立 canonical 核证项）。</li>
	 *   <li>{@code minecraft:leather_helmet/chestplate/leggings/boots}：R196 有皮护甲（canonical {@code yc.java:43-46}
	 *       {@code helmetCloth/chestplateCloth/leggingsCloth/bootsCloth}，材质 {@code akc.leather}，贴图 {@code leather_*}）。</li>
	 *   <li>{@code minecraft:chainmail_helmet/chestplate/leggings/boots}：R196 有铁链甲（canonical {@code yc.java:47-50}
	 *       {@code helmetChainIron/plateChainIron/legsChainIron/bootsChainIron}，材质 {@code akc.f}，贴图 {@code chainmail_*}）
	 *       ⇒ 端口以原版链甲物品承载，且 {@code MiteVillagerTrades:82-85,226-229} 的 villager 收购/出售亦指向它们。</li>
	 *   <li>{@code minecraft:iron_horse_armor}：R196 有铁马铠（canonical {@code yc.java:174} {@code horsearmormetal}，
	 *       贴图 {@code iron_horse_armor}）。</li>
	 *   <li>{@code minecraft:golden_horse_armor}：R196 有**金**马铠（canonical {@code yc.java:175} {@code horsearmorgold}，
	 *       材质 {@code akc.gold}，贴图 {@code gold_horse_armor}）—— O-174(a2)：端口此前把它列入移除清单
	 *       （{@code remove_items.txt:460}，G1 表 `remove:minecraft:golden_horse_armor … removed N CONTENT_LOSS`）
	 *       ⇒ 现按 canonical 保留（贴图沿用原版 {@code gold_horse_armor}）。</li>
	 *   <li>{@code minecraft:music_disc_11/blocks/cat/chirp/far/mall/mellohi/stal/strad/wait/ward}：
	 *       R196 保留**原版 12 张唱片**（canonical {@code yc.java:516-527} {@code new yr(2000..2011, …, "record_*")}；
	 *       {@code music_disc_13} 端口本来就未列入移除清单）⇒ O-174(a3)：这 11 张按 canonical 保留；
	 *       现代独有唱片（{@code 5/bounce/creator/creator_music_box/lava_chicken/otherside/pigstep/precipice/relic/tears}）
	 *       **继续移除**。R196 另有 4 张自有唱片（{@code yc.java:528-531} {@code recordUnderworld/Descent/Wanderer/Legends}，
	 *       id 2020-2023，{@code mite:} 命名空间，非本表范围）。</li>
	 * </ul>
	 */
	private static final Set<String> PORT_REQUIRED_ITEMS = Set.of(
			"minecraft:splash_potion",
			"minecraft:iron_shovel", "minecraft:iron_pickaxe", "minecraft:iron_axe",
			"minecraft:iron_hoe", "minecraft:iron_sword",
			"minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots",
			"minecraft:golden_shovel", "minecraft:golden_pickaxe", "minecraft:golden_axe",
			"minecraft:golden_hoe", "minecraft:golden_sword",
			"minecraft:golden_helmet", "minecraft:golden_chestplate", "minecraft:golden_leggings",
			"minecraft:golden_boots",
			"minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings",
			"minecraft:leather_boots",
			"minecraft:chainmail_helmet", "minecraft:chainmail_chestplate", "minecraft:chainmail_leggings",
			"minecraft:chainmail_boots",
			"minecraft:iron_horse_armor",
			"minecraft:golden_horse_armor",
			"minecraft:music_disc_11", "minecraft:music_disc_blocks", "minecraft:music_disc_cat",
			"minecraft:music_disc_chirp", "minecraft:music_disc_far", "minecraft:music_disc_mall",
			"minecraft:music_disc_mellohi", "minecraft:music_disc_stal", "minecraft:music_disc_strad",
			"minecraft:music_disc_wait", "minecraft:music_disc_ward");

	/** 已删除的条目 id（供 JSON 清洗器判断引用）。 */
	public static final Set<String> REMOVED = new HashSet<>();

	/**
	 * 已物理注销的物品**实例**（identity 集合）。
	 *
	 * <p>物理注销后 {@code BuiltInRegistries.ITEM.getKey(item)} 返回 {@code null}（{@code byValue} 已被移除），
	 * 单靠 id 无法再判定「该物品是否已删」；创造栏过滤（{@code CreativeModeTabItemDisplayBuilderMixin}）
	 * 需要这一判定，否则已删物品会被展示。
	 */
	private static final Set<Item> REMOVED_ITEM_INSTANCES =
			java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

	/** 已删除的实体类型 id。 */
	public static final Set<String> REMOVED_ENTITIES = new HashSet<>();

	/** 已删除的群系 id（动态注册表，靠 JSON 清洗 + 强制失败来注销）。 */
	public static final Set<String> REMOVED_BIOMES = new HashSet<>();

	/** O-229：引用被移除内容的原版 advancement（枚举期排除，见 R196RemovedBiomeFilterMixin）。 */
	public static final Set<String> REMOVED_ADVANCEMENTS = new HashSet<>();

	/** 已删除的附魔 id（动态注册表，在 {@code MappedRegistry.freeze} 前物理注销，见 A2 裁决）。 */
	public static final Set<String> REMOVED_ENCHANTMENTS = new HashSet<>();

	/** R196 附魔为准：该附魔是否已被删除（原版重复/非 R196 项）。 */
	public static boolean isRemovedEnchantment(String id) {
		return REMOVED_ENCHANTMENTS.contains(id);
	}

	/**
	 * O-350：**枚举期剔除**表 —— registry 目录（{@code FileToIdConverter.prefix()}）→ 条目 id 集合。
	 *
	 * <p>命中的资源在 {@code FileToIdConverter.listMatchingResources} 返回前就从 map 删掉，
	 * 因此**不会进入解析器**：既不产生 {@code element load error}，也不会注册。
	 * 语义 = 「R196 本来就没有这条内容」，比「先解析失败再丢弃」更忠实、也更安静。
	 *
	 * <p>清单来源 {@code resources/mite/prune_data.txt}，行格式 {@code <registryDir>:<namespace:path>}，
	 * 支持 {@code <namespace>:*} 通配整个命名空间（如 R196 完全没有的 advancement 体系）。
	 */
	public static final Map<String, Set<String>> PRUNE = new java.util.HashMap<>();

	/** O-350：该条目是否应在枚举阶段剔除。 */
	public static boolean shouldPrune(String registryDir, Identifier id) {
		Set<String> rules = PRUNE.get(registryDir);

		if (rules == null || rules.isEmpty()) {
			return false;
		}

		return rules.contains(id.toString()) || rules.contains(id.getNamespace() + ":*");
	}

	/** O-350：该注册表目录是否有剔除规则（没有则不必拷贝 map）。 */
	public static boolean hasPruneRules(String registryDir) {
		Set<String> rules = PRUNE.get(registryDir);
		return rules != null && !rules.isEmpty();
	}

	public static boolean isRemovedItem(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}

		// 物理注销后注册表键已不可查 ⇒ 先按实例判定（identity）。
		if (!REMOVED_ITEM_INSTANCES.isEmpty() && REMOVED_ITEM_INSTANCES.contains(stack.getItem())) {
			return true;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id != null && REMOVED.contains(id.toString());
	}

	public static void apply() {
		List<String> blocks = readList("/mite/remove_blocks.txt");

		if (blocks.isEmpty()) {
			blocks = FALLBACK;
		}

		int removedBlocks = 0;
		int removedItems = 0;

		for (String entry : blocks) {
			Identifier id = Identifier.parse(entry);
			REMOVED.add(entry);

			if (BuiltInRegistries.BLOCK.getOptional(id).isPresent()) removedBlocks++;
			if (BuiltInRegistries.ITEM.getOptional(id).isPresent()) removedItems++;

			// 物理注销（从 byId/byKey/byValue/toId 彻底移除，非隐藏）。
			physicalRemove(BuiltInRegistries.BLOCK, id);
			removeItemEntry(id);
		}

		// 物品清单（工具/装备/药水等非 MITE 物品）：与方块同 id 的方块物品已由上表覆盖；
		// 此处补非方块物品（minecraft:apple 等保留项不在清单内）。
		int removedItemEntries = 0;

		for (String entry : readList("/mite/remove_items.txt")) {
			if (PORT_REQUIRED_ITEMS.contains(entry)) {
				continue;
			}

			Identifier id = Identifier.parse(entry);
			REMOVED.add(entry);

			if (BuiltInRegistries.ITEM.getOptional(id).isPresent()) {
				removedItemEntries++;
			}

			removeItemEntry(id);
		}

		int removedEntities = 0;

		for (String entry : readList("/mite/remove_entities.txt")) {
			Identifier id = Identifier.parse(entry);
			REMOVED_ENTITIES.add(entry);

			if (BuiltInRegistries.ENTITY_TYPE.getOptional(id).isPresent()) removedEntities++;

			// 旧实体与其刷怪蛋一并物理注销。
			physicalRemove(BuiltInRegistries.ENTITY_TYPE, id);

			String path = id.getPath();
			Identifier egg = Identifier.parse("minecraft:" + path + "_spawn_egg");
			REMOVED.add(egg.toString());
			removeItemEntry(egg);
		}

		MiteMod.LOGGER.info("[MITE] content removal: physically unregistered {} block(s) / {} item(s) / {} entity type(s) (+spawn eggs)",
				removedBlocks, removedItems + removedItemEntries, removedEntities);

		for (String entry : readList("/mite/remove_biomes.txt")) {
			REMOVED_BIOMES.add(entry);
		}

		MiteMod.LOGGER.info("[MITE] content removal: {} biome(s) marked for removal", REMOVED_BIOMES.size());

		for (String entry : readList("/mite/remove_advancements.txt")) {
			REMOVED_ADVANCEMENTS.add(entry);
		}

		MiteMod.LOGGER.info("[MITE] content removal: {} advancement(s) excluded at enumeration (references removed content)",
				REMOVED_ADVANCEMENTS.size());

		for (String entry : readList("/mite/remove_enchantments.txt")) {
			REMOVED_ENCHANTMENTS.add(entry);
		}

		MiteMod.LOGGER.info("[MITE] content removal: {} enchantment(s) marked for removal", REMOVED_ENCHANTMENTS.size());

		int pruneRules = 0;

		for (String entry : readList("/mite/prune_data.txt")) {
			int split = entry.indexOf(':');

			if (split <= 0 || split == entry.length() - 1) {
				MiteMod.LOGGER.warn("[MITE] bad prune_data entry (expected <registryDir>:<namespace:path>): {}", entry);
				continue;
			}

			String registryDir = entry.substring(0, split);
			String id = entry.substring(split + 1);

			PRUNE.computeIfAbsent(registryDir, k -> new HashSet<>()).add(id);
			pruneRules++;
		}

		MiteMod.LOGGER.info("[MITE] content removal: {} prune rule(s) across {} registry dir(s) (excluded before parsing)",
				pruneRules, PRUNE.size());
	}

	/**
	 * 冻结前物理注销条目（{@code MappedRegistryMixin#mite$remove}）。注册表已冻结或实现类未提供该能力时静默返回，
	 * 此时仍由 {@link #REMOVED} 的创造栏过滤兜底。
	 */
	/** 物理注销物品条目并登记其实例（创造栏过滤用；见 {@link #REMOVED_ITEM_INSTANCES}）。 */
	private static void removeItemEntry(Identifier id) {
		Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);

		if (physicalRemove(BuiltInRegistries.ITEM, id) && item != null) {
			REMOVED_ITEM_INSTANCES.add(item);
		}
	}

	private static boolean physicalRemove(Registry<?> registry, Identifier id) {
		if (registry instanceof MiteRegistryRemover<?> remover) {
			return remover.mite$remove(id);
		}

		return false;
	}

	private static List<String> readList(String resourcePath) {
		List<String> result = new ArrayList<>();

		try (InputStream in = MiteContentRemoval.class.getResourceAsStream(resourcePath)) {
			if (in == null) {
				MiteMod.LOGGER.warn("[MITE] removal list resource not found: {}", resourcePath);
				return result;
			}

			try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
				String line;

				while ((line = reader.readLine()) != null) {
					line = line.trim();

					if (line.startsWith("\uFEFF")) {
						line = line.substring(1).trim();
					}

					if (!line.isEmpty() && !line.startsWith("#")) {
						result.add(line);
					}
				}
			}
		} catch (Exception e) {
			MiteMod.LOGGER.error("[MITE] failed to read removal list {}", resourcePath, e);
		}

		return result;
	}

}
