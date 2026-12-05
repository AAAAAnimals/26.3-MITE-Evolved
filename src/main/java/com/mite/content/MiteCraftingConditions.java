package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/** wd.canPlayerCraftItem→uf.isUpperBodyInWeb→abw.a(AABB,material)。 */
public final class MiteCraftingConditions {
	private MiteCraftingConditions() { }
	public static boolean upperBodyInWeb(Player player) {
		var box = player.getBoundingBox();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		double footY = player.getY(); // jv.getFootPosY:326-327服务端直接返回脚部坐标
		if (player.level().isClientSide()) {
			int footInt = (int) footY;
			if (footY < footInt && footInt - footY < 1.0E-4F) footY = footInt; // uf:1043-1050
		}
		// 原码对max+1做floor并使用严格小于；不使用现代碰撞形状近似。
		for (int x = Mth.floor(box.minX); x < Mth.floor(box.maxX + 1.0); x++) {
			for (int y = Mth.floor(footY + 1.0); y < Mth.floor(box.maxY + 1.0); y++) {
				for (int z = Mth.floor(box.minZ); z < Mth.floor(box.maxZ + 1.0); z++) {
					if (player.level().getBlockState(pos.set(x, y, z)).is(Blocks.COBWEB)) return true;
				}
			}
		}
		return false;
	}
}
