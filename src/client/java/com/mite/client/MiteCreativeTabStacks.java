package com.mite.client;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mite.content.MiteCreativeTabs;
import com.mite.content.MiteEntities;
import com.mite.content.MitePotions;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 缺陷 #2 追加（2026-10-22 董事长上机）：**用 R196 的完整条目替换页签内容**。
 *
 * <p>背景：此前是「往原版页签里 append」，所以：
 * <ul>
 *   <li>26.3 默认塞进「食物与饮品」的药水仍在（R196 药水属于**酿造**页）；</li>
 *   <li>其它现代残留也会混进来，且顺序只能是「原版在前、R196 在后」；</li>
 *   <li>R196 的 53 瓶药水在纯 id 列表里只能折叠成 1 条（26.3 药水是 id + 组件）。</li>
 * </ul>
 *
 * <p>本类把「页签 → 有序 ItemStack 列表」整体算出来，由
 * {@link com.mite.mixin.client.R196CreativeTabDisplayMixin} 在 {@code CreativeModeTab.getDisplayItems()}
 * 返回处**整体替换**：既清掉现代残留、又保持 R196 顺序、并能表达带组件的变体（药水 53 瓶、
 * 刷怪蛋 53 个）。
 */
public final class MiteCreativeTabStacks {
	/** R196 `item.potion`（id 373）在创造栏里的 53 个子类型，顺序 == dump 顺序。 */
	private static final int[] POTION_DAMAGES = {
			0, 8193, 8225, 8257, 16385, 16417, 16449, 8194, 8226, 8258, 16386, 16418, 16450, 8227, 8259, 16419, 16451,
			8196, 8228, 8260, 16388, 16420, 16452, 8261, 8229, 16453, 16421, 8230, 8262, 16422, 16454, 8232, 8264, 16424,
			16456, 8201, 8233, 8265, 16393, 16425, 16457, 8234, 8266, 16426, 16458, 8268, 8236, 16460, 16428, 8238, 8270,
			16430, 16462,
	};

	/**
	 * R196 `ww.addEnchantmentBooksToList`：每页按 {@code aau.b[]} 顺序为「该页所属」的附魔各加一本
	 * 满级附魔书。归属取自 canonical 各附魔类的 {@code isOnCreativeTab}（{@code ww.i}=tools / {@code ww.j}=combat），
	 * 条目编号见 {@code data/mite/reference/r196_enchantments.tsv}（id/port_id/num_levels）。
	 */
	private static final String[] BOOKS_TOOLS = {
			"mite:digging:5", "minecraft:silk_touch:1", "minecraft:unbreaking:5", "mite:fishing_fortune:5",
			"mite:fertility:5", "mite:tree_felling:5", "mite:harvesting:5", "mite:butchering:3",
	};

	private static final String[] BOOKS_COMBAT = {
			"mite:protection:4", "mite:fire_protection:4", "mite:fall_protection:4", "mite:explosion_protection:4",
			"mite:projectile_protection:4", "minecraft:respiration:3", "minecraft:aqua_affinity:1", "minecraft:thorns:3",
			"minecraft:sharpness:5", "minecraft:smite:5", "minecraft:bane_of_arthropods:5", "minecraft:knockback:2",
			"minecraft:fire_aspect:2", "minecraft:looting:3", "minecraft:fortune:3", "minecraft:power:5",
			"minecraft:punch:2", "minecraft:flame:1", "mite:arrow_recovery:5", "mite:stun:5",
			"mite:vampiric:5", "mite:speed:5", "mite:regeneration:5", "mite:free_action:4",
			"mite:quickness:5", "mite:true_flight:5", "mite:poison:5", "mite:disarming:5",
			"mite:piercing:5", "mite:endurance:4",
	};

	/** 页签实例 → 该页的 R196 id 列表（懒构建；页签烘焙发生在客户端 init 之后）。 */
	private static Map<CreativeModeTab, String[]> byTab;

	private MiteCreativeTabStacks() {
	}

