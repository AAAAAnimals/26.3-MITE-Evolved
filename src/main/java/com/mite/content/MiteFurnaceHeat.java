package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

/**
 * MITE 熔炉热量系统（R111/R116/R163/R177）。
 *
 * <p>出处：反编译源码 {@code asg.java}（TileEntityFurnace）与
 * {@code BlockFurnace*.java}（各材质熔炉的 {@code getMaxHeatLevel}）。
 *
 * <p>规则：
 * <ul>
 *   <li>熔炉材质决定能放入的最高热度燃料：粘土 1、圆石/原版熔炉 2、硬化粘土 1、
 *       砂岩 1、地狱岩 4、黑曜石 3（{@code asg.getMaxHeatLevel}）。</li>
 *   <li>燃料热度（{@code Item#getHeatLevel}）：木/木炭 1、煤 2、煤炭块 2、岩浆桶 3、烈焰棒 4。</li>
 *   <li>冶炼所需热度（{@code asg.getHeatLevelRequired}）：艾德曼 4、秘银 3、
 *       其余可冶炼矿石（铜/银/铁/金/钻石/绿宝石/青金石/红石/石英）2、普通物品 1。</li>
 * </ul>
 */
public final class MiteFurnaceHeat {
	private MiteFurnaceHeat() {
	}

	private static final Map<Block, Integer> FURNACE_MAX_HEAT = new HashMap<>();

	public static void registerFurnace(Block block, int maxHeat) {
		if (block != null) {
			FURNACE_MAX_HEAT.put(block, maxHeat);
		}
	}

	public static void registerFurnace(String name, int maxHeat) {
		registerFurnace(BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mite", name)), maxHeat);
	}

	/** 熔炉材质允许的最高热度；0 表示这不是 MITE 熔炉（不做热量限制）。 */
	public static int furnaceMaxHeat(Block block) {
		return FURNACE_MAX_HEAT.getOrDefault(block, 0);
	}

	/** 燃料热度（MITE {@code Item#getHeatLevel}）。 */
	public static int fuelHeat(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}

		Item item = stack.getItem();

		if (item == Items.BLAZE_ROD) {
			return 4;
		}

		if (item == Items.LAVA_BUCKET) {
			return 3;
		}

		// 任意材质岩浆桶（canonical wr.getHeatLevel:269-271 = 3）。
		if (item instanceof MiteAncientMetalBucket bucket
				&& bucket.content() == MiteAncientMetalBucket.Content.LAVA) {
			return 3;
		}

		if (item == Items.COAL || item == Items.COAL_BLOCK) {
			return 2;
		}

		// 木炭在 MITE 里只算 1（wt.java：煤子类型 1 = 木炭）。
		if (item == Items.CHARCOAL) {
			return 1;
		}

		// yc:1465-1470：查R196燃料时长，不查现代组件。
		return MiteFurnaceFuel.burnTime(stack) > 0 ? 1 : 0;
	}

	/**
	 * 该物品冶炼所需的最低热度。
	 * {@code asg:210-225} 对未列出的普通物品明确返回1，而不是0；0仅表示空输入。
	 */
	public static int requiredHeat(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		// asg:221-222：砂岩需要2级热度，不属于矿石命名分支。
		if (stack.is(Items.SANDSTONE)) return 2;

		if (id == null || !id.getPath().endsWith("_ore")) {
			return 1;
		}

		String path = id.getPath();
		String metal = path.substring(0, path.length() - "_ore".length());

		return switch (metal) {
			case "adamantium" -> 4;
			case "mithril" -> 3;
			case "coal" -> 1;
			case "copper", "silver", "iron", "gold", "nether_gold", "diamond", "emerald", "lapis", "redstone", "quartz", "nether_quartz" -> 2;
			// asg:224：未列出的物品返回1，不按名称猜测材料热度。
			default -> 1;
		};
	}
}
