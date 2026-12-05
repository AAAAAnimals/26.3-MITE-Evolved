package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code aqz.canBeCarried:1624-1626}（默认 true）的单一真源（O-272）。
 *
 * <p>数据 = 已出货的 {@code data/mite/reference/r196_block_props.tsv}（221 数据行，{@code can_be_carried}
 * false 66 / true 155），经 {@code data/mite/reference/port_to_r196_ids.tsv}（kind=block）机械 join 到**端口方块 id**。
 * **不**另建手抄白名单；未知方块按 canonical 默认 = **可携带**。
 *
 * <p>语义闭包（逐行）：
 * <ul>
 *   <li>{@code aqz:1628-1630} {@code canSilkHarvest(meta)} = {@code canBeCarried()} ⇒ 不可携带者不可精准采集；</li>
 *   <li>{@code aqz:1632-1634} {@code d_(meta)} 在 {@code !canBeCarried()} 时为 {@code null} ⇒ 不产出自身方块物品；</li>
 *   <li>{@code aqz:1300-1315} 掉落若为不可携带方块 → 用 {@code d_} 替换；替换为 null ⇒ **不掉落**；</li>
 *   <li>{@code aqz:554-577} 不可携带者**不应**有创造栏条目；</li>
 *   <li>{@code ss:209-214} 物品实体：不可携带方块物品**非创造模式不能拾取**。</li>
 * </ul>
 *
 * <p><b>与「便携方块」白名单（{@code isPortable}）无关</b>：那是另一套玩法白名单，二者不可混用。
 */
public final class MiteBlockCarryable {
	private static Map<String, Boolean> CARRYABLE;
	private static final java.util.Set<String> SEPARATE_ITEMS = new java.util.HashSet<>();
	private static final Map<String, Integer> CANONICAL_IDS = new HashMap<>();
	/** port block id -> R196 class overrides its own drop（true = 仍会掉出物品，不得抑制）。 */
	private static Map<String, Boolean> OVERRIDE;
	/** R196 block id -> canonical {@code canBeCarried()}（与 CARRYABLE 同源，按 canonical id 索引；仅供 aqz:562-578 自检）。 */
	private static Map<Integer, Boolean> CANONICAL_CARRYABLE;
	/** {@code (r196 block id << 4) | metadata} -> port id（"" = 映射表明确"无端口 id"）。 */
	private static Map<Integer, String> SUBTYPE_PORTS;

	private MiteBlockCarryable() {
	}

	public static synchronized Map<String, Boolean> table() {
		if (CARRYABLE != null) {
			return CARRYABLE;
		}

		Map<Integer, Boolean> byR196 = new HashMap<>();
		Map<String, Boolean> result = new HashMap<>();

		try (InputStream props = MiteBlockCarryable.class
				.getResourceAsStream("/data/mite/reference/r196_block_props.tsv")) {
			if (props != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(props, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#' || line.startsWith("id\t")) {
						continue;
					}

					String[] cells = line.split("\t", -1);

					if (cells.length < 9 || cells[8].isEmpty()) {
						continue;
					}

					byR196.put(Integer.parseInt(cells[0].trim()), Boolean.parseBoolean(cells[8].trim()));
				}
			}
		} catch (Exception ignored) {
			// 资源缺失 ⇒ 空表 ⇒ 全部按 canonical 默认 true。
		}

