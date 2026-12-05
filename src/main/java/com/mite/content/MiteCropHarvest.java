package com.mite.content;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class MiteCropHarvest {
	private MiteCropHarvest() {}

	public static boolean supports(BlockState state) {
		return state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
				|| state.is(MiteBlocks.ONIONS);
	}

	public static boolean isBlighted(ServerLevel level, BlockPos pos, BlockState state) {
		return MiteCropState.isBlighted(state)
				|| level.getDataStorage().computeIfAbsent(MiteCropBlight.TYPE).isBlighted(pos);
	}

	/** R196 anr:337-355 and aqz:1302-1338. A real drop sink consumes position RNG immediately. */
	public static void emitMature(ServerLevel level, BlockState state, ItemInstance tool, Consumer<ItemStack> drop) {
		float chance = 1.0F;
		if (tool instanceof ItemStack stack) {
			var stats = MiteToolStats.of(stack);
			if (stats != null && MiteToolStats.isEffective(stats, state)) {
				chance += MiteEnchantments.itemLevel(stack, "mite:harvesting") / 5.0F * 0.5F;
			}
		}
		int yield = state.is(Blocks.WHEAT) ? 1 : (Math.random() < 0.25 ? 3 : 2);
		Item product = state.is(Blocks.WHEAT) ? Items.WHEAT : state.is(Blocks.CARROTS) ? Items.CARROT
				: state.is(Blocks.POTATOES) ? Items.POTATO : MiteFoods.ONION_ITEM;
		var random = level.getRandom();
		for (int i = 0; i < yield; i++) {
			if (random.nextFloat() < chance) {
				drop.accept(new ItemStack(product));
				if (chance > 1.0F && random.nextFloat() < chance - 1.0F) {
					drop.accept(new ItemStack(product));
				}
			}
		}
	}
}
