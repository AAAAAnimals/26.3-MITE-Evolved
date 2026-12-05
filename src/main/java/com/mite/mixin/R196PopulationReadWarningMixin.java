package com.mite.mixin;

import com.mite.content.MiteR196PopulationReads;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * E-02/E-03/E-05：R196 population（aet:452-528 / acu.genMinable / aci.performWorldGenSpawning / 地狱 aep.a:322-413）
 * 合法地跨区块读写，仅在 {@link MiteR196PopulationReads} 作用域内跳过 26.3 的逐次 ERROR 日志
 * （越区读 warnIfReadOutsideWriteZone、越区写 ensureCanWrite 的 "Detected setBlock in a far chunk"）。
 * 读写判定本身不变：ensureCanWrite 仍返回 false，只是不再记日志。
 */
@Mixin(WorldGenRegion.class)
public abstract class R196PopulationReadWarningMixin {
	@Inject(method = "warnIfReadOutsideWriteZone", at = @At("HEAD"), cancellable = true)
	private void mite$skipR196PopulationReadWarning(int chunkX, int chunkZ, CallbackInfo ci) {
		if (MiteR196PopulationReads.active()) ci.cancel();
	}

	@Redirect(method = "ensureCanWrite", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/Util;logAndPauseIfInIde(Ljava/lang/String;)V"))
	private void mite$skipR196PopulationWriteWarning(String message) {
		if (!MiteR196PopulationReads.active()) Util.logAndPauseIfInIde(message);
	}
}
