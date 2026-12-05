package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 aod:41-60 gates opening with abw.isAirOrPassableBlock(..., true).
 * Glass aol -> aoq inherits aqz.isSolid=true; the modern conductor predicate is different.
 *
 * <p>The original HEAD below is deliberately retained for other conductor roofs. Its fixed
 * pitch 1.0F (including its historical inline comment) is NOT canonical: abw:1853-1854
 * consumes two world floats for 0.9F + (f1 + f2) / 10.0F. That older domain remains partial.
 *
 * <p>The wrapper only adds the loaded server, legacy-height, ordinary full glass leaf.
 * It receives the already-evaluated roof state after the host inventory/BE validity gate,
 * never reads it again, and returns true to the existing SUCCESS rejection branch.
 * Cache availability, invalid BE/inventory, client, other roofs and full menu/audio transport
 * remain outside this narrow canonical closure. The old HEAD can still perform host loads.
 */
@Mixin(EnderChestBlock.class)
public class R196EnderChestLockedSoundMixin {
	@WrapOperation(
			method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isRedstoneConductor(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"),
			require = 1)
	private boolean mite$glassEnderChestRoof(BlockState roof, BlockGetter access, BlockPos above,
			Operation<Boolean> original) {
		// A-487: aod:41-60 — every roof goes through abw.isAirOrPassableBlock(x,y+1,z,true):5537-5555
		// (replaces the modern conductor predicate for all roofs); locked sound 0.2F with
		// abw.playSoundEffect two world floats at the float block centre.
		if (!(access instanceof ServerLevel serverLevel)) return original.call(roof, access, above);
		if (com.mite.content.MiteBlockSolidity.isAirOrPassableBlock(serverLevel, above, true)) return false;
		BlockPos chest = above.below();
		float pitch = 0.9F + (serverLevel.getRandom().nextFloat() + serverLevel.getRandom().nextFloat()) / 10.0F;
		serverLevel.playSound(null, (double)(chest.getX() + 0.5F), (double)(chest.getY() + 0.5F),
				(double)(chest.getZ() + 0.5F), MiteSounds.RANDOM_CHEST_LOCKED, SoundSource.BLOCKS, 0.2F, pitch);
		return true;
	}
}