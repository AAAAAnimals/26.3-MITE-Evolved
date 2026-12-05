package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.TntBlock;

/**
 * A-376：R196 gu.java:5-25 —— 前方为空气：放火并损耗 1；前方 TNT：点燃并移除（不损耗）；
 * 其它：仅置失败标记 b=false（不损耗）。gu.b 初值 true 且从不复位，故此处不在成功路径重新 setSuccess(true)。
 */
public final class R196FlintAndSteelDispenser {
	private R196FlintAndSteelDispenser() {}

	public static void register() {
		DispenserBlock.registerBehavior(Items.FLINT_AND_STEEL, new OptionalDispenseItemBehavior() {
			@Override
			protected ItemStack execute(BlockSource source, ItemStack stack) {
				ServerLevel level = source.level();
				Direction facing = source.state().getValue(DispenserBlock.FACING);
				BlockPos target = source.pos().relative(facing);
				if (level.getBlockState(target).isAir()) {
					level.setBlockAndUpdate(target, Blocks.FIRE.defaultBlockState());
					stack.hurtAndBreak(1, level, null, item -> {});
				} else if (level.getBlockState(target).getBlock() instanceof TntBlock) {
					TntBlock.prime(level, target);
					level.removeBlock(target, false);
				} else {
					this.setSuccess(false);
				}
				return stack;
			}
		});
	}
}
