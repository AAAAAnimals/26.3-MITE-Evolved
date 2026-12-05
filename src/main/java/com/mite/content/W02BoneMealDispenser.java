package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;

/** gv.b:17-40, gv.a:46-51; successful growCrop already consumes exactly one. */
public final class W02BoneMealDispenser {
	private W02BoneMealDispenser() {}

	public static void register() {
		DispenserBlock.registerBehavior(Items.BONE_MEAL, new OptionalDispenseItemBehavior() {
			@Override
			protected ItemStack execute(BlockSource source, ItemStack stack) {
				var level = source.level();
				BlockPos front = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
				for (int dy = 0; dy >= -1 && (dy != 0 || MiteBlockSolidity.isAirOrPassableBlock(level, front.offset(0, dy, 0), false)); dy--) {
					BlockPos target = front.offset(0, dy, 0);
					if (BoneMealItem.growCrop(stack, level, target)) {
						if (level.getBlockState(target).is(Blocks.FARMLAND)) target = target.above();
						level.levelEvent(2005, target, 0);
						return stack;
					}
					if (dy < 0 && !MiteBlockSolidity.isAirOrPassableBlock(level, target, false)) break;
				}
				// gv.b never restores the success flag after a failed dispense.
				this.setSuccess(false);
				return stack;
			}
		});
	}
}
