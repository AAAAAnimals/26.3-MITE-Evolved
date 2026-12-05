package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** R196 jw:146-175: only chain after removal, tool wear, and the base harvest. */
@Mixin(ServerPlayerGameMode.class)
public class R196TreeFellingMixin {
	@Unique
	private boolean mite$treeFellingInProgress;

	@Unique
	private static boolean mite$isR196Log(BlockState state) {
		// R196 block id 17, excluding wood and stripped variants.
		return state.is(Blocks.OAK_LOG) || state.is(Blocks.SPRUCE_LOG)
				|| state.is(Blocks.BIRCH_LOG) || state.is(Blocks.JUNGLE_LOG);
	}

	@WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"), require = 1)
	private void mite$treeFelling(Block block, ServerLevel level, ServerPlayer player, BlockPos pos,
			BlockState state, BlockEntity blockEntity, ItemStack destroyedWith, Operation<Void> original) {
		original.call(block, level, player, pos, state, blockEntity, destroyedWith);
		if (this.mite$treeFellingInProgress || !mite$isR196Log(state)) {
			return;
		}

		// The original tool may have broken while harvesting the base log.
		ItemStack held = player.getMainHandItem();
		int felling = held.isEmpty() ? 0 : MiteEnchantments.itemLevel(held, "mite:tree_felling");
		if (felling <= 0) {
			return;
		}

		this.mite$treeFellingInProgress = true;
		try {
			for (int dy = 1; dy <= felling; dy++) {
				BlockPos above = pos.above(dy);
				if (!mite$isR196Log(level.getBlockState(above))) {
					break;
				}
				((ServerPlayerGameMode) (Object) this).destroyBlock(above);
			}
		} finally {
			this.mite$treeFellingInProgress = false;
		}
	}
}
