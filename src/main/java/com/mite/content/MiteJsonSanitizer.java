package com.mite.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

/**
 * 世界生成 JSON 清洗器：把指向已删内容的字符串替换为安全替代物
 * （方块→石头，实体→僵尸，群系→平原），让世界生成注册表照常解析，而不是整元素被丢弃。
 *
 * <p>避免误伤：跳过「跨注册表引用键」——这些键的值是别的注册表的 id，
 * 可能与被删方块同名（{@code type} 是编解码器分派键，更不能动）。
 *
 * <p><b>刷怪列表</b>：26.3 群系刷怪在 {@code attributes.minecraft:gameplay/natural_mob_spawns.argument.spawns_by_category}
 * （旧版为 {@code spawners}），每个类别是一个 {@code [{type,count,weight}]} 列表；已删实体若仍留在列表里，
 * {@code MobSpawnSettings} 的 {@code promotePartial} 会逐个报错并丢弃该条目（合法条目保留，但日志噪声大）。
 * 这里在清洗阶段**直接移除**指向已删实体的整条 spawn 条目（不是替换成僵尸，避免凭空生成僵尸），
 * 同时移除 {@code spawn_costs} 中已删实体的键。空列表 {@code WeightedList.codec} 使用 {@code listOf()} 可正常解码。
 */
public final class MiteJsonSanitizer {
	private static final String BLOCK_REPLACEMENT = "minecraft:stone";
	/** O-304：loot_table 里被移除的物品一律替换成 air（表能加载，但那一项不掉东西）。 */
	private static final String ITEM_REPLACEMENT = "minecraft:stone"; // 2026-10-22：air 会让 1066 张表解析失败（26.3 物品条目不接受 air）⇒ 回到 stone
	/** O-350：本次清洗的是否 loot_table（决定「物品位」的替换目标：air 还是 stone）。 */
	private static final ThreadLocal<Boolean> LOOT_TABLE_MODE = new ThreadLocal<>();
	private static final String ENTITY_REPLACEMENT = "minecraft:zombie";
	private static final String BIOME_REPLACEMENT = "minecraft:plains";

	/**
	 * O-350：这些键的值是**实体**注册表引用（例如战利品表谓词里的 {@code minecraft:entity_type}）。
	 * 被删实体在这里必须换成另一个**实体**，否则替换成物品 id 会让整张表解析失败
	 * （2026-10-22 上机缺陷 #1：{@code charged_creeper/root} 的 {@code piglin} 被换成 {@code minecraft:stone}）。
	 */
	private static final Set<String> ENTITY_CONTEXT_KEYS = Set.of("minecraft:entity_type", "entity_type");
	/**
	 * O-350：这些键的值是**群系**注册表引用（{@code location_check} 的 {@code biomes}）。
	 * 同理必须换成合法群系（{@code mineshaft}/{@code abandoned_camp} 的表因 {@code sulfur_caves} 等被删群系整表丢弃）。
	 */
	private static final Set<String> BIOME_CONTEXT_KEYS = Set.of("biomes", "biome", "minecraft:biomes", "minecraft:biome");

	private static final Set<String> SKIP_KEYS = Set.of(
			"type",
			"feature", "features", "default", "feature_true", "feature_false",
			"carver", "carvers",
			"structure", "structure_set", "template_pool", "processor_list",
			"noise", "noise_settings", "surface_rule", "density_function",
			"entity", "loot", "tag", "pool", "processor"
	);

	/** 值形如刷怪条目的键：26.3 群系用 {@code spawns_by_category}（按类别分组），结构 {@code spawn_overrides} 用 {@code spawns}（直接列表）。 */
	private static final Set<String> SPAWN_LIST_KEYS = Set.of("spawns_by_category", "spawners", "spawns");

	private MiteJsonSanitizer() {
	}

	public static JsonElement sanitize(JsonElement element, Identifier registry) {
		if (element == null || registry == null) {
			return element;
		}

		if (!"minecraft".equals(registry.getNamespace())
				|| !(registry.getPath().startsWith("worldgen") || registry.getPath().startsWith("loot_table"))) {
			return element;
		}

		LOOT_TABLE_MODE.set(registry.getPath().startsWith("loot_table"));
		try {
			walk(element, null);
		} finally {
			LOOT_TABLE_MODE.remove();
		}
		return element;
	}

