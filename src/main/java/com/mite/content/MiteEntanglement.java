package com.mite.content;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code Curse.entanglement}：受诅咒玩家在**植物/藤蔓材质**方块上移动变慢
 * （{@code of.e:1676-1686}）：
 *
 * <pre>
 * aqz block_at_feet = world.getBlock(footX, footY, footZ);
 * if (block_at_feet != null &amp;&amp; (block_at_feet.cU == akc.l || block_at_feet.cU == akc.k) &amp;&amp; hasCurse(entanglement, true)) {
 *     float slow_down = block_at_feet == aqz.bz ? 0.2F : 0.4F;   // aqz.bz = 藤蔓方块(id 106)
 *     strafe *= slow_down; forward *= slow_down;
 * }
 * </pre>
 *
 * <p>R196 材质：{@code akc.k = "plants"}（{@code BlockPlant}/{@code BlockFlowerMulti}/{@code ane}/{@code anm}/{@code aor}/{@code aqe}）、
 * {@code akc.l = "vine"}（{@code arm}(=藤蔓方块 id 106)/{@code ant}/{@code aqv}）。
 * 端口以现代方块标签/显式集合近似（花/树苗/作物标签 + R196 花载体 {@code mite:flower_*} + 草/蕨/枯木/甘蔗/浆果/茎/藤蔓各变体）。
 *
 * <p><b>登记（未完成）</b>：R196 按**方块材质**判定，端口以标签+显式 id 集合近似；未覆盖的植物类方块不会减速。
 */
public final class MiteEntanglement {
	private MiteEntanglement() {
	}

	/** 脚下方块是否为 R196 「plants」/「vine」材质。 */
	public static boolean isPlantsOrVine(BlockState state) {
		return state.is(BlockTags.FLOWERS)
				|| MiteBlocks.isR196Flower(state)
				|| state.is(BlockTags.SAPLINGS)
				|| state.is(BlockTags.CROPS)
				|| state.is(Blocks.SHORT_GRASS)
				|| state.is(Blocks.FERN)
				|| state.is(Blocks.LARGE_FERN)
				|| state.is(Blocks.TALL_GRASS)
				|| state.is(Blocks.DEAD_BUSH)
				|| state.is(Blocks.SUGAR_CANE)
				|| state.is(Blocks.SWEET_BERRY_BUSH)
				|| state.is(Blocks.NETHER_WART)
				|| state.is(Blocks.MELON_STEM)
				|| state.is(Blocks.PUMPKIN_STEM)
				|| state.is(Blocks.ATTACHED_MELON_STEM)
				|| state.is(Blocks.ATTACHED_PUMPKIN_STEM)
				|| state.is(Blocks.VINE)
				|| state.is(Blocks.CAVE_VINES)
				|| state.is(Blocks.CAVE_VINES_PLANT)
				|| state.is(Blocks.WEEPING_VINES)
				|| state.is(Blocks.WEEPING_VINES_PLANT)
				|| state.is(Blocks.TWISTING_VINES)
				|| state.is(Blocks.TWISTING_VINES_PLANT);
	}

	/** R196 {@code block_at_feet == aqz.bz ? 0.2F : 0.4F}（藤蔓方块 ×0.2）。 */
	public static float slowDown(BlockState state) {
		return state.is(Blocks.VINE) ? 0.2F : 0.4F;
	}
}
