package com.mite.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * R196 村民交易（{@code ub.q(int profession):306-423} + 辅助 {@code a/b:429-470} + 存量/价格表 {@code bB/bC:552-622}）。
 *
 * <pre>
 * a(list, itemId, rand, prob)（买入）: if (rand.nextFloat() &lt; prob) list.add(abl(stack(itemId, bB), 1 emerald));
 * b(list, itemId, rand, prob)（卖出）: if (rand.nextFloat() &lt; prob) {
 *     int cost = c(itemId, bC);                       // 绿宝石数（负 = 反向）
 *     if (cost &lt; 0) list.add(abl(1 emerald, -cost 个 itemId));
 *     else          list.add(abl(cost 个 emerald, 1 个 itemId));
 * }
 * stack(itemId): 数量 = bB 区间随机（a() 若 a&gt;=b 取 a，否则 a + nextInt(b-a)）
 * 空表兜底：if (list.isEmpty()) a(list, yc.r(金锭), rand, 1.0F)
 * Collections.shuffle(list); 取前 par1 条加入 offers（初始 q(1) = 1 条）
 * </pre>
 *
 * <p>职业 0..4 的表见 {@link #buildPool}。R196 {@code abl} 默认 {@code maxUses = 7}。
 *
 * <p>概率折叠 {@code p(float)}（{@code ub.p:301-304}，{@code bA = (float)Math.sqrt((float)现有条数) * 0.2F}）**对全部**条目生效，
 * 含三处特殊交易（职业 0 砂砾→燧石 {@code ub:328}、职业 1 附魔书 {@code ub:340}、职业 2 附魔服务 {@code ub:358}）；
 * 空表兜底 {@code 1.0F} 是唯一不经 {@code p()} 的项（canonical {@code ub:411-413} 原文）。
 *
 * <p><b>登记（近似/未完成）</b>：①R196 {@code Collections.shuffle} 用全局 {@code java.util.Random}（非实体随机源），
 * 端口沿用（非确定）；②{@code abl} 的 XP 值未在 R196 该路径显式设置 → 端口取 2。
 * （O-194 已补 `mite:iron_dagger`：canonical {@code ub:382} 的 {@code yc.daggerIron}，价格 {@code ub:613} 4..6。）
 */
public final class MiteVillagerTrades {
	private MiteVillagerTrades() {
	}

	private static final String EMERALD = "minecraft:emerald";

	/** R196 aau.c:153-163: non-null aau.b entries in ascending legacy id order.
	 * Only the librarian book pool uses this order; modern numeric ids and holders stay intact. */
	private static final List<String> CANONICAL_BOOK_ORDER = List.of(
			"mite:protection", "mite:fire_protection", "mite:fall_protection",
			"mite:explosion_protection", "mite:projectile_protection", "minecraft:respiration",
			"minecraft:aqua_affinity", "minecraft:thorns", "minecraft:sharpness",
			"minecraft:smite", "minecraft:bane_of_arthropods", "minecraft:knockback",
			"minecraft:fire_aspect", "minecraft:looting", "mite:digging",
			"minecraft:silk_touch", "minecraft:unbreaking", "minecraft:fortune",
			"minecraft:power", "minecraft:punch", "minecraft:flame", "mite:arrow_recovery",
			"mite:stun", "mite:fishing_fortune", "mite:fertility", "mite:tree_felling",
			"mite:vampiric", "mite:speed", "mite:regeneration", "mite:free_action",
			"mite:quickness", "mite:true_flight", "mite:poison", "mite:disarming",
			"mite:piercing", "mite:harvesting", "mite:butchering", "mite:endurance");

	/** R196 {@code bB}（存量区间）。 */
	private static final Map<String, int[]> STOCK = new HashMap<>();

	/** R196 {@code bC}（价格区间，负值 = 反向交易）。 */
	private static final Map<String, int[]> COST = new HashMap<>();

	// 存量区间 = R196 `ub.addToVillagerStockList:530-540` **按 MITE 物品堆叠上限夹取后的生效值**
	// （2026-10-29 W11-16）：MITE 上限 coal=16 / ItemIngot=8 / ItemMeat=16 / 普通物品=16 / 种子=64。
	// 直接写生效值，避免用 26.3 的 `getMaxStackSize()`（64）去夹而把 16..24 变成 16..23。
	static {
		stock("minecraft:coal", 16, 16);
		stock("minecraft:iron_ingot", 4, 8);
		stock("minecraft:gold_ingot", 4, 8);
		stock("minecraft:paper", 24, 36);
		stock("minecraft:book", 11, 13);
		stock("minecraft:written_book", 1, 1);
		stock("minecraft:ender_pearl", 3, 4);
		stock("minecraft:ender_eye", 2, 3);
		stock("minecraft:porkchop", 14, 16);
		stock("minecraft:beef", 14, 16);
		stock("minecraft:chicken", 14, 16);
		stock("minecraft:cooked_cod", 9, 13);
		stock("minecraft:wheat_seeds", 34, 48);
		stock("minecraft:melon_seeds", 30, 38);
		stock("minecraft:pumpkin_seeds", 30, 38);
		stock("minecraft:wheat", 16, 16);
		stock("minecraft:white_wool", 14, 16);
		stock("minecraft:rotten_flesh", 16, 16);
		stock("minecraft:mutton", 14, 16);

		cost("minecraft:flint_and_steel", 3, 4);
		cost("minecraft:shears", 3, 4);
		cost("minecraft:iron_sword", 7, 11);
		cost("minecraft:iron_axe", 6, 8);
		cost("minecraft:iron_pickaxe", 7, 9);
		cost("minecraft:iron_shovel", 4, 6);
		cost("minecraft:iron_hoe", 4, 6);
		cost("minecraft:iron_boots", 4, 6);
		cost("minecraft:iron_helmet", 4, 6);
		cost("minecraft:iron_chestplate", 10, 14);
		cost("minecraft:iron_leggings", 8, 10);
		cost("minecraft:chainmail_helmet", 5, 7);
		cost("minecraft:chainmail_chestplate", 11, 15);
		cost("minecraft:chainmail_leggings", 9, 11);
		cost("minecraft:chainmail_boots", 5, 7);
		cost("minecraft:bread", -4, -2);
		// R196 `yc.bh`（`new xx(104, akc.fruit, 1, 1, 1000, ...).b("melon")`，cv = 256+104 = 360
		// = 原版 Item.melon 甜瓜片）⇒ 现代承载必须是 `melon_slice`（食物表 MiteFoodValues.java:75 同判据）。
		// 2026-10-29 W11-01 修正：原写 `minecraft:melon`（西瓜**方块**物品）与 canonical 不符。
		cost("minecraft:melon_slice", -8, -4);
		cost("minecraft:apple", -8, -4);
		cost("minecraft:cookie", -10, -7);
		cost("minecraft:glass", -5, -3);
		cost("minecraft:bookshelf", 3, 4);
		cost("minecraft:leather_chestplate", 4, 5);
		cost("minecraft:leather_boots", 2, 4);
		cost("minecraft:leather_helmet", 2, 4);
		cost("minecraft:leather_leggings", 2, 4);
		cost("minecraft:saddle", 6, 8);
		cost("minecraft:redstone", -4, -1);
		cost("minecraft:compass", 10, 12);
		cost("minecraft:clock", 10, 12);
		cost("minecraft:glowstone", -3, -1);
		cost("minecraft:cooked_porkchop", -7, -5);
		cost("minecraft:cooked_beef", -7, -5);
		cost("minecraft:cooked_chicken", -8, -6);
		cost("minecraft:ender_eye", 7, 11);
		cost("mite:flint_arrow", -12, -8);
		cost("mite:copper_pickaxe", 7, 9);
		cost("mite:copper_shovel", 4, 6);
		cost("mite:copper_axe", 6, 8);
		cost("mite:copper_hoe", 4, 6);
		cost("mite:copper_dagger", 4, 6);
		cost("mite:copper_sword", 7, 11);
		cost("mite:copper_helmet", 4, 6);
		cost("mite:copper_chestplate", 10, 14);
		cost("mite:copper_leggings", 8, 10);
		cost("mite:copper_boots", 4, 6);
		cost("mite:iron_dagger", 4, 6); // ub:613 yc.daggerIron mh(4, 6)
		cost("mite:copper_helmet_chain", 5, 7);
		cost("mite:copper_chestplate_chain", 11, 15);
		cost("mite:copper_leggings_chain", 9, 11);
		cost("mite:copper_boots_chain", 5, 7);
		cost("minecraft:cooked_mutton", -7, -5);
	}

	private static void stock(String id, int min, int max) {
		STOCK.put(id, new int[]{min, max});
	}

	private static void cost(String id, int min, int max) {
		COST.put(id, new int[]{min, max});
	}

	/** R196 {@code ub.q(int profession)}（职业 0..4）；{@code existingTrades} = 现有交易条数（供 {@code p(float)}）。 */
	public static List<MerchantOffer> buildPool(int profession, RandomSource random, int existingTrades,
			net.minecraft.core.RegistryAccess registryAccess) {
		List<MerchantOffer> list = new ArrayList<>();

		switch (profession) {
			case 0 -> {
				buy(list, "minecraft:wheat", random, p(0.9F, existingTrades));
				buy(list, "minecraft:white_wool", random, p(0.5F, existingTrades));
				buy(list, "minecraft:chicken", random, p(0.5F, existingTrades));
				buy(list, "minecraft:cooked_cod", random, p(0.4F, existingTrades));
				sell(list, "minecraft:bread", random, p(0.9F, existingTrades));
				// canonical `ub.java:321` `b(var2, yc.bh.cv, this.ab, this.p(0.3F))` —— `yc.bh` = 甜瓜片（见 COST 表同上）。
				sell(list, "minecraft:melon_slice", random, p(0.3F, existingTrades));
				sell(list, "minecraft:apple", random, p(0.3F, existingTrades));
				sell(list, "minecraft:cookie", random, p(0.3F, existingTrades));
				sell(list, "minecraft:shears", random, p(0.3F, existingTrades)); // ub.java:324 yc.bg = shears (端口旧为 glass)
				sell(list, "minecraft:flint_and_steel", random, p(0.3F, existingTrades));
				sell(list, "minecraft:cooked_chicken", random, p(0.3F, existingTrades));
				sell(list, "mite:flint_arrow", random, p(0.5F, existingTrades));

				if (random.nextFloat() < p(0.5F, existingTrades)) { // ub.java:328 this.p(0.5F)
					list.add(offer(stack("minecraft:gravel", 4), emerald(1), stack("minecraft:flint", 4 + random.nextInt(2))));
				}
			}
			case 1 -> {
				buy(list, "minecraft:paper", random, p(0.8F, existingTrades));
				buy(list, "minecraft:book", random, p(0.8F, existingTrades));
				buy(list, "minecraft:written_book", random, p(0.3F, existingTrades));
				sell(list, "minecraft:bookshelf", random, p(0.8F, existingTrades));
				sell(list, "minecraft:glass", random, p(0.2F, existingTrades));
				sell(list, "minecraft:compass", random, p(0.2F, existingTrades));
				sell(list, "minecraft:clock", random, p(0.2F, existingTrades));

				if (random.nextFloat() < p(0.07F, existingTrades)) { // ub.java:340 this.p(0.07F)
					// R196 ub.java:340-346：附魔书交易——1 本书 + N 绿宝石 → 随机附魔书
					// 随机流：nextInt(aau.c.length) → ls.a(rand,1,numLevels) → nextInt(5 + 等级×10)
					List<MiteEnchantData.Entry> bookPool = MiteEnchantData.allEntries(registryAccess);
					// Uniform membership alone does not preserve the identity selected by the same RNG index.
					bookPool.sort(java.util.Comparator.comparingInt(entry -> {
						int rank = CANONICAL_BOOK_ORDER.indexOf(entry.r196Id());
						return rank < 0 ? Integer.MAX_VALUE : rank;
					}));

					if (!bookPool.isEmpty()) {
						MiteEnchantData.Entry pick = bookPool.get(random.nextInt(bookPool.size()));
						int numLevels = Math.max(1, pick.candidate().numLevels());
						// R196 `ls.a(Random,1,numLevels)`（ls.java:而 par1>=par2 时**直接返回 par1 且不消费随机数**），
						// 故 numLevels==1 时不得调用 nextInt（否则随机流错位，影响后续 nextInt(5+lv*10)）。2026-10-29 W11-16。
						int level = numLevels <= 1 ? 1 : 1 + random.nextInt(numLevels);
						int emeralds = 2 + random.nextInt(5 + level * 10) + 3 * level;
						list.add(offer(stack("minecraft:book", 1), emerald(emeralds),
								MiteMobEnchant.enchantedBook(pick.holder(), level)));
					}
				}
			}
			case 2 -> {
				// ub.java:349-351：末影之眼 0.3 → 红石 0.4 → 萤石 0.3（顺序即随机门顺序）
				sell(list, "minecraft:ender_eye", random, p(0.3F, existingTrades));
				sell(list, "minecraft:redstone", random, p(0.4F, existingTrades));
				sell(list, "minecraft:glowstone", random, p(0.3F, existingTrades));

				for (String id : new String[]{"mite:copper_sword", "minecraft:iron_sword",
						"mite:copper_chestplate", "minecraft:iron_chestplate", "mite:copper_axe",
						"minecraft:iron_axe", "mite:copper_pickaxe", "minecraft:iron_pickaxe"}) {
					if (random.nextFloat() < p(0.05F, existingTrades)) { // ub.java:358 this.p(0.05F)
						// R196 ub.java:356-361：附魔服务——1 件装备 + 2..4 绿宝石 → 该装备的附魔副本
						// （aaw.a(rand, copy, 5 + nextInt(15))；参数求值顺序：先 nextInt(3) 再 nextInt(15)）
						int emeralds = 2 + random.nextInt(3);
						ItemStack base = stack(id, 1);
						ItemStack enchanted = MiteMobEnchant.apply(random, registryAccess, stack(id, 1),
								5 + random.nextInt(15));
						list.add(offer(base, emerald(emeralds), enchanted));
					}
				}
			}
			case 3 -> {
				buy(list, "minecraft:coal", random, p(0.7F, existingTrades));
				buy(list, "minecraft:iron_ingot", random, p(0.5F, existingTrades));
				buy(list, "minecraft:gold_ingot", random, p(0.5F, existingTrades));
				sell(list, "minecraft:iron_sword", random, p(0.5F, existingTrades));
				sell(list, "minecraft:iron_axe", random, p(0.3F, existingTrades));
				sell(list, "minecraft:iron_pickaxe", random, p(0.5F, existingTrades));
				sell(list, "minecraft:iron_shovel", random, p(0.2F, existingTrades));
				sell(list, "minecraft:iron_hoe", random, p(0.2F, existingTrades));
				// ub.java:372-375：铁护甲轮转顺序 = 头盔 → 胸甲 → 护腿 → 靴子（旧序把靴子提前）
				sell(list, "minecraft:iron_helmet", random, p(0.2F, existingTrades));
				sell(list, "minecraft:iron_chestplate", random, p(0.2F, existingTrades));
				sell(list, "minecraft:iron_leggings", random, p(0.2F, existingTrades));
				sell(list, "minecraft:iron_boots", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_pickaxe", random, p(0.5F, existingTrades));
				sell(list, "mite:copper_shovel", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_axe", random, p(0.3F, existingTrades));
				sell(list, "mite:copper_hoe", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_dagger", random, p(0.5F, existingTrades));
				sell(list, "mite:copper_sword", random, p(0.5F, existingTrades));
				// ub.java:382：铁匕首（旧端口漏项）
				sell(list, "mite:iron_dagger", random, p(0.5F, existingTrades));
				sell(list, "mite:copper_helmet", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_chestplate", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_leggings", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_boots", random, p(0.2F, existingTrades));
				sell(list, "mite:copper_helmet_chain", random, p(0.1F, existingTrades));
				sell(list, "mite:copper_chestplate_chain", random, p(0.1F, existingTrades));
				sell(list, "mite:copper_leggings_chain", random, p(0.1F, existingTrades));
				sell(list, "mite:copper_boots_chain", random, p(0.1F, existingTrades));
				sell(list, "minecraft:chainmail_helmet", random, p(0.1F, existingTrades));
				sell(list, "minecraft:chainmail_chestplate", random, p(0.1F, existingTrades));
				sell(list, "minecraft:chainmail_leggings", random, p(0.1F, existingTrades));
				sell(list, "minecraft:chainmail_boots", random, p(0.1F, existingTrades));
			}
			case 4 -> {
				buy(list, "minecraft:coal", random, p(0.7F, existingTrades));
				buy(list, "minecraft:porkchop", random, p(0.5F, existingTrades));
				buy(list, "minecraft:beef", random, p(0.5F, existingTrades));
				buy(list, "minecraft:mutton", random, p(0.5F, existingTrades));
				sell(list, "minecraft:saddle", random, p(0.1F, existingTrades));
				sell(list, "minecraft:leather_chestplate", random, p(0.3F, existingTrades));
				sell(list, "minecraft:leather_boots", random, p(0.3F, existingTrades));
				sell(list, "minecraft:leather_helmet", random, p(0.3F, existingTrades));
				sell(list, "minecraft:leather_leggings", random, p(0.3F, existingTrades));
				sell(list, "minecraft:cooked_porkchop", random, p(0.3F, existingTrades));
				sell(list, "minecraft:cooked_beef", random, p(0.3F, existingTrades));
				sell(list, "minecraft:cooked_mutton", random, p(0.3F, existingTrades));
			}
			default -> { }
		}

		if (list.isEmpty()) {
			buy(list, "minecraft:gold_ingot", random, 1.0F); // R196：空表兜底（原始 1.0F，不经 p(float)）
		}

		Collections.shuffle(list); // R196 用全局 Random（登记：非确定）
		return list;
	}

	/** R196 {@code ub.p(float):301-304}（{@code bA = (float)Math.sqrt((float)现有条数) * 0.2F}，&gt; 0.9 折叠回折）。 */
	private static float p(float base, int existingTrades) {
		float value = base + (float) Math.sqrt((float) existingTrades) * 0.2F;
		return value > 0.9F ? 0.9F - (value - 0.9F) : value;
	}

	/** R196 {@code ub.a(abm, itemId, rand, prob):429-433}（买入）。 */
	private static void buy(List<MerchantOffer> list, String id, RandomSource random, float probability) {
		if (random.nextFloat() < probability) {
			ItemStack stack = stack(id, stockCount(id, random));

			if (!stack.isEmpty()) {
				list.add(offer(stack, null, emerald(1)));
			}
		}
	}

	/** R196 {@code ub.b(abm, itemId, rand, prob):444-465}（卖出）。 */
	private static void sell(List<MerchantOffer> list, String id, RandomSource random, float probability) {
		if (random.nextFloat() < probability) {
			int value = costCount(id, random);
			// R196 `ub.b(abm,int,Random,float):452-453,458-459`：成交栈数量按 **物品堆叠上限** 夹取
			// （`if (var6.b > var6.e()) var6.b = var6.e();` / `var5.b` 同理）。
			int itemLimit = Math.max(1, maxStack(id));
			int emeraldLimit = Math.max(1, maxStack(EMERALD));

			if (value < 0) {
				list.add(offer(emerald(1), null, stack(id, Math.min(-value, itemLimit))));
			} else {
				list.add(offer(stack(EMERALD, Math.min(value, emeraldLimit)), null, stack(id, 1)));
			}
		}
	}

	/** R196 {@code ub.b(int, Random):439-442}（存量区间）。 */
	private static int stockCount(String id, RandomSource random) {
		int[] range = STOCK.get(id);
		if (range == null) {
			return 1;
		}
		// R196 `ub.addToVillagerStockList:530-539`：入表时先把 min/max 按**物品堆叠上限**
		// `item.getItemStackLimit(0,0)` 夹取（MITE 物品默认 16），随机区间建在夹取后的端点上。
		// 缺失时 26.3 的 `MerchantOffer.getModifiedCostCount` 虽也会把代价夹到上限，
		// 但 base 值仍写成 19/21 之类，与 R196 存档/显示不一致（2026-10-29 W11 修正）。
		int limit = maxStack(id);
		if (limit > 0) {
			range = new int[]{Math.min(range[0], limit), Math.min(range[1], limit)};
		}
		return range(random, range);
	}

	/** 物品堆叠上限（R196 {@code ye.e()} = {@code Item.getItemStackLimit}）；注册表缺失返回 0。 */
	private static int maxStack(String id) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
		return item == null ? 0 : new ItemStack(item).getMaxStackSize();
	}

	/** R196 {@code ub.c(int, Random):467-470}（价格区间）。 */
	private static int costCount(String id, RandomSource random) {
		int[] range = COST.get(id);
		return range == null ? 1 : range(random, range);
	}

	private static int range(RandomSource random, int[] range) {
		return range[0] >= range[1] ? range[0] : range[0] + random.nextInt(range[1] - range[0]);
	}

	private static ItemStack stack(String id, int count) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
		return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
	}

	private static ItemStack emerald(int count) {
		return stack(EMERALD, count);
	}

	private static MerchantOffer offer(ItemStack buy, ItemStack buyB, ItemStack result) {
		if (buy.isEmpty() || result.isEmpty()) {
			return null;
		}

		// R196 `abl` 只有 buy/buyB/sell/uses/maxUses(=7) 五个字段，**没有 xp、没有 priceMultiplier**：
		//   - 价格在 `ub.q(int)` 生成时由 `bC`/`c(int)` 区间一次性定死，之后永不变化；
		//   - `Villager.java:558 villagerXp += offer.getXp()`、`Villager.java:420` 声望折扣、
		//     `MerchantOffer.java:123-127` 的 `demand*priceMultiplier` 涨价在 R196 均无对应。
		// 故 xp=0、priceMultiplier=0.0F（2026-10-29 修正；原取 2 / 0.05F 为端口自造常数）。
		net.minecraft.world.item.trading.ItemCost costA =
				new net.minecraft.world.item.trading.ItemCost(buy.getItem(), buy.getCount());
		java.util.Optional<net.minecraft.world.item.trading.ItemCost> costB = buyB == null || buyB.isEmpty()
				? java.util.Optional.empty()
				: java.util.Optional.of(new net.minecraft.world.item.trading.ItemCost(buyB.getItem(), buyB.getCount()));
		return new MerchantOffer(costA, costB, result, 7, 0, 0.0F);
	}
}
