package com.mite.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * MITE 金属强箱的箱体贴图 sprite（R196 每金属 {@code entity/chest/<metal>_single.png}）。
 *
 * <p>26.3 机制：{@code Sheets.CHEST_MAPPER}（{@code SpriteMapper(textures/atlas/chest.png, "entity/chest")}）
 * → {@code SpriteId}；贴图经端口 {@code assets/mite/atlases/chests.json}（{@code directory entity/chest}）
 * 进 chest 图集。R196 `ary:207` 排除 `BlockStrongbox` ⇒ **永不双联** ⇒ 只需 `_single`。
 */
public final class MiteChestSprites {
	/** R196 强箱金属（{@code aqz.java:263-268/284}）。 */
	private static final Map<String, String> METALS = Map.of(
			"copper", "copper",
			"silver", "silver",
			"gold", "gold",
			"iron", "iron",
			"mithril", "mithril",
			"adamantium", "adamantium",
			"ancient_metal", "ancient_metal");

	private static final Map<String, SpriteId> CACHE = new ConcurrentHashMap<>();

	private MiteChestSprites() {
	}

	/** 方块注册名（如 {@code mite:iron_chest}）→ 金属名；非强箱返回 {@code null}。 */
	public static String metalOf(net.minecraft.world.level.block.Block block) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(block);

		if (id == null || !"mite".equals(id.getNamespace())) {
			return null;
		}

		String path = id.getPath();

		if (!path.endsWith("_chest")) {
			return null;
		}

		String prefix = path.substring(0, path.length() - "_chest".length());

		return METALS.get(prefix);
	}

	/** 金属名 → 该金属箱体 sprite（{@code mite:entity/chest/<metal>_single}）。 */
	public static SpriteId sprite(String metal) {
		return CACHE.computeIfAbsent(metal,
				m -> Sheets.CHEST_MAPPER.apply(Identifier.fromNamespaceAndPath("mite", m + "_single")));
	}
}
