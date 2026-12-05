package com.mite.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * R196 成就图标解析（工单 #38）：canonical {@code ko.d}（成就的图标 {@code ye}/{@code yc}/{@code aqz}）→ 现代 {@code ItemStack}。
 *
 * <p>数据源 {@code /data/mite/reference/r196_achievements.tsv}（由 {@code tools/extract-r196-achievements.ps1}
 * 机械导出：canonical {@code kp.java} + {@code en_US.lang} + R196→端口 id 桥）。每行
 * {@code name / title / description / icon_kind / icon_port_id / icon_ref}；文件头注释行携带 {@code achievement.get}。
 *
 * <p><b>解析顺序</b>（R196 1.6.4 名 ↔ 现代名的既有落差）：① 精确物品 id；② 精确方块 id → {@code asItem()}；
 * ③ 命名空间互换（{@code minecraft:} ↔ {@code mite:}，覆盖端口把 R196 物品放在 {@code mite:} 命名空间的情形）；
 * ④ 无 → {@link ItemStack#EMPTY}（不伪造）。
 */
public final class MiteAchievementIcons {
	private MiteAchievementIcons() {
	}

	/** R196 {@code awp.a(ko)} 的首行：{@code bkb.a("achievement.get")}（端口走语言表，TSV 值为英文兜底）。 */
	private static String getTextFallback = "Achievement get!";

	private static final Map<String, Row> ROWS = new HashMap<>();
	private static final Map<String, ItemStack> ICONS = new HashMap<>();
	private static boolean loaded;

	public record Row(String name, String title, String description, String iconPortId, String iconRef) {
	}

	public static String getText() {
		load();
		return translate("achievement.get", getTextFallback);
	}

	public static Row row(String name) {
		load();
		return ROWS.get(name);
	}

	/** R196 {@code awp.a} 的次行 = 成就标题（{@code bkb.a(ko.i())} = {@code achievement.<name>}）。 */
	public static String title(String name) {
		Row row = row(name);
		return translate("achievement." + name, row == null ? name : row.title());
	}

	/** R196 {@code awp.b} 的次行 = 成就描述（{@code ko.e()} = {@code achievement.<name>.desc}）。 */
	public static String description(String name) {
		Row row = row(name);
		String key = "achievement." + name + ".desc";
		String text = translate(key, row == null ? "" : row.description());

		// R196 `ko.e()` 调 `bu.a(key)` **不传参** ⇒ canonical 会把 `%1$s` 原样显示（R196 自身占位符缺陷：
		// `achievement.openInventory.desc` 的中/英文均含 `%1$s`，玩家看到「按“%1$s”来打开你的物品栏」）。
		// 端口按用户要求补全：占位符 = **打开物品栏键位**的本地化名称（`Component.keybind`，玩家重绑后随之变化）。
		if (text.contains("%1$s") || text.contains("%s")) {
			return Component.translatable(key, Component.keybind("key.inventory")).getString();
		}

		return text;
	}

	/**
	 * R196 文本走 {@code bkb.a(key)}（1.6.4 {@code StatCollector}）——端口等价的 26.3 语言表查询。
	 * 命中即返回本地化文本；未命中（{@code getOrDefault} 返回键本身）则回退 TSV（R196 {@code en_US} 抽取）值。
	 */
	private static String translate(String key, String fallback) {
		String value = net.minecraft.locale.Language.getInstance().getOrDefault(key);
		return value == null || value.equals(key) ? (fallback == null ? "" : fallback) : value;
	}

	/** R196 {@code awp} 显示的图标（{@code ko.d}）。 */
	public static ItemStack icon(String name) {
		load();

		// 26.3：物品 {@code DataComponentMap} 在数据包加载阶段才绑定；绑定前 {@code new ItemStack(...)} 抛
		// {@code NullPointerException: Components not bound yet}（2026-10-13 19:23 客户端首 tick 崩溃实测，
		// 路径 MiteModClient#tick → MiteAchievementClient#tick → showChallenge → icon(openInventory)）。
		// ⇒ 绑定前一律返回 EMPTY 且**不入缓存**（否则会把空图标永久缓存）。
		if (!areItemComponentsBound()) {
			return ItemStack.EMPTY;
		}

		if (ICONS.containsKey(name)) {
			return ICONS.get(name);
		}

		Row row = ROWS.get(name);
		ItemStack stack = row == null ? ItemStack.EMPTY : resolve(row.iconPortId());
		ICONS.put(name, stack);
		return stack;
	}

	private static void load() {
		if (loaded) {
			return;
		}

		loaded = true;

		try (var in = MiteAchievementIcons.class.getResourceAsStream("/data/mite/reference/r196_achievements.tsv")) {
			if (in == null) {
				return;
			}

			for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
				String stripped = line.strip();

				if (stripped.startsWith("# get\t")) {
					getTextFallback = stripped.substring("# get\t".length());
					continue;
				}

				if (stripped.isBlank() || stripped.startsWith("#") || stripped.startsWith("name\t")) {
					continue;
				}

				String[] parts = stripped.split("\t");

				if (parts.length < 6) {
					continue;
				}

				ROWS.put(parts[0].strip(), new Row(parts[0].strip(), parts[1].strip(), parts[2].strip(),
						parts[4].strip(), parts[5].strip()));
			}
		} catch (IOException ignored) {
			// 资源缺失 → 无图标/默认首行（登记，不伪造）
		}
	}

	private static ItemStack resolve(String id) {
		if (id == null || id.isBlank()) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = item(id);

		if (!stack.isEmpty()) {
			return stack;
		}

		stack = blockItem(id);

		if (!stack.isEmpty()) {
			return stack;
		}

		String swapped = swapNamespace(id);

		if (!swapped.equals(id)) {
			stack = item(swapped);

			if (!stack.isEmpty()) {
				return stack;
			}

			stack = blockItem(swapped);

			if (!stack.isEmpty()) {
				return stack;
			}
		}

		// R196 图标字段为 `yc.<type><Material>`（如 `yc.pickaxeCopper`/`yc.hatchetFlint`），端口物品注册名
		// 为 `<material>_<type>`（`mite:copper_pickaxe`/`mite:flint_hatchet`）。R196→端口 id 桥在部分 `yc.*`
		// 行保留了 R196 顺序（`pickaxe_copper`），直接查找落空 ⇒ 此处补一次「<type>_<material> → <material>_<type>」
		// 候选（仅在直接/换命名空间查找均失败后）。
		stack = resolveReordered(id);

		if (!stack.isEmpty()) {
			return stack;
		}

		return ItemStack.EMPTY;
	}

	/** 端口注册的工具/护甲类型（R196 `xj` 工具 + `wh` 护甲，命名取端口 `<type>` 段）。 */
	private static final java.util.Set<String> PORT_TYPES = java.util.Set.of(
			"pickaxe", "axe", "shovel", "hoe", "sword", "knife", "hatchet", "mattock",
			"battleaxe", "warhammer", "scythe", "shears", "fishing_rod", "club", "cudgel",
			"helmet", "chestplate", "leggings", "boots");

	/** 端口物品材质段（`akc` 材质 + 开局燧石/黑曜石/木）。 */
	private static final java.util.Set<String> PORT_MATERIALS = java.util.Set.of(
			"wood", "flint", "obsidian", "copper", "silver", "gold", "iron", "rusted_iron",
			"mithril", "adamantium", "ancient_metal");

	/** {@code <type>_<material>} → {@code <material>_<type>}（两命名空间都试）；无法重排 → 空。 */
	private static ItemStack resolveReordered(String id) {
		String path = reorderPath(id);

		if (path == null) {
			return ItemStack.EMPTY;
		}

		for (String namespace : new String[] {"minecraft:", "mite:"}) {
			ItemStack stack = item(namespace + path);

			if (!stack.isEmpty()) {
				return stack;
			}

			stack = blockItem(namespace + path);

			if (!stack.isEmpty()) {
				return stack;
			}
		}

		return ItemStack.EMPTY;
	}

	private static String reorderPath(String id) {
		int colon = id.indexOf(':');
		String path = colon < 0 ? id : id.substring(colon + 1);

		for (String material : PORT_MATERIALS) {
			String suffix = "_" + material;

			if (path.length() > suffix.length() && path.endsWith(suffix)) {
				String type = path.substring(0, path.length() - suffix.length());

				if (PORT_TYPES.contains(type)) {
					return material + "_" + type;
				}
			}
		}

		return null;
	}

	private static ItemStack item(String id) {
		Identifier key = Identifier.tryParse(id);

		if (key == null) {
			return ItemStack.EMPTY;
		}

		Item item = BuiltInRegistries.ITEM.getOptional(key).orElse(Items.AIR);
		return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
	}

	private static ItemStack blockItem(String id) {
		Identifier key = Identifier.tryParse(id);

		if (key == null) {
			return ItemStack.EMPTY;
		}

		var block = BuiltInRegistries.BLOCK.getOptional(key).orElse(null);

		if (block == null) {
			return ItemStack.EMPTY;
		}

		Item asItem = block.asItem();
		return asItem == Items.AIR ? ItemStack.EMPTY : new ItemStack(asItem);
	}

	private static String swapNamespace(String id) {
		if (id.startsWith("minecraft:")) {
			return "mite:" + id.substring("minecraft:".length());
		}

		if (id.startsWith("mite:")) {
			return "minecraft:" + id.substring("mite:".length());
		}

		return id;
	}
	private static boolean areItemComponentsBound() {
		try {
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.AIR);
			return true;
		} catch (RuntimeException e) {
			return false;
		}
	}

}
