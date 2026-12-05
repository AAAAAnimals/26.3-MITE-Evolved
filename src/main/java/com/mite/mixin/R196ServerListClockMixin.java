package com.mite.mixin;

import com.mite.content.R196ServerListClock;
import java.util.function.BooleanSupplier;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MinecraftServer.ac:1005-1011 and f_:1073-1075: only dedicated servers show the overworld hour. */
@Mixin(MinecraftServer.class)
public abstract class R196ServerListClockMixin implements R196ServerListClock {
	@Unique private int mite$serverListHour = Integer.MIN_VALUE;
	@Unique private volatile String mite$clockSuffix = "";

	@Inject(method = "buildServerStatus", at = @At("HEAD"))
	private void mite$initializeServerListClock(CallbackInfoReturnable<ServerStatus> cir) {
		this.mite$updateServerListClock();
	}

	@Inject(method = "tickServer", at = @At("RETURN"))
	private void mite$tickServerListClock(BooleanSupplier haveTime, CallbackInfo ci) {
		this.mite$updateServerListClock();
	}

	@Unique
	private void mite$updateServerListClock() {
		MinecraftServer server = (MinecraftServer) (Object) this;
		if (!server.isDedicatedServer()) {
			return;
		}
		ServerLevel overworld = server.overworld();
		if (overworld == null) {
			return;
		}
		// MiteDimensionClockReadMixin supplies the MITE total world time here.
		int hour = R196ServerListClock.hourOfDay(overworld.getOverworldClockTime());
		if (hour != this.mite$serverListHour) {
			this.mite$serverListHour = hour;
			this.mite$clockSuffix = R196ServerListClock.suffix(hour);
		}
	}

	@Override
	public String mite$serverListClockSuffix() {
		return this.mite$clockSuffix;
	}
}
