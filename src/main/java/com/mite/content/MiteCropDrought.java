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
import net.minecraft.world.level.block.state.BlockState;

/** anr.dropBlockAsEntityItem drought path, apt override, and anr.playCropPopSound. */
public final class MiteCropDrought {
	private MiteCropDrought() {}
	public static void harvest(ServerLevel level, BlockPos pos, BlockState state) {
		MiteCropBlight data = level.getDataStorage().get(MiteCropBlight.TYPE);
		boolean blighted = MiteCropState.isBlighted(state) || data != null && data.isBlighted(pos);
		boolean poisonous = state.is(Blocks.POTATOES) && blighted;
		// apt's poisonous override does not call the drought pop branch in anr.
		if (!poisonous) {
			float pitch = ((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F;
			level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.05F, pitch);
		}
		if (poisonous || !blighted) {
			Item item = poisonous ? Items.POISONOUS_POTATO : state.is(Blocks.WHEAT) ? Items.WHEAT
					: state.is(Blocks.CARROTS) ? Items.CARROT
					: state.is(Blocks.POTATOES) ? Items.POTATO : MiteFoods.ONION_ITEM;
			int quantity = poisonous || state.is(Blocks.WHEAT) ? 1 : Math.random() < 0.25 ? 3 : 2;
			for (int i = 0; i < quantity; i++) {
				level.getRandom().nextFloat(); // aqz:1303 samples even for chance=1.
				Block.popResource(level, pos, new ItemStack(item));
			}
		}
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
	}
}
