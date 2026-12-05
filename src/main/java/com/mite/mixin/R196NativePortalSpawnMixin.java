package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aps.updateTick:27-41 disables portal mob spawns. MITE portals update their own state independently. */
@Mixin(NetherPortalBlock.class)
public abstract class R196NativePortalSpawnMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$disableNativePortalSpawns(BlockState state, ServerLevel level, BlockPos pos,
			RandomSource random, CallbackInfo ci) {
		ci.cancel(); // The native method only spawns piglins, including for retained vanilla portal blocks.
	}
}