	/**
	 * 该页签应显示的完整列表；不属于 R196 十页时返回 {@code null}（保持原版行为）。
	 */
	public static List<ItemStack> forTab(CreativeModeTab tab) {
		String[] ids = idsFor(tab);

		if (ids == null) {
			return null;
		}

		List<ItemStack> stacks = new ArrayList<>(ids.length + 64);
		boolean potionsEmitted = false;

		for (String id : ids) {
			if ("minecraft:potion".equals(id)) {
				// R196 的 53 瓶（含投掷药水）**只展开一次**：dump 里 potion / splash_potion 交替出现，
				// 若每个占位都展开会造成 ×26 重复（2026-10-22 上机反馈「药水重复」）。
				if (!potionsEmitted) {
					potionsEmitted = true;

					for (int damage : POTION_DAMAGES) {
						stacks.add(MitePotions.createStack(damage));
					}
				}

				continue;
			}

			if ("minecraft:splash_potion".equals(id)) {
				continue; // 已包含在上面 53 瓶里（damage 的 16384 位）
			}

			if ("minecraft:enchanted_book".equals(id)) {
				// R196 的满级附魔书（tools 8 / combat 30），按各页附魔归属展开
				for (String book : booksFor(tab)) {
					ItemStack stack = enchantedBook(book);

					if (stack != null) {
						stacks.add(stack);
					}
				}

				continue;
			}

			if (RUNESTONES.contains(id)) {
				// R196 的符文石：16 咒文（metadata 0..15）逐个子类型展开
				for (int rune = 0; rune < 16; rune++) {
					ItemStack stack = runestone(id, rune);

					if (stack != null) {
						stacks.add(stack);
					}
				}

				continue;
			}

			if (tab == tabOf(MiteCreativeTabs.MISC) && "minecraft:experience_bottle".equals(id)) {
				appendSpawnEggs(stacks);
			}
			Item item = itemOf(id);

			if (item != null) {
				stacks.add(new ItemStack(item));
			}
		}

		return stacks;
	}

	/** nt:176-234 / creative dump: eggs occupy one contiguous slot before experience bottles. */
	private static void appendSpawnEggs(List<ItemStack> stacks) {
		for (String id : new String[]{"creeper", "skeleton", "spider", "zombie", "slime", "ghast",
				"zombified_piglin", "enderman", "cave_spider", "silverfish", "blaze", "magma_cube", "bat",
				"witch", "pig", "sheep", "cow", "chicken", "squid", "wolf", "mooshroom", "ocelot", "horse"}) {
			stacks.add(new ItemStack(java.util.Objects.requireNonNull(itemOf("minecraft:" + id + "_spawn_egg"), id)));
		}
		for (String id : new String[]{"ghoul", "wight", "invisible_stalker", "demon_spider", "hellhound",
				"dire_wolf", "wood_spider", "infernal_creeper", "shadow", "fire_elemental", "black_widow",
				"revenant", "earth_elemental", "jelly", "blob", "ooze", "pudding", "vampire_bat",
				"giant_vampire_bat", "longdead", "longdead_guardian", "nightwing", "netherspawn", "copperspine",
				"hoary_silverfish", "clay_golem", "skeleton_lord", "ancient_skeleton_lord", "phase_spider"}) {
			stacks.add(new ItemStack(java.util.Objects.requireNonNull(MiteEntities.SPAWN_EGGS.get(id), id)));
		}
		stacks.add(new ItemStack(Items.VILLAGER_SPAWN_EGG));
	}

	private static final java.util.Set<String> RUNESTONES =
			java.util.Set.of("mite:runestone_mithril", "mite:runestone_adamantium");

	private static final String[] NO_BOOKS = new String[0];

	private static String[] booksFor(CreativeModeTab tab) {
		if (tab == tabOf(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
			return BOOKS_TOOLS;
		}

		if (tab == tabOf(CreativeModeTabs.COMBAT)) {
			return BOOKS_COMBAT;
		}

		return NO_BOOKS;
	}

	/**
	 * 一本满级附魔书（R196 {@code new abb(enchantment, getNumLevels())}）。
	 *
	 * <p>26.3 的附魔是**动态注册表**，Holder 只能从当前世界取；主菜单阶段没有世界 ⇒ 跳过（下次打开就有）。
	 */
	private static ItemStack enchantedBook(String spec) {
		String[] parts = spec.split(":");

		if (parts.length != 3) {
			return null;
		}

		net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();

		if (minecraft.level == null) {
			return null;
		}

		net.minecraft.core.Registry<net.minecraft.world.item.enchantment.Enchantment> registry =
				minecraft.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		java.util.Optional<net.minecraft.core.Holder.Reference<net.minecraft.world.item.enchantment.Enchantment>> holder =
				registry.get(Identifier.fromNamespaceAndPath(parts[0], parts[1]));

		if (holder.isEmpty()) {
			return null;
		}

		ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
		net.minecraft.world.item.enchantment.ItemEnchantments.Mutable mutable =
				new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
						net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
		mutable.set(holder.get(), Integer.parseInt(parts[2]));
		stack.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, mutable.toImmutable());
		return stack;
	}

