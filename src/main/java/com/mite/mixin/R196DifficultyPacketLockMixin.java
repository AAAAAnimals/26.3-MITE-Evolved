package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196DifficultyPacketLockMixin {
	@WrapOperation(method = "handleLockDifficulty", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/MinecraftServer;setDifficultyLocked(Z)V"))
	private void mite$preventUnlockPacket(MinecraftServer server, boolean locked, Operation<Void> original) {
		if (locked) original.call(server, true);
	}
}
