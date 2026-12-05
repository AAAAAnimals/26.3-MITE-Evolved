package com.mite.content;

import java.util.function.Consumer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class MiteNetherWartHarvest {
	private MiteNetherWartHarvest() {}

	/** apl:79-89, aqz:1302-1338. A real spawn consumes its position draws before the next roll. */
	public static void emit(RandomSource random, BlockState state, int fortune, Consumer<ItemStack> drop) {
		int quantity = 1;
		if (state.getValue(NetherWartBlock.AGE) >= 3) {
			quantity = 2 + random.nextInt(3);
			if (fortune > 0) {
				quantity += random.nextInt(fortune + 1);
			}
		}
		for (int i = 0; i < quantity; i++) {
			if (random.nextFloat() < 1.0F) {
				drop.accept(new ItemStack(Items.NETHER_WART));
			}
		}
	}
}