	/** Append the canonical R196 potion variants to the modern tab that owns each item kind. */
	public static void appendPotions(ResourceKey<CreativeModeTab> target, Item expectedItem) {
		net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(target).register(output -> {
			// Keep the three brewing bases usable by getSubtype, unlike modern preset bottles.
			if (expectedItem == Items.POTION) {
				for (int base : new int[] {16, 32, 64}) output.accept(MitePotions.createStack(base));
			}
			for (int damage : POTION_DAMAGES) {
				ItemStack stack = MitePotions.createStack(damage);
				if (stack.getItem() == expectedItem) output.accept(stack);
			}
		});
	}

	/** 符文石某个咒文（R196 metadata 0..15 → 26.3 blockstate {@code rune}）+ 逐咒文显示名。 */
	public static void appendCustomBooks(String group,
			net.minecraft.resources.ResourceKey<CreativeModeTab> target) {
		String[] books = group.equals("tools") ? BOOKS_TOOLS : group.equals("combat") ? BOOKS_COMBAT : NO_BOOKS;
		CreativeModeTab tab = tabOf(target);
		if (tab == null) return;
		net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(target).register(output -> {
			for (String spec : books) {
				if (!spec.startsWith("mite:")) continue;
				ItemStack stack = enchantedBook(spec);
				if (stack != null) output.accept(stack);
			}
		});
	}

	public static ItemStack runestone(String id, int rune) {
		Item item = itemOf(id);

		if (item == null) {
			return null;
		}

		ItemStack stack = new ItemStack(item);
		net.minecraft.world.item.component.BlockItemStateProperties properties =
				stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
						net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
		stack.set(net.minecraft.core.component.DataComponents.BLOCK_STATE,
				properties.with(com.mite.content.MiteRunestoneBlock.RUNE, rune));

		// Item names carry the metal and rune; CUSTOM_NAME would duplicate the name in the R196 held-name formatter.
		stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
				net.minecraft.network.chat.Component.translatable("item." + id.replace(':', '.')
						+ (rune == 0 ? "" : "_" + rune)));
		return stack;
	}

	private static Item itemOf(String id) {
		Identifier resource = Identifier.tryParse(id);

		if (resource == null) {
			return null;
		}

		Item item = BuiltInRegistries.ITEM.getValue(resource);

		if (item == null || item == Items.AIR) {
			return null;
		}

		// O-272 消费点 ③：canonical aqz:554-577 —— 不可携带方块不应有创造栏条目
		if (item instanceof net.minecraft.world.item.BlockItem blockItem
				&& com.mite.content.MiteBlockCarryable.dropsNothing(blockItem.getBlock())) {
			return null;
		}

		return item;
	}

	private static CreativeModeTab tabOf(ResourceKey<CreativeModeTab> key) {
		return BuiltInRegistries.CREATIVE_MODE_TAB.getValue(key);
	}

	private static String[] idsFor(CreativeModeTab tab) {
		Map<CreativeModeTab, String[]> map = byTab;

		if (map == null) {
			map = new IdentityHashMap<>();
			put(map, CreativeModeTabs.BUILDING_BLOCKS, MiteCreativeTabMembership.BUILDING_BLOCKS);
			put(map, MiteCreativeTabs.DECORATIONS, MiteCreativeTabMembership.DECORATIONS);
			put(map, CreativeModeTabs.REDSTONE_BLOCKS, MiteCreativeTabMembership.REDSTONE_BLOCKS);
			put(map, MiteCreativeTabs.TRANSPORTATION, MiteCreativeTabMembership.TRANSPORTATION);
			put(map, MiteCreativeTabs.MISC, MiteCreativeTabMembership.MISC);
			put(map, CreativeModeTabs.FOOD_AND_DRINKS, MiteCreativeTabMembership.FOOD_AND_DRINKS);
			put(map, CreativeModeTabs.TOOLS_AND_UTILITIES, MiteCreativeTabMembership.TOOLS_AND_UTILITIES);
			put(map, CreativeModeTabs.COMBAT, MiteCreativeTabMembership.COMBAT);
			put(map, MiteCreativeTabs.BREWING, MiteCreativeTabMembership.BREWING);
			put(map, MiteCreativeTabs.MATERIALS, MiteCreativeTabMembership.MATERIALS);
			byTab = map;
		}

		return map.get(tab);
	}

	private static void put(Map<CreativeModeTab, String[]> map, ResourceKey<CreativeModeTab> key, String[] ids) {
		CreativeModeTab tab = tabOf(key);

		if (tab != null) {
			map.put(tab, ids);
		}
	}
}