	private static void walk(JsonElement element, String parentKey) {
		if (element instanceof JsonObject object) {
			for (Map.Entry<String, JsonElement> entry : new ArrayList<>(object.entrySet())) {
				String key = entry.getKey();
				JsonElement value = entry.getValue();

				// 刷怪列表：移除指向已删实体的整条 spawn 条目（不替换成僵尸）。
				if (SPAWN_LIST_KEYS.contains(key)) {
					// 26.3 群系：{category: [ {type,count,weight}, ... ]}
					if (value instanceof JsonObject categories) {
						for (Map.Entry<String, JsonElement> category : new ArrayList<>(categories.entrySet())) {
							if (category.getValue() instanceof JsonArray list) {
								categories.add(category.getKey(), filterSpawnList(list));
							}
						}

						continue;
					}

					// 结构 spawn_overrides：直接是 [ {type,...}, ... ] 列表
					if (value instanceof JsonArray list) {
						object.add(key, filterSpawnList(list));
						continue;
					}
				}

				// spawn_costs：实体 id 作为对象的「键」，已删实体直接移除该键。
				if ("spawn_costs".equals(key) && value instanceof JsonObject costs) {
					for (String costKey : new ArrayList<>(costs.keySet())) {
						if (isRemovedEntityName(costKey)) {
							costs.remove(costKey);
						}
					}

					continue;
				}

				if ("type".equals(key) || SKIP_KEYS.contains(key)) {
					continue;
				}

				if (isRemovedString(value)) {
					object.add(key, new JsonPrimitive(replacementFor(key, value)));
				} else {
					walk(value, key);
				}
			}
		} else if (element instanceof JsonArray array) {
			for (int i = 0; i < array.size(); i++) {
				JsonElement value = array.get(i);

				if (isRemovedString(value)) {
					array.set(i, new JsonPrimitive(replacementFor(parentKey, value)));
				} else {
					walk(value, parentKey);
				}
			}
		}
	}

	private static JsonArray filterSpawnList(JsonArray list) {
		JsonArray filtered = new JsonArray();

		for (JsonElement spawner : list) {
			if (spawner instanceof JsonObject spawnerObject && isRemovedEntity(spawnerObject.get("type"))) {
				continue;
			}

			filtered.add(spawner);
		}

		return filtered;
	}

	/**
	 * O-350：按**键的注册表语义**决定替换物，而不是一律用石头。
	 *
	 * <ul>
	 *   <li>{@code biomes}/{@code biome} ⇒ {@code minecraft:plains}（被删群系）</li>
	 *   <li>{@code minecraft:entity_type} ⇒ {@code minecraft:zombie}（被删实体）</li>
	 *   <li>其余「物品位」（loot_table）⇒ {@code minecraft:air}（O-304：表能加载但该项不掉东西）</li>
	 *   <li>其余（worldgen）⇒ 群系→平原、实体→僵尸、方块→石头</li>
	 * </ul>
	 */
	private static String replacementFor(String key, JsonElement element) {
		if (key != null && BIOME_CONTEXT_KEYS.contains(key)) {
			return BIOME_REPLACEMENT;
		}
		if (key != null && ENTITY_CONTEXT_KEYS.contains(key)) {
			return ENTITY_REPLACEMENT;
		}
		if (isRemovedBiome(element)) {
			return BIOME_REPLACEMENT;
		}
		// 同一 id 可能既是物品又是实体（cod/trident…）：只有在「不是已删物品」时才当实体处理。
		if (isRemovedEntity(element) && !isRemovedBlock(element)) {
			return ENTITY_REPLACEMENT;
		}
		return Boolean.TRUE.equals(LOOT_TABLE_MODE.get()) ? ITEM_REPLACEMENT : BLOCK_REPLACEMENT;
	}

	private static boolean isRemovedString(JsonElement element) {
		return isRemovedBlock(element) || isRemovedEntity(element) || isRemovedBiome(element);
	}

	private static boolean isRemovedBlock(JsonElement element) {
		if (element instanceof JsonPrimitive primitive && primitive.isString()) {
			String value = primitive.getAsString();
			return MiteContentRemoval.REMOVED.contains(value) || MiteContentRemoval.REMOVED.contains("minecraft:" + value);
		}

		return false;
	}

	private static boolean isRemovedEntity(JsonElement element) {
		if (element instanceof JsonPrimitive primitive && primitive.isString()) {
			return isRemovedEntityName(primitive.getAsString());
		}

		return false;
	}

	private static boolean isRemovedEntityName(String value) {
		return MiteContentRemoval.REMOVED_ENTITIES.contains(value) || MiteContentRemoval.REMOVED_ENTITIES.contains("minecraft:" + value);
	}

	private static boolean isRemovedBiome(JsonElement element) {
		if (element instanceof JsonPrimitive primitive && primitive.isString()) {
			String value = primitive.getAsString();
			return MiteContentRemoval.REMOVED_BIOMES.contains(value) || MiteContentRemoval.REMOVED_BIOMES.contains("minecraft:" + value);
		}

		return false;
	}
}
