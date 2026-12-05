package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteCropState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Capture legacy blight before removeBlock clears its location entry (destroyBlock:287-322). */
@Mixin(ServerPlayerGameMode.class)
public class CropLegacyHarvestMixin {
	@Shadow protected ServerLevel level;
	@ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", ordinal = 0))
	private BlockState mite$captureLegacyBlight(BlockState state, BlockPos pos,
			@com.llamalad7.mixinextras.sugar.Share("mite$removedState") com.llamalad7.mixinextras.sugar.ref.LocalRef<BlockState> captured) {
		BlockState migrated = MiteCropState.migrate(level, pos, state);
		captured.set(migrated);
		return migrated;
	}

	@ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
	private boolean mite$captureRemoval(boolean changed,
			@com.llamalad7.mixinextras.sugar.Share("mite$removed") com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef removed) {
		removed.set(changed);
		return changed;
	}

	@Shadow @org.spongepowered.asm.mixin.Final protected net.minecraft.server.level.ServerPlayer player;

	@org.spongepowered.asm.mixin.injection.Inject(method = "destroyBlock", at = @At("RETURN"))
	private void mite$afterAnySuccessfulRemoval(BlockPos pos,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir,
			@com.llamalad7.mixinextras.sugar.Share("mite$removed") com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef removed,
			@com.llamalad7.mixinextras.sugar.Share("mite$removedState") com.llamalad7.mixinextras.sugar.ref.LocalRef<BlockState> captured) {
		if (!removed.get()) return;
		BlockState state = captured.get();
		if (!player.getAbilities().instabuild && !state.is(net.minecraft.world.level.block.Blocks.TORCH)
				&& !state.is(net.minecraft.world.level.block.Blocks.WALL_TORCH)) {
			com.mite.content.MiteUnderminable.undermineNeighbors(level, pos);
		}
		com.mite.content.MiteAchievementGrant.grantPortalToNether(player, pos);
	}
}
