package com.mite.content;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** we.isLargeItem；原版小型方块类的已映射物品。 */
public final class MiteFurnaceItems {
	private MiteFurnaceItems() { }
	private static final Set<String> SMALL_BLOCKS = Set.of(
			"torch", "redstone_torch", "oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling",
			"brown_mushroom", "red_mushroom", "short_grass", "fern", "dead_bush",
			"stone_button", "oak_button", "lily_pad", "vine", "oak_sign");
	public static boolean rejectsLargeItem(Block furnace, ItemStack stack) {
		if (furnace == null || stack.isEmpty()
				|| !isId(BuiltInRegistries.BLOCK.getKey(furnace), "mite", "furnace_clay")) return false;
		var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (stack.getItem() instanceof BlockItem) {
			// R196 we.isLargeItem 的小型方块类（arg/aqi/ane/aqv/apj/anf/aro/arm）→ vanilla 已映射物品；
			// R196 花（ane：aqz.ai 蒲公英 / aqz.aj BlockFlowerMulti / ant 枯木）端口忠实载体 = mite:flower_*（非大型，
			// 2026-10-15 GM §3「一律移除」后 vanilla 花已移除 ⇒ 必须显式识别 mite:flower_*）。
			if (id.getNamespace().equals("mite") && id.getPath().startsWith("flower_")) return false;
			return !id.getNamespace().equals("minecraft") || !SMALL_BLOCKS.contains(id.getPath());
		}
		// xk/wm/wl：门、船、床；高版本门和床通常已走BlockItem分支。
		return isId(id, "minecraft", "oak_boat");
	}

	private static boolean isId(net.minecraft.resources.Identifier id, String ns, String path) { // OPT-15
		return id != null && id.getNamespace().equals(ns) && id.getPath().equals(path);
	}
}
