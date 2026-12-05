package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
/**
 * R196 物品/方块**堆叠上限**表（O-180 / O-311）。
 *
 * <p>canonical：方块默认 {@code aqz.java:320} {@code max_stack_size = 4}；物品默认 {@code yc.java:533} {@code cw = 16}；
 * 各族例外由构造器设定（木板 = 8、树叶 = 4、桶空 8 / 满 1 …）。数据来自 {@code data/mite/r196_stack_sizes.txt}
 * （256 个端口 id）。
 *
 * <p><b>O-311 关键修正（GM 用 javap 定死）</b>：26.3 的 {@code ItemStack.getMaxStackSize()} 读的是
 * **实例自己的组件表**（{@code ItemInstance} 默认方法 → {@code getOrDefault(MAX_STACK_SIZE, 1)}），
 * **从不调用** {@code Item.getDefaultMaxStackSize()}，而 {@code Item.components()} 来自 **registry holder**。
 * 因此本类改为：
 * <ul>
 *   <li>表内只存 {@code Identifier -> int}（**纯文本**，解析时不碰注册表 ⇒ 去掉"首次调用过早导致永久残缺"的时序地雷）；</li>
 *   <li>{@link #ofId(Identifier, int)}：按 id 查值，未命中返回 {@code original}；</li>
 *   <li>{@link #of(Item, int)}：**调用时**才把 Item 解析成 id（注册表未完成则返回 original，不缓存）。</li>
 * </ul>
 *
 * <p>真正生效点是 {@code R196ItemComponentsMixin}（把值写进物品级组件表），该表同时被
 * {@code ItemStack} 与 {@code ServerPlaceRecipe} 读取 ⇒ 实例与配方书两边一致。
 */
public final class MiteStackSizes {
	private static final Logger LOGGER = LoggerFactory.getLogger("mite-stack-sizes");

	private MiteStackSizes() {
	}

	/** 表文件路径（jar 内资源）。 */
	public static final String TABLE = "/data/mite/r196_stack_sizes.txt";

	private static Map<Identifier, Integer> cache;

	/** 按 id 查表；未命中返回 {@code original}（<b>不</b>碰注册表）。 */
	public static int ofId(Identifier id, int original) {
		if (id == null) {
			return original;
		}

		Integer size = table().get(id);

		return size == null ? original : size;
	}

	/**
	 * O-311 基线：表 → **可损坏/不可堆叠保持原值** → 方块 4（{@code aqz:320}）→ 其余 16（{@code yc:533}）。
	 *
	 * <p>这正是用户要的：表里没有的 {@code minecraft:oak_log} 之类**不能**继续落回现代的 64。
	 */
	public static int ofId(Identifier id, int original, Item item) {
		Integer hit = id == null ? null : table().get(id);

		if (hit != null) {
			return hit;
		}

		// ItemBowl:3 + ItemVessel:9-10: every registered nonempty bowl uses 4.
		if (id != null && "mite".equals(id.getNamespace()) && id.getPath().startsWith("bowl_")) return 4;

		if (original <= 1) {
			return original; // 工具/护甲等：{@code xj:22 this.d(1)}
		}

		if (item instanceof net.minecraft.world.item.BlockItem blockItem) {
			var block = blockItem.getBlock();
			// One R196 class/id carries multiple modern ids: preserve the shared constructor limits.
			if (block instanceof net.minecraft.world.level.block.SaplingBlock) return 16; // aqi:15
			if (block instanceof net.minecraft.world.level.block.IronBarsBlock) return 16; // aqy:12
			if (block instanceof net.minecraft.world.level.block.FenceBlock
					|| block instanceof net.minecraft.world.level.block.CarpetBlock
					|| block instanceof net.minecraft.world.level.block.BaseRailBlock
					|| block instanceof net.minecraft.world.level.block.BasePressurePlateBlock) return 8;
			if (block instanceof MiteFlowerBlock) return 32; // BlockPlant:11
			if (id != null && "minecraft".equals(id.getNamespace())
					&& (id.getPath().endsWith("_planks") || id.getPath().endsWith("_wool"))) return 8;
			// R196 BlockSlab.java:7 `this.setMaxStackSize(8)`：**单**半砖（含 R196 无对应的现代木材）为 8，
			// 而非方块默认 4（aqz.java:320）。双半砖 BlockDoubleSlab 直接 extends aqz、无此设置 ⇒ 仍 4。
			if (blockItem.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
					&& blockItem.getBlock().defaultBlockState().getOptionalValue(
							net.minecraft.world.level.block.SlabBlock.TYPE)
							.orElse(net.minecraft.world.level.block.state.properties.SlabType.DOUBLE)
							!= net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) {
				return 8;
			}

			return 4; // aqz:320
		}

		return 16; // yc:533
	}
	public static int mappedItemCount() {
		return table().size();
	}

	private static synchronized Map<Identifier, Integer> table() {
		if (cache != null) {
			return cache;
		}

		Map<Identifier, Integer> map = new HashMap<>();

		try (InputStream in = MiteStackSizes.class.getResourceAsStream(TABLE)) {
			if (in == null) {
				cache = map;
				return cache;
			}

			try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') {
						continue;
					}

					String[] parts = line.split("\t");

					if (parts.length < 2) {
						continue;
					}

					Identifier id = Identifier.tryParse(parts[0]);

					if (id == null) {
						continue;
					}

					try {
						// 纯文本解析：这里**不查注册表**，避免"第一次调用过早 ⇒ 永久空表"
						map.put(id, Integer.parseInt(parts[1].trim()));
					} catch (NumberFormatException ignored) {
						// 非数字行跳过
					}
				}
			}
		} catch (Exception e) {
			// 读表失败 ⇒ 保持原版值（不抛，避免加载期崩溃）
			map.clear();
		}

		cache = map;
		LOGGER.info("[MITE] stack-size table mapped {} item ids", mappedItemCount());
		return cache;
	}
}
