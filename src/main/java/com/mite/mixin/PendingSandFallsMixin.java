package com.mite.mixin;

import com.mite.content.MitePendingSandFallOperations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** js chunk tick -> adr pending sand falls; implementation lives outside the mixin. */
@Mixin(ServerLevel.class)
public abstract class PendingSandFallsMixin {
	@Inject(method = "tickChunk", at = @At("HEAD"))
	private void mite$pendingSand(LevelChunk chunk, int randomTickSpeed, CallbackInfo ci) {
		MitePendingSandFallOperations.perform((ServerLevel) (Object) this, chunk);
	}
}