		try (InputStream map = MiteBlockCarryable.class
				.getResourceAsStream("/data/mite/reference/port_to_r196_ids.tsv")) {
			if (map != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(map, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') {
						continue;
					}

					String[] cells = line.split("\t", -1);

					if (cells.length < 3) continue;
					if ("item".equals(cells[1])) {
						SEPARATE_ITEMS.add(cells[0].trim());
						continue;
					}
					if (!"block".equals(cells[1])) continue;

					int canonicalId = Integer.parseInt(cells[2].trim());
					Boolean value = byR196.get(canonicalId);
					if (value != null) {
						result.put(cells[0].trim(), value);
						CANONICAL_IDS.put(cells[0].trim(), canonicalId);
					}
				}
			}
		} catch (Exception ignored) {
			// 同上。
		}

		// Join directly in port-id space so every alias sharing the R196 id survives.
		CARRYABLE = result;

		// O-272：drop 覆写表（同样机械派生自 canonical 类；缺省 = 视为"仍会掉出物品"，绝不误删）
		Map<String, Boolean> overrides = new HashMap<>();

		try (InputStream drop = MiteBlockCarryable.class
				.getResourceAsStream("/data/mite/reference/r196_block_carry_drop.tsv")) {
			if (drop != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(drop, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') {
						continue;
					}

					String[] cells = line.split("\t", -1);

					if (cells.length < 4) {
						continue;
					}

					boolean value = Boolean.parseBoolean(cells[2].trim());

					for (String port : cells[3].split(",")) {
						String key = port.trim();

						if (!key.isEmpty()) {
							overrides.put(key, value);
						}
					}
				}
			}
		} catch (Exception ignored) {
			// 缺表 ⇒ OVERRIDE 空 ⇒ dropsNothing() 恒 false（保守，不删任何掉落）。
		}

		OVERRIDE = overrides;
		CANONICAL_CARRYABLE = byR196;
		return CARRYABLE;
	}

	/** canonical 默认 true；仅表内显式 false 的端口方块不可携带。 */
	public static boolean canBeCarried(BlockState state) {
		return canBeCarried(state.getBlock());
	}

	public static boolean canBeCarried(Block block) {
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		return table().getOrDefault(id, Boolean.TRUE);
	}

	/** 该物品是否 = 某个不可携带方块的方块物品（{@code aqz.d_} 返回 null 的那一类）。 */
	public static boolean isNonCarryableBlockItem(ItemStack stack) {
		if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) return false;
		table();
		// yv onion/seeds/food adapters are not R196 zh even when the host needs a BlockItem.
		if (SEPARATE_ITEMS.contains(BuiltInRegistries.ITEM.getKey(item).toString())) return false;
		return dropsNothing(item.getBlock().defaultBlockState());
	}

	/**
	 * 该方块被破坏时是否**什么都不掉**（canonical {@code d_} = null 且**没有** drop 覆写）。
	 *
	 * <p>关键区分（O-272 实测 66 个 false 里 **48 个有 drop 覆写**）：{@code canBeCarried=false} 只说明"不是可携带
	 * 方块"，但门/蛋糕/头颅/熔炉等在 R196 用 {@code dropBlockAsEntityItem} **覆写**掉出了另一个物品；现代把方块与
	 * 物品合并，若按 false 一律删掉落会**删掉这些真实掉落** ⇒ 只有 {@code drop_override=false} 的 18 个才抑制自掉落。
	 */
	public static boolean dropsNothing(BlockState state) {
		return dropsNothing(state.getBlock());
	}

	public static boolean dropsNothing(Block block) {
		if (canBeCarried(block)) {
			return false;
		}

		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		return !OVERRIDE.getOrDefault(id, Boolean.TRUE);
	}

	/** aqz:554-560: registration invariant check, never a creative-content filter. */
	public static java.util.List<String> validateCreativeInventory(java.util.Collection<ItemStack> allCreativeStacks) {
		table();
		java.util.Set<Integer> displayed = new java.util.HashSet<>();
		java.util.Map<Integer, Boolean> registered = new java.util.TreeMap<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			String id = BuiltInRegistries.BLOCK.getKey(block).toString();
			Integer canonicalId = CANONICAL_IDS.get(id);
			if (canonicalId != null) registered.put(canonicalId, CARRYABLE.get(id));
		}
		for (ItemStack stack : allCreativeStacks) {
			if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) continue;
			if (SEPARATE_ITEMS.contains(BuiltInRegistries.ITEM.getKey(item).toString())) continue;
			Integer canonicalId = CANONICAL_IDS.get(BuiltInRegistries.BLOCK.getKey(item.getBlock()).toString());
			if (canonicalId != null) displayed.add(canonicalId);
		}
		java.util.List<String> errors = new java.util.ArrayList<>();
		for (var entry : registered.entrySet()) {
			int id = entry.getKey();
			if (entry.getValue()) {
				if (!displayed.contains(id)) errors.add("No creative tab for [" + id + "]");
			} else if (id != 7 && id != 52 && id != 122 && id != 120 && id != 95 && displayed.contains(id)) {
				errors.add("Creative tab for [" + id + "]");
			}
		}
		return errors;
	}

	/**
	 * aqz:562-579 的 metadata 0..15 段（自检，不是玩法门）。canonical 遍历 R196 方块自己的
	 * {@code isValidMetadata(0..15)}，对每个合法 metadata 取 {@code d_(metadata)}（createStackedBlock）：
	 * <ul>
	 *   <li>返回 null 且 {@code canBeCarried()} ⇒ {@code "can be carried but createStackedBlock() returns null"}；</li>
	 *   <li>返回的 stack 是方块物品且其方块 {@code !canBeCarried()} ⇒ {@code "createStackedBlock() returns a block that cannot be carried"}；</li>
	 *   <li>{@code canSilkHarvest(metadata) && !canBeCarried()} ⇒ {@code "canSilkHarvest but cannot be carried"}
	 *       （canonical {@code aqz:1628-1630} 定义 {@code canSilkHarvest == canBeCarried}，故该支在本类语义下恒假，
	 *       端口以"映射到可携带端口方块但 R196 侧不可携带"作为同义漂移信号）。</li>
	 * </ul>
	 *
	 * <p>端口侧补充两类诊断（这两类在 canonical 里不会出现，属移植数据缺口，故措辞不冒充 canonical 文案）：
	 * <ul>
	 *   <li>有 (id, metadata) 行但 {@code port_id} 为空 ⇒ {@code "has no port mapping"}（R196 变体真实存在，
	 *       26.3 尚无等价方块）；</li>
	 *   <li>同一 R196 方块 id 下多个 metadata 落进同一 {@code port_id} ⇒ {@code "all map to ..., distinct R196 variants collapse"}
	 *       （多变体被压成单方块，变体信息丢失）。</li>
	 * </ul>
	 *
	 * <p>端口数据源：{@code data/mite/reference/r196-creative-tab-port-mapping.tsv} 的
	 * （{@code r196_id}, {@code subtype}) → {@code port_id}。只有"R196 方块 id 且 subtype ∈ 0..15"的行才进入本校验：
	 * 物品 damage（spawn egg 50-56 等）不属 canonical metadata 段；没有映射行的 subtype 视为
	 * {@code isValidMetadata == false}（无数据即不校验，绝不臆造）。
	 */
	public static java.util.List<String> validateMetadataVariants() {
		table();
		loadSubtypePorts();

		java.util.List<String> errors = new java.util.ArrayList<>();

		// 同一 canonical id 下多个 metadata 落进同一端口 id ⇒ 变体信息丢失（canonical 的多变体方块被压成单方块）。
		java.util.Map<Integer, java.util.Map<String, java.util.List<Integer>>> collapses = new java.util.TreeMap<>();

		for (var entry : new java.util.TreeMap<>(SUBTYPE_PORTS).entrySet()) {
			int key = entry.getKey();
			int canonicalId = key >> 4;
			int metadata = key & 15;
			boolean carried = CANONICAL_CARRYABLE.getOrDefault(canonicalId, Boolean.TRUE);
			String port = entry.getValue();

			if (port.isEmpty()) {
				// canonical 的 createStackedBlock(metadata) 在这里并不返回 null（R196 变体真实存在），
				// 缺的是端口侧的等价方块 ⇒ 单独归类为数据缺口，不冒充 canonical 的 null 支。
				if (carried) {
					errors.add("validate: [" + canonicalId + "/" + metadata
							+ "] has no port mapping (R196 variant exists, no 26.3 equivalent block yet)");
				}
				continue;
			}

			collapses.computeIfAbsent(canonicalId, id -> new java.util.TreeMap<>())
					.computeIfAbsent(port, candidate -> new java.util.ArrayList<>())
					.add(metadata);

			net.minecraft.resources.Identifier portId = net.minecraft.resources.Identifier.tryParse(port);
			net.minecraft.world.item.Item item = portId == null
					? net.minecraft.world.item.Items.AIR
					: BuiltInRegistries.ITEM.getOptional(portId).orElse(net.minecraft.world.item.Items.AIR);

			if (!(item instanceof BlockItem blockItem)) continue;

			if (carried && !canBeCarried(blockItem.getBlock())) {
				errors.add("validate: createStackedBlock() returns a block that cannot be carried for ["
						+ canonicalId + "/" + metadata + "]");
			} else if (!carried && canBeCarried(blockItem.getBlock())) {
				errors.add("validate: [" + canonicalId + "/" + metadata + "] canSilkHarvest but cannot be carried");
			}
		}

		for (var idEntry : collapses.entrySet()) {
			for (var portEntry : idEntry.getValue().entrySet()) {
				java.util.List<Integer> metadataSet = portEntry.getValue();

				if (metadataSet.size() > 1) {
					errors.add("validate: [" + idEntry.getKey() + "] metadata " + metadataSet + " all map to "
							+ portEntry.getKey() + " (distinct R196 variants collapse)");
				}
			}
		}

		return errors;
	}

	private static synchronized void loadSubtypePorts() {
		if (SUBTYPE_PORTS != null) {
			return;
		}

		Map<Integer, String> ports = new HashMap<>();

		try (InputStream in = MiteBlockCarryable.class
				.getResourceAsStream("/data/mite/reference/r196-creative-tab-port-mapping.tsv")) {
			if (in != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') {
						continue;
					}

					String[] cells = line.split("\t", -1);

					if (cells.length < 8 || cells[3].isEmpty() || cells[4].isEmpty()) {
						continue;
					}

					int canonicalId;
					int metadata;

					try {
						canonicalId = Integer.parseInt(cells[3].trim());
						metadata = Integer.parseInt(cells[4].trim());
					} catch (NumberFormatException ignored) {
						continue;
					}

					// canonical 只做方块 metadata 0..15；物品 damage 不进入该段。
					if (metadata < 0 || metadata > 15) continue;
					// 只认 R196 方块 id（r196_block_props.tsv 里的 id），避免把物品 id 的 subtype 当 metadata。
					if (!CANONICAL_CARRYABLE.containsKey(canonicalId)) continue;

					int key = (canonicalId << 4) | metadata;
					String port = cells[5].trim();
					String previous = ports.get(key);

					if (previous == null || (previous.isEmpty() && !port.isEmpty())) {
						ports.put(key, port);
					}
				}
			}
		} catch (Exception ignored) {
			// 缺表 ⇒ 空 ⇒ 不报任何 metadata 漂移（保守）。
		}

		SUBTYPE_PORTS = ports;
	}

	/** 自掉落过滤：不可携带**且无 drop 覆写**的方块，其自身物品不得出现在掉落里（canonical {@code d_} = null）。 */
	public static boolean isSelfDropOfNonCarryable(BlockState state, ItemStack stack) {
		// anr:324-362 overrides aqz's default self-drop path. Modern seeds/foods
		// are BlockItems too, but are explicit crop yields, not portable crop blocks.
		if (state.getBlock() instanceof net.minecraft.world.level.block.CropBlock) return false;
		return stack.getItem() instanceof BlockItem item && item.getBlock() == state.getBlock()
				&& dropsNothing(state);
	}
}
