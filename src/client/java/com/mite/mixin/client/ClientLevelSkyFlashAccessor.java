package com.mite.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** abw.q lightning flash ticks (ClientLevel.skyFlashTime). */
@Mixin(ClientLevel.class)
public interface ClientLevelSkyFlashAccessor {
	@Accessor("skyFlashTime")
	int mite$skyFlashTime();
}