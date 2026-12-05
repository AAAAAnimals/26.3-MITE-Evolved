package com.mite.content;

import java.io.IOException;

public final class MitePlayerMaterialLookup {
	private MitePlayerMaterialLookup() {}

	private static java.util.Map<String, Integer> r196BlockIds;
	private static java.util.Map<String, Integer> r196ItemIds;

	private static void loadR196Ids() {
		if (r196BlockIds != null) {
			return;
		}

		r196BlockIds = new java.util.HashMap<>();
		r196ItemIds = new java.util.HashMap<>();

		try (var in = MitePlayerMaterialLookup.class.getResourceAsStream("/data/mite/reference/port_to_r196_ids.tsv")) {
			if (in == null) {
				return;
			}

			for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
				if (line.isBlank() || line.startsWith("#")) {
					continue;
				}

				String[] parts = line.strip().split("\t");

				if (parts.length < 3) {
					continue;
				}

				try {
					int id = Integer.parseInt(parts[2].strip());

					if ("block".equals(parts[1].strip())) {
						r196BlockIds.putIfAbsent(parts[0].strip(), id);
					} else if ("item".equals(parts[1].strip())) {
						r196ItemIds.putIfAbsent(parts[0].strip(), id);
					}
				} catch (NumberFormatException ignored) {
				}
			}
		} catch (IOException ignored) {
			// 资源缺失 → 全部回退端口注册名（登记）
		}
	}

	private static java.util.Map<Integer, String> r196ItemMaterials;
	private static java.util.Map<Integer, String> r196BlockMaterials;

	private static void loadItemMaterials() {
		if (r196ItemMaterials != null) {
			return;
		}

		r196ItemMaterials = new java.util.HashMap<>();
		r196BlockMaterials = new java.util.HashMap<>();

		try (var in = MitePlayerMaterialLookup.class.getResourceAsStream("/data/mite/reference/r196_item_materials.tsv")) {
			if (in == null) {
				return;
			}

			for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
				if (line.isBlank() || line.startsWith("#")) {
					continue;
				}

				String[] parts = line.strip().split("\t");

				if (parts.length < 5) {
					continue;
				}

				try {
					var target = "block".equals(parts[0].strip()) ? r196BlockMaterials : r196ItemMaterials;
					target.put(Integer.parseInt(parts[1].strip()), parts[4].strip());
				} catch (NumberFormatException ignored) {
				}
			}
		} catch (IOException ignored) {
			// 资源缺失 → 空表（登记，不伪造）
		}
	}

	/**
	 * R196 {@code yd.hasMaterial(akc)}：物品的 R196 材质表含该材质（数据来自 canonical 机械导出）。
	 * 端口物品经 {@code port_to_r196_ids.tsv} 映射到 R196 item id 后查 item 材质；方块物品（item id = 方块 id）
	 * 回退查方块材质。无映射或表缺失时返回 false（不伪造）。
	 */
	public static boolean hasR196Material(net.minecraft.world.item.ItemStack stack, String material) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}

		loadR196Ids();
		loadItemMaterials();
		String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		Integer r196 = r196ItemIds.get(key);
		String materials = r196 == null ? null : r196ItemMaterials.get(r196);

		if (materials == null) {
			Integer block = r196BlockIds.get(key);
			materials = block == null ? null : r196BlockMaterials.get(block);
		}

		if (materials == null) {
			return false;
		}

		for (String part : materials.split(",")) {
			if (part.strip().equals(material)) {
				return true;
			}
		}

		return false;
	}

}
