package com.mite.mixin.client;

import com.mite.content.MiteParticleRng;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * abw:181 / RNG:62-66: initialize the sole first-world table during world construction.
 * bcw:144,843 uses seed 0L for a remote client. Integrated loading assigns the server at
 * Minecraft:2139, waits for isReady at 2159, then opens its login connection at 2174-2181;
 * ClientPacketListener:522 constructs this level only after that sequence.
 * The existing JOIN callback still installs the dynamic current-world seed provider.
 */
@Mixin(ClientLevel.class)
public abstract class W05ClientWorldRngInitMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$initializeFirstClientWorldRng(CallbackInfo ci) {
		if (MiteParticleRng.isInitialized()) return;
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		MiteParticleRng.init(server == null ? 0L : server.overworld().getSeed());
	}
}
