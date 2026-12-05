package com.mite.mixin;

import com.mite.content.MiteChunkFlags;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Carries R196 adr.k across the host ProtoChunk -> LevelChunk replacement. */
@Mixin(LevelChunk.class)
public abstract class R196UnderworldPopulationStateMixin {
	@Inject(
			method = "<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ProtoChunk;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;)V",
			at = @At("RETURN"))
		private void mite$copyUnderworldPopulatedFlag(ServerLevel level, ProtoChunk protoChunk,
				LevelChunk.PostLoadProcessor postLoad, CallbackInfo ci) {
		Boolean populated = ((AttachmentTarget) protoChunk).getAttached(MiteChunkFlags.UNDERWORLD_POPULATED);
		if (populated != null) {
			((AttachmentTarget) (Object) this).setAttached(MiteChunkFlags.UNDERWORLD_POPULATED, populated);
		}
	}
}
