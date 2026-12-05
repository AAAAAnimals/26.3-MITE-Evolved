package com.mite.mixin;

import com.mite.content.MiteStatsSync;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** jv.l_:606-614 is unconditional; its health stream is a separate method (jv.h:860-869). */
@Mixin(ServerPlayer.class)
public class R196MalnourishedSyncMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$sendEveryTick(CallbackInfo ci) {
		MiteStatsSync.sendMalnourished((ServerPlayer) (Object) this);
	}
}
