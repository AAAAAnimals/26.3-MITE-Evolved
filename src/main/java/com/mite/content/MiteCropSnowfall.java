package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 雪压植物掉落（canonical {@code js.placeSnowfallAt:933-940} → {@code anr.dropBlockAsEntityItem:324-363}
 * 的 {@code wasSnowedUpon()} 分支 / {@code aqq.dropBlockAsEntityItem:289-297}）。
 *
 * <p>R196 只有**作物（{@code anr}）与瓜茎（{@code aqq}）**在被雪覆盖时走该掉落路径（其余方块只放雪层）；
 * 端口旧实现误用 {@code BushBlock || SUGAR_CANE} + {@code destroyBlock(true)}（范围过大且作物无掉落）。
 *
 * <h3>作物（{@code anr:324-363}，含 {@code apt} 土豆覆写）</h3>
 * <ul>
 *   <li>土豆且（枯萎 或 未熟 {@code 0<age<7}）→ 1 毒马铃薯（{@code apt:27-37}，无 pop）；</li>
 *   <li>枯萎 → 0（{@code anr:333-335}）；</li>
 *   <li>{@code growth==0} → 种子 1 个（{@code anr:348-349}）；</li>
 *   <li>未熟（{@code 0<age<7}）→ 0（{@code anr:351-353}）；</li>
 *   <li>成熟 → 收成（小麦 1；胡萝卜/土豆/洋葱 {@code Math.random()<0.25?3:2}），
 *       {@code aqz:1303} 每单位消费一次世界随机；</li>
 *   <li>{@code wasSnowedUpon && num_drops>0} → pop 音（{@code anr:358-360}）。</li>
 * </ul>
 *
 * <h3>瓜茎（{@code aqq:289-297}）</h3>
 * 仅 {@code growth==0} 且被雪压 → pop 音 + 种子 1 个（西瓜茎→西瓜种子 / 南瓜茎→南瓜种子）；否则 0。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteCropSnowfall {
	private MiteCropSnowfall() {}

	/** R196 {@code anr} 作物雪压掉落。 */
	public static void harvestCrop(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.getBlock() instanceof com.mite.content.MiteDeadCropBlock || com.mite.content.MiteCropState.isDead(state)) {
			return;
		}

		MiteCropBlight data = level.getDataStorage().get(MiteCropBlight.TYPE);
		boolean blighted = com.mite.content.MiteCropState.isBlighted(state) || data != null && data.isBlighted(pos);
		int growth = state.getValue(CropBlock.AGE);

		// apt:27-37（土豆覆写）在 anr 的枯萎门之前：枯萎或未熟 → 1 毒马铃薯（先 pop）。
		if (state.is(Blocks.POTATOES) && (blighted || growth > 0 && growth < 7)) {
			playCropPopSound(level, pos);
			level.getRandom().nextFloat(); // aqz:1303 quantity=1/chance=1 仍消费
			Block.popResource(level, pos, new ItemStack(Items.POISONOUS_POTATO));
			return;
		}

		if (blighted) {
			return;
		}

		// BlockOnion 覆写：枯萎或未熟 → 0。
		if (state.is(MiteBlocks.ONIONS) && growth > 0 && growth < 7) {
			return;
		}

		int numDrops = 0;

		if (growth == 0) {
			level.getRandom().nextFloat();
			Block.popResource(level, pos, new ItemStack(seedItem(state)));
			numDrops = 1;
		} else if (growth >= 7) {
			int yield = state.is(Blocks.WHEAT) ? 1 : (Math.random() < 0.25 ? 3 : 2);
			Item product = productItem(state);

			for (int i = 0; i < yield; i++) {
				if (level.getRandom().nextFloat() < 1.0F) {
					Block.popResource(level, pos, new ItemStack(product));
					numDrops++;
				}
			}
		}

		if (numDrops > 0) {
			playCropPopSound(level, pos);
		}
	}

	/** R196 {@code aqq.dropBlockAsEntityItem:289-297} 瓜茎雪压掉落（仅 growth 0）。 */
	public static void harvestStem(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.getValue(StemBlock.AGE) != 0) {
			return;
		}

		playCropPopSound(level, pos);
		level.getRandom().nextFloat(); // aqz:1303
		Item seed = state.is(Blocks.MELON_STEM) || state.is(Blocks.ATTACHED_MELON_STEM)
				? Items.MELON_SEEDS : Items.PUMPKIN_SEEDS; // aqq:302：西瓜茎→西瓜种子 / 南瓜茎→南瓜种子
		Block.popResource(level, pos, new ItemStack(seed));
	}

	/** R196 {@code anr.playCropPopSound}：{@code ITEM_PICKUP} @ 0.05F、pitch {@code (r-r)*0.7+1)*2}。 */
	private static void playCropPopSound(ServerLevel level, BlockPos pos) {
		float pitch = ((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F;
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.05F, pitch);
	}

	/** R196 {@code anr.j()} 种子（端口映射见 {@code StartingPlantDropsMixin} age==0 分支）。 */
	private static Item seedItem(BlockState state) {
		return state.is(Blocks.WHEAT) ? Items.WHEAT_SEEDS
				: state.is(Blocks.CARROTS) ? Items.CARROT
				: state.is(Blocks.POTATOES) ? Items.POTATO : MiteFoods.ONION_ITEM;
	}

	/** R196 {@code anr.k()} 产物。 */
	private static Item productItem(BlockState state) {
		return state.is(Blocks.WHEAT) ? Items.WHEAT
				: state.is(Blocks.CARROTS) ? Items.CARROT
				: state.is(Blocks.POTATOES) ? Items.POTATO : MiteFoods.ONION_ITEM;
	}
}
