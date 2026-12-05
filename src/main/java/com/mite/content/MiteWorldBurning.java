package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * R196 {@code abw.isBoundingBoxBurning(asx, boolean):2856-2876}（世界级「AABB 是否处于燃烧环境」）。
 *
 * <pre>
 * int min_x = bb.getBlockCoordForMinX(); ... max_z = bb.getBlockCoordForMaxZ();
 * for (x..) for (y..) for (z..) {
 *    int block_id = this.a(x, y, z);
 *    if (block_id == aqz.aw.cF || include_lava &amp;&amp; (block_id == aqz.H.cF || block_id == aqz.I.cF)) return true;
 * }
 * return false;
 * </pre>
 *
 * <p>{@code aqz.aw} = 火（{@code BlockFire}）；{@code aqz.H}/{@code aqz.I} = 流动/静止熔岩。R196 无「灵魂火」
 * （端口 {@code remove_blocks.txt} 已移除 {@code minecraft:soul_fire}）⇒ 现代只需 {@code Blocks.FIRE}；
 * 现代熔岩为单一 {@code minecraft:lava} 方块（液面高在 blockstate 内）⇒ {@code Blocks.LAVA} 同时覆盖 H/I。
 *
 * <p>消费点：R196 {@code uh:296-303}（箭在飞行中：自身 AABB 或**半速度偏移**后的 AABB 燃烧 ⇒ {@code d(8)}）。
 * 坐标范围语义：R196 {@code asx:582-599} 使用 floor(min) 与 ceil(max)-1，
 * 扫描次序为 x → y → z（{@code abw:2864-2872}）。
 */
public final class MiteWorldBurning {
	private MiteWorldBurning() {
	}

	public static boolean isBoundingBoxBurning(Level level, AABB box, boolean includeLava) {
		int minX = net.minecraft.util.Mth.floor(box.minX);
		int minY = net.minecraft.util.Mth.floor(box.minY);
		int minZ = net.minecraft.util.Mth.floor(box.minZ);
		int maxX = net.minecraft.util.Mth.ceil(box.maxX) - 1;
		int maxY = net.minecraft.util.Mth.ceil(box.maxY) - 1;
		int maxZ = net.minecraft.util.Mth.ceil(box.maxZ) - 1;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					BlockState state = level.getBlockState(pos.set(x, y, z));
					if (state.is(Blocks.FIRE) || (includeLava && state.is(Blocks.LAVA))) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
