package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * R196 逐附魔元数据表（{@code difficulty}/{@code numLevels}/{@code weight}）+ 逐类 {@code canEnchantItem}
 * + 冲突表，用于把 R196 附魔选择（{@link MiteEnchantSelection}，{@code aaw.b}）接到现代附魔注册表。
 *
 * <p>数据来源：{@code aau.java:6-43}（difficulty = 构造第 3 参、{@code rarity} → {@code yq.standard_weight}
 * a100/b25/c5/d1）、各附魔 {@code getNumLevels()}、各附魔 {@code canEnchantItem(yc)}、
 * 冲突覆写（{@code abg:137-144} 保护系互斥但 fall 兼容；{@code aar:62-65} damage 三者互斥；
 * {@code abe:25-28} 已选 looting/fortune 拒 silk；{@code abi:16-19} 已选 silk 仅拒 fortune）。
 *
 * <p>映射说明：R196 工具/武器类（{@code zl} 剑基/ItemDagger/ItemKnife/yn 镐/ya 斧/yb 锄/ItemShovel/ItemMattock/
 * ItemScythe/ItemBattleAxe/ItemWarHammer/ItemHatchet）→ 端口 {@link MiteToolStats} 的 type；盔甲 → {@code ItemTags} 各
 * {@code enchantable/*}；弓 → {@code BOW_ENCHANTABLE}；钓竿 → {@code FISHING_ENCHANTABLE}。
 *
 * <p>近似登记：`unbreaking` 的适用面**已由 data tag 覆盖** —— `data/minecraft/tags/item/enchantable/durability.json`
 * 将 R196 {@code aas.canEnchantItem:12-22} 的适用面（实心金属甲 + 工具族含战锤/战斧/短柄斧/鹤嘴锄 + 弓 + 钓竿 + cudgel/club）
 * 追加到现代 {@code DURABILITY_ENCHANTABLE}（`replace:false` 只增不减）；cudgel 端口无对应 type；
 * vampiric 的银/秘银排除按 {@link MiteToolStats.Material} 判定。
 *
 * <p>2026-10-15（b10，collect from independent offline audit）逐项按 canonical 校正：
 * ① {@code minecraft:fortune} 权重 25 → 5（{@code aau:23} rarity {@code yq.c}=5，原先误作 {@code yq.b}）；
 * ② 保护系收窄 —— {@code fall_protection}→仅靴子、{@code explosion/projectile_protection}→{@code #mite:explosion_projectile_armor}（{@code abg:165-179}）；
 * ③ {@code digging} 补齐 battleaxe/hatchet/mattock（{@code aat:12-14} 斧族/锹族按类）；
 * ④ {@code silk_touch} 认 {@code shears} 类型串（覆盖 {@code mite:*_shears}，{@code abi:22-27} {@code instanceof yx}）。
 * ⑤ 适用面 tag 覆盖补齐：4 个 {@code #minecraft:enchantable/*_armor} 增补 {@code mite:rusted_iron_*} 与 {@code mite:*_chain}；
 * {@code #minecraft:enchantable/bow} 增补 {@code mite:ancient_metal_bow}；{@code #minecraft:enchantable/fishing} 增补 mite 钓竿。
 */
public final class MiteEnchantData {
	private MiteEnchantData() {
	}

	/**
	 * R196 附魔元数据表：{@code {difficulty, numLevels, weight}}（{@code weight} = canonical rarity 经
	 * {@code yq.standard_weight} 换算：Common 100 / Uncommon 25 / Rare 5 / Epic 1，见 {@code yq.java:2-5}；
	 * 守卫 {@code tools/validation/R196EnchantLevelConsistencyCheck}）。
	 *
	 * <p><b>单一真源（O-019 裁决落地）</b>：本表是**运行时唯一真源** —— 端口自带的选择路径
	 * （附魔台 {@code MiteEnchantMenuMixin}、铁砧 {@code MiteAnvilMenuMixin}、怪物装备 {@code MiteMobEnchant}、
	 * 村民交易 {@code MiteVillagerTrades}）**全部经本表**读取 weight。声明侧 JSON
	 * （{@code data/mite/enchantment/*}、{@code data/minecraft/enchantment/*}）的 {@code weight}
	 * **必须与本表逐值相等**，因为残余的原版自有路径（战利品函数 {@code minecraft:enchant_with_levels}、
	 * 原版村民 {@code enchantedItem} 齿轮交易）**按 ratio 抽附魔**：26.3
	 * {@code WeightedRandom.getRandomItem} = {@code nextInt(Σweight)} + 逐项递减，R196 {@code mi.a}
	 * 同形（{@code mi.java:15-34}）⇒ 两侧同值 ⇒ **相对概率一致**；否则同一附魔会因路径不同而有两套权重，
	 * 故**禁双份数值并存**（守卫已强制）。
	 */
	private static final Map<String, int[]> TABLE = Map.ofEntries(
			Map.entry("mite:protection", new int[]{10, 4, 100}),
			Map.entry("mite:fire_protection", new int[]{10, 4, 25}),
			Map.entry("mite:fall_protection", new int[]{10, 4, 25}),
			Map.entry("mite:explosion_protection", new int[]{10, 4, 25}),
			Map.entry("mite:projectile_protection", new int[]{10, 4, 25}),
			Map.entry("minecraft:respiration", new int[]{10, 3, 5}),
			Map.entry("minecraft:aqua_affinity", new int[]{10, 1, 5}),
			Map.entry("minecraft:thorns", new int[]{20, 3, 5}),
			Map.entry("minecraft:sharpness", new int[]{10, 5, 100}),
			Map.entry("minecraft:smite", new int[]{10, 5, 25}),
			Map.entry("minecraft:bane_of_arthropods", new int[]{10, 5, 25}),
			Map.entry("minecraft:knockback", new int[]{10, 2, 25}),
			Map.entry("minecraft:fire_aspect", new int[]{20, 2, 5}),
			Map.entry("minecraft:looting", new int[]{10, 3, 25}),
			Map.entry("mite:digging", new int[]{10, 5, 100}),
			Map.entry("minecraft:silk_touch", new int[]{10, 1, 5}),
			Map.entry("minecraft:unbreaking", new int[]{10, 5, 25}),
			Map.entry("minecraft:fortune", new int[]{10, 3, 5}),
			Map.entry("minecraft:power", new int[]{10, 5, 100}),
			Map.entry("minecraft:punch", new int[]{10, 2, 25}),
			Map.entry("minecraft:flame", new int[]{20, 1, 5}),
			Map.entry("mite:arrow_recovery", new int[]{10, 5, 25}),
			Map.entry("mite:stun", new int[]{15, 5, 25}),
			Map.entry("mite:fishing_fortune", new int[]{10, 5, 100}),
			Map.entry("mite:fertility", new int[]{10, 5, 25}),
			Map.entry("mite:tree_felling", new int[]{10, 5, 25}),
			Map.entry("mite:vampiric", new int[]{20, 5, 1}),
			Map.entry("mite:speed", new int[]{10, 5, 5}),
			Map.entry("mite:regeneration", new int[]{20, 5, 5}),
			Map.entry("mite:free_action", new int[]{10, 4, 25}),
			Map.entry("mite:quickness", new int[]{10, 5, 25}),
			Map.entry("mite:true_flight", new int[]{10, 5, 100}),
			Map.entry("mite:poison", new int[]{10, 5, 5}),
			Map.entry("mite:disarming", new int[]{10, 5, 5}),
			Map.entry("mite:piercing", new int[]{10, 5, 5}),
			Map.entry("mite:harvesting", new int[]{10, 5, 25}),
			Map.entry("mite:butchering", new int[]{10, 3, 25}),
			Map.entry("mite:endurance", new int[]{10, 4, 25}));

	private static final Set<String> DAMAGE = Set.of("minecraft:sharpness", "minecraft:smite",
			"minecraft:bane_of_arthropods");
	private static final Set<String> PROTECTION = Set.of("mite:protection", "mite:fire_protection",
			"mite:fall_protection", "mite:explosion_protection", "mite:projectile_protection");
	private static final String FALL = "mite:fall_protection";
	private static final Set<String> LOOT = Set.of("minecraft:looting", "minecraft:fortune");
	private static final String SILK = "minecraft:silk_touch";

	/**
	 * R196 {@code abg.canEnchantItem} 中 explosion(g)/projectile(h) 的门 = 「胸/腿 且 {@code isSolidMetal()}」；
	 * 端口用数据 tag {@code #mite:explosion_projectile_armor}（= 铜/银/秘银/精金/古金属/铁/金 的胸甲+护腿；
	 * {@code wh.isSolidMetal() = getArmorMaterial().isMetal() && !isChainMail()}，见 {@code akc:302-310} 中
	 * {@code setMetal(...)} 恒置 {@code is_metal=true} ⇒ 含锈铁，排除链甲）。
	 */
	private static final TagKey<Item> EXPLOSION_PROJECTILE_ARMOR = TagKey.create(Registries.ITEM,
			Identifier.fromNamespaceAndPath("mite", "explosion_projectile_armor"));

	/** R196 {@code wh.isSolidMetal()} = 金属材质且非锁甲（8 金属 × 4 槽）。供耐久附魔适用面。 */
	private static final TagKey<Item> SOLID_METAL_ARMOR = TagKey.create(Registries.ITEM,
			Identifier.fromNamespaceAndPath("mite", "solid_metal_armor"));

	/** Resolve a data-component holder by its registry key, not a possibly rebound value's identity. */
	public static String idOf(RegistryAccess registryAccess, Holder<Enchantment> enchantment) {
		return enchantment.unwrapKey()
				.map(key -> key.identifier().toString())
				.orElseGet(() -> idOf(registryAccess, enchantment.value()));
	}

	/** 由 {@code Enchantment} 实例反查其注册 id（经 registryAccess；现代无 {@code BuiltInRegistries.ENCHANTMENT}）。 */
	public static String idOf(RegistryAccess registryAccess, Enchantment enchantment) {
		for (Holder.Reference<Enchantment> holder : registryAccess.lookupOrThrow(Registries.ENCHANTMENT).listElements()
				.toList()) {
			if (holder.value() == enchantment) {
				return holder.key().identifier().toString();
			}
		}

		return null;
	}

	/** R196 表内附魔的最大等级；不在表内返回 {@code fallback}。 */
	public static int numLevels(String id, int fallback) {
		int[] meta = TABLE.get(id);
		return meta == null ? fallback : meta[1];
	}

	/**
	 * Canonical aau.getMinEnchantmentLevelsCost(level):109-142, used by host
	 * alternate selectors. It deliberately differs from the inverse of
	 * getLevelFromEnchantmentLevels for difficulties above 10.
	 */
	public static int selectionMinCost(String id, int level, int fallback) {
		int[] meta = TABLE.get(id);
		if (meta == null || level < 1 || level > meta[1]) return fallback;
		int difficulty = meta[0];
		return meta[1] == 1 ? difficulty * 2 + 1
				: Math.max(difficulty - 10, 0) + difficulty * (level - 1) + 1;
	}

	public static int selectionMaxCost(String id, int level, int fallback) {
		int[] meta = TABLE.get(id);
		if (meta == null || level < 1 || level > meta[1]) return fallback;
		if (meta[1] == 1) return meta[0] * 3;
		return level == meta[1] ? Integer.MAX_VALUE : selectionMinCost(id, level + 1, fallback) - 1;
	}

	/** 候选：现代原始 id + R196 id + R196 元数据 + 注册表 holder。 */
	public record Entry(int id, String r196Id, MiteEnchantSelection.Candidate candidate, Holder<Enchantment> holder) {
	}

	/** aau.b is indexed by canonical numeric ID, independently of modern registry order. */
	private static int canonicalId(String id) {
		return switch (id) {
			case "mite:protection" -> 0; case "mite:fire_protection" -> 1;
			case "mite:fall_protection" -> 2; case "mite:explosion_protection" -> 3;
			case "mite:projectile_protection" -> 4; case "minecraft:respiration" -> 5;
			case "minecraft:aqua_affinity" -> 6; case "minecraft:thorns" -> 7;
			case "minecraft:sharpness" -> 16; case "minecraft:smite" -> 17;
			case "minecraft:bane_of_arthropods" -> 18; case "minecraft:knockback" -> 19;
			case "minecraft:fire_aspect" -> 20; case "minecraft:looting" -> 21;
			case "mite:digging" -> 32; case "minecraft:silk_touch" -> 33;
			case "minecraft:unbreaking" -> 34; case "minecraft:fortune" -> 35;
			case "minecraft:power" -> 48; case "minecraft:punch" -> 49;
			case "minecraft:flame" -> 50; case "mite:arrow_recovery" -> 51;
			case "mite:stun" -> 80; case "mite:fishing_fortune" -> 81;
			case "mite:fertility" -> 82; case "mite:tree_felling" -> 83;
			case "mite:vampiric" -> 84; case "mite:speed" -> 85;
			case "mite:regeneration" -> 86; case "mite:free_action" -> 87;
			case "mite:quickness" -> 88; case "mite:true_flight" -> 89;
			case "mite:poison" -> 90; case "mite:disarming" -> 91;
			case "mite:piercing" -> 92; case "mite:harvesting" -> 93;
			case "mite:butchering" -> 94; case "mite:endurance" -> 95;
			default -> throw new IllegalArgumentException("No R196 enchantment ID: " + id);
		};
	}

	public static List<Entry> candidates(RegistryAccess registryAccess, ItemStack stack) {
		List<Entry> out = new ArrayList<>();
		var registry = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);
		var idMap = registry.asHolderIdMap();

		for (Holder.Reference<Enchantment> holder : registry.listElements().toList()) {
			String id = holder.key().identifier().toString();
			int[] meta = TABLE.get(id);

			if (meta == null || !(stack.is(net.minecraft.world.item.Items.BOOK) || canEnchant(id, stack))) {
				continue;
			}

			int intId = canonicalId(id);
			out.add(new Entry(intId, id,
					new MiteEnchantSelection.Candidate(intId, meta[0], meta[1], meta[1] > 1, meta[2]), holder));
		}

		out.sort(java.util.Comparator.comparingInt(Entry::id));
		return out;
	}

	/**
	 * R196 {@code aau.c}（{@code aau.java:153-163} = {@code aau.b} 中全部非空附魔，无物品过滤）：
	 * 用于**随机附魔书**（村民图书管理员交易 {@code ub.java:340-346}）。顺序不影响均匀抽取的分布。
	 */
	public static List<Entry> allEntries(RegistryAccess registryAccess) {
		List<Entry> out = new ArrayList<>();
		var registry = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);
		var idMap = registry.asHolderIdMap();

		for (Holder.Reference<Enchantment> holder : registry.listElements().toList()) {
			String id = holder.key().identifier().toString();
			int[] meta = TABLE.get(id);

			if (meta == null) {
				continue;
			}

			int intId = canonicalId(id);
			out.add(new Entry(intId, id,
					new MiteEnchantSelection.Candidate(intId, meta[0], meta[1], meta[1] > 1, meta[2]), holder));
		}

		out.sort(java.util.Comparator.comparingInt(Entry::id));
		return out;
	}

	/** R196 逐枚举 {@code canEnchantItem(yc)}。 */
	public static boolean canEnchant(String id, ItemStack stack) {
		String tool = toolType(stack);

		return switch (id) {
			// R196 abg.canEnchantItem:165-179：protection(d)/fire_protection(e) 任意护甲 wh；fall_protection(f) 仅 ItemBoots；
			// explosion(g)/projectile(h) 仅「胸/腿 且 isSolidMetal()」。端口用现代各槽 tag（供护甲附魔）与
			// #mite:explosion_projectile_armor（与 JSON supported_items 同口径）。
			case "mite:protection", "mite:fire_protection" -> stack.is(ItemTags.ARMOR_ENCHANTABLE);
			case "mite:fall_protection" -> stack.is(ItemTags.FOOT_ARMOR_ENCHANTABLE);
			case "mite:explosion_protection", "mite:projectile_protection" -> stack.is(EXPLOSION_PROJECTILE_ARMOR);
			case "minecraft:respiration", "minecraft:aqua_affinity" -> stack.is(ItemTags.HEAD_ARMOR_ENCHANTABLE);
			case "minecraft:thorns" -> stack.is(ItemTags.CHEST_ARMOR_ENCHANTABLE);
			case "mite:speed" -> stack.is(ItemTags.FOOT_ARMOR_ENCHANTABLE);
			case "mite:regeneration", "mite:endurance" -> stack.is(ItemTags.CHEST_ARMOR_ENCHANTABLE);
			case "mite:free_action" -> stack.is(ItemTags.LEG_ARMOR_ENCHANTABLE);
			case "minecraft:sharpness" -> isSwordFamily(tool) || "battleaxe".equals(tool) || "scythe".equals(tool);
			case "minecraft:smite" -> "warhammer".equals(tool);
			case "minecraft:bane_of_arthropods" -> isSwordFamily(tool);
			// R196 abd:18 / EnchantmentStun:13：canEnchantItem = `item instanceof ItemCudgel || item instanceof ItemWarHammer`
			// （ItemClub extends ItemCudgel ⇒ club 亦含）。端口 cudgel/club 已在 MiteStartingTools:46-47 注册。
			case "minecraft:knockback", "mite:stun" -> "warhammer".equals(tool) || "cudgel".equals(tool)
					|| "club".equals(tool);
			case "minecraft:fire_aspect" -> isSwordFamily(tool);
			// R196 abe:33（this==q）：`item instanceof ItemCudgel || item instanceof zl`（ItemClub extends ItemCudgel ⇒ club 亦含）。
			case "minecraft:looting" -> isSwordFamily(tool) || "cudgel".equals(tool) || "club".equals(tool);
			// R196 aat.canEnchantItem:12-14：`getClass()==yn（镐，排除战锤）|| instanceof ya（斧族：斧+战斧+短柄斧）
			// || instanceof ItemShovel（锹族：锹+鹤嘴锄）|| yb（锄）` ⇒ 端口 type 串补齐 battleaxe/hatchet/mattock。
			case "mite:digging" -> "pickaxe".equals(tool) || "axe".equals(tool) || "battleaxe".equals(tool)
					|| "hatchet".equals(tool) || "shovel".equals(tool) || "mattock".equals(tool) || "hoe".equals(tool);
			// R196 abi.canEnchantItem:22-27：`getClass()==yn || ==ItemShovel || instanceof yx（任意剪刀）|| ==ItemKnife || ==ItemDagger`
			// R196 includes all shears (yx), independently of their material.
			case "minecraft:silk_touch" -> "pickaxe".equals(tool) || "shovel".equals(tool)
					|| isShears(stack) || "knife".equals(tool) || "dagger".equals(tool);
			// R196 aas.canEnchantItem:12-23（耐久/unbreaking）：
			//   护甲 → isSolidMetal()（= 金属材质且非锁甲）任意槽；
			//   非护甲 → ItemCudgel || yn（镐，含 ItemWarHammer extends yn）|| ItemShovel（含 ItemMattock）
			//            || yb（锄）|| ya（斧族：斧/战斧/短柄斧）|| xv（钓竿）|| wp（弓）。
			//   端口以 #mite:solid_metal_armor（8 金属 × 4 槽，排除 *_chain_*）+ 工具 type/标签表达。
			case "minecraft:unbreaking" -> stack.is(SOLID_METAL_ARMOR)
					|| "cudgel".equals(tool) || "club".equals(tool)
					|| "pickaxe".equals(tool) || "warhammer".equals(tool)
					|| "shovel".equals(tool) || "mattock".equals(tool)
					|| "hoe".equals(tool)
					|| "axe".equals(tool) || "battleaxe".equals(tool) || "hatchet".equals(tool)
					|| stack.is(ItemTags.FISHING_ENCHANTABLE) || stack.is(ItemTags.BOW_ENCHANTABLE);
			case "minecraft:fortune" -> "pickaxe".equals(tool) || "shovel".equals(tool);
			case "minecraft:power", "minecraft:punch", "minecraft:flame", "mite:arrow_recovery", "mite:quickness",
					"mite:true_flight", "mite:poison" -> stack.is(ItemTags.BOW_ENCHANTABLE);
			case "mite:fishing_fortune" -> stack.is(ItemTags.FISHING_ENCHANTABLE);
			case "mite:fertility", "mite:harvesting" -> "hoe".equals(tool) || "mattock".equals(tool) || "scythe".equals(tool);
			// R196 EnchantmentTreeFelling:12-14：`item instanceof ya && !(item instanceof ItemHatchet)`；`ItemBattleAxe extends ya`
			// ⇒ 含战斧、排除短柄斧 ⇒ 端口 {axe, battleaxe}。
			case "mite:tree_felling" -> ("axe".equals(tool) || "battleaxe".equals(tool)) && !"hatchet".equals(tool);
			case "mite:vampiric" -> (isSwordFamily(tool) || "scythe".equals(tool)) && !isSilverOrMithril(stack);
			// R196 EnchantmentDisarming:16-18：canEnchantItem = `item.getClass() == zl.class`（**精确类**；ItemDagger/ItemKnife
			// 为子类但 getClass 不等）⇒ 端口仅 `sword`（不含 dagger/knife）。
			case "mite:disarming" -> "sword".equals(tool);
			case "mite:piercing" -> "pickaxe".equals(tool) || "battleaxe".equals(tool);
			case "mite:butchering" -> "knife".equals(tool) || "dagger".equals(tool);
			default -> false;
		};
	}

	/** R196 {@code aau.a}/各覆写：返回 true 表示已选 a 拒绝候选 b；不能对称化。 */
	public static boolean conflicts(String a, String b) {
		if (a.equals(b)) {
			return true; // aau.a 基类：同附魔不重复
		}

		if (DAMAGE.contains(a) && DAMAGE.contains(b)) {
			return true; // aar.a
		}

		if (PROTECTION.contains(a) && PROTECTION.contains(b) && !FALL.equals(a) && !FALL.equals(b)) {
			return true; // abg.a：保护系互斥，fall 兼容
		}

		if ((LOOT.contains(a) && SILK.equals(b)) || (SILK.equals(a) && "minecraft:fortune".equals(b))) {
			return true; // abe.a 拒 silk；abi.a 仅拒 fortune，允许 looting
		}

		return false;
	}

	private static boolean isSwordFamily(String tool) {
		return "sword".equals(tool) || "dagger".equals(tool) || "knife".equals(tool);
	}

	/** 端口剪刀（R196 `yx` 家族 `mite:*_shears`）或原版 `minecraft:shears`（{@code abi:22-27} `instanceof yx`）。 */
	private static boolean isShears(ItemStack stack) {
		if (stack.is(net.minecraft.world.item.Items.SHEARS)) {
			return true;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id != null && "mite".equals(id.getNamespace()) && id.getPath().endsWith("_shears");
	}

	private static boolean isSilverOrMithril(ItemStack stack) {
		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null || !"mite".equals(id.getNamespace())) {
			return false;
		}

		String path = id.getPath();
		return path.startsWith("silver_") || path.startsWith("mithril_");
	}

	private static String toolType(ItemStack stack) {
		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		return tool == null ? "" : tool.type();
	}
	/**
	 * R196 {@code wasSilkHarvested}（{@code BlockBreakInfo} / {@code jw.java:141-143}）的现代读取：
	 * 手持物是否带 {@code minecraft:silk_touch}（{@code abg} 的精准采集附魔）。
	 *
	 * <p>canonical 里「不可携带 ⇒ 不可精准采集」（{@code aqz:1628-1630}）已由
	 * {@code R196SilkNonCarryableMixin} 在掉落侧落实；本方法只回答「工具有没有这个附魔」。
	 */
	public static int silkLevel(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}

		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		for (java.util.Map.Entry<net.minecraft.core.Holder<Enchantment>, Integer> entry : enchantments.entrySet()) {
			if (entry != null && entry.getKey() != null && entry.getKey().is(Enchantments.SILK_TOUCH)) {
				return entry.getValue();
			}
		}

		return 0;
	}
}
