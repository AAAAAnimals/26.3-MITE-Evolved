package com.mite.content;

import java.util.Map;
import java.util.HashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** R196 yc.getBurnTime、zh.getBurnTime/canBurnAsFuelSource、wt、wr。
 * 原材料到现代物品的显式映射；现代COOKING_FUEL组件不是原版可燃资格依据。
 */
public final class MiteFurnaceFuel {
	private MiteFurnaceFuel() { }
	private static final Map<String, Integer> TIMES = new HashMap<>();
	static {
		add(25, "paper");
		add(50, "map", "filled_map"); // wv构造使用akc.paper，yc默认50
		add(100, "stick", "arrow", "book", "writable_book", "written_book", "enchanted_book");
		add(1600, "coal", "charcoal");
		add(16000, "coal_block");
		add(3200, "lava_bucket");
		add(2400, "blaze_rod");
		add(800, "torch", "redstone_torch");
		add(200, "dead_bush");
		// aqz.C/bT/D/O只有oak/spruce/birch/jungle四种原版子类型。
		for (String wood : new String[]{"oak", "spruce", "birch", "jungle"}) {
			add(1600, wood + "_log");
			add(400, wood + "_planks", wood + "_stairs");
			add(200, wood + "_slab", wood + "_sapling");
		}
		// zh.java:147：wood 材质方块走 400；木门物品另有 yc.ax 专用 400 分支。
		// R196 yz 告示牌是 wood 物品，走 yc 默认 200；其唯一载体 oak_sign 在下方精确覆盖。
		// 其余木种 sign 的既有映射不在本批范围，保持原值。
		for (String wood : new String[]{"oak", "spruce", "birch", "jungle"}) {
			add(400, wood + "_button", wood + "_fence", wood + "_fence_gate",
					wood + "_pressure_plate", wood + "_trapdoor", wood + "_door", wood + "_sign");
		}
		add(400, "ladder",
				"chest", "trapped_chest", "crafting_table", "bookshelf", "jukebox", "note_block", "daylight_detector");
		add(200, "bow", "bowl", "fishing_rod", "carrot_on_a_stick");
		// yc:62/64/96/138、yz/wl/xz：含 wood 的物品，均走 yc 默认 200。
		add(200, "oak_sign", "painting", "item_frame", "red_bed");
		add(200, "chest_minecart"); // yc:83 / yj:5-17：iron 构造后 type1 加 wood
		add(1200, "oak_boat"); // wm.getBurnTime:81-82
		for (String material : MiteArrows.MATERIALS) TIMES.put("mite:" + material + "_arrow", 100); // yc:1450
		for (String material : new String[]{"flint", "obsidian", "copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal"}) {
			TIMES.put("mite:tool_table_" + material, 400); // arv构造使用akc.d
		}
		// arv:11-15,56-73: the obsidian log variants also use akc.d.
		for (String wood : new String[]{"spruce", "birch", "jungle"}) {
			TIMES.put("mite:tool_table_obsidian_" + wood, 400);
		}
		TIMES.put("mite:ancient_metal_bow", 200); // wp构造wood，不按强化材质改燃烧时间
		TIMES.put("mite:mithril_bow", 200); // wp构造wood，同上（R196 yc:280 bowMithril）
		// xv/ws：先以 wood 构造，再加钩材质；非 exclusive hasMaterial 保留 wood。
		for (String material : new String[]{"flint", "obsidian", "copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal"}) {
			TIMES.put("mite:" + material + "_fishing_rod", 200);
			TIMES.put("mite:" + material + "_carrot_on_a_stick", 200);
		}

	}
	private static void add(int ticks, String... names) {
		for (String name : names) TIMES.put("minecraft:" + name, ticks);
	}
	public static int burnTime(ItemStack stack) {
		if (stack.isEmpty()) return 0;
		// wr:264-266：所有材质（含古金属/铜/银/金/秘银/艾德曼）的岩浆桶同为3200。
		if (stack.getItem() instanceof MiteAncientMetalBucket bucket
				&& bucket.content() == MiteAncientMetalBucket.Content.LAVA) return 3200;
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		if (id.equals("mite:manure")) return 100; // yc:1448
		if (id.equals("mite:bowl")) return 200; // ItemVessel vessel_material=wood
		// xj:276-278：effective_material == wood 才 200（全木工具；R196 用原版 ID 保留的木锹 yc.u=13 同属此列），
		// 否则只要 ctor xj:14-19 加过木柄（hasWoodenHandle 默认 true）就是 100；无木柄的只有剪刀族 yx:100 ⇒ 0。
		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		if (tool != null) {
			if (id.startsWith("mite:wood_")) return 200;
			return "shears".equals(tool.type()) ? 0 : 100;
		}
		return TIMES.getOrDefault(id, 0);
	}

	/** SlotFuel + we.isLargeItem：黏土炉拒绝大型方块、门、船；已映射小型方块例外。 */
	public static boolean canInsert(net.minecraft.world.level.block.Block block, ItemStack stack) {
		int heat = MiteFurnaceHeat.fuelHeat(stack);
		if (heat <= 0 || heat > MiteFurnaceHeat.furnaceMaxHeat(block)) return false;
		return !MiteFurnaceItems.rejectsLargeItem(block, stack);
	}
}
