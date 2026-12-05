package com.mite.mixin;

import com.mite.content.MiteDimensionLevelData;
import com.mite.content.MiteDimensionTimesData;
import com.mite.content.MiteTimeForwardingRuntime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.profiling.Profiler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** js:208-228: every canonical dimension advances its own real data by exactly zero or one. */
@Mixin(ServerLevel.class)
public abstract class R196TimeProgressGateMixin {
    @Shadow @Final private boolean tickTime;

    @Inject(method = "tickTime", at = @At("HEAD"), cancellable = true)
    private void mite$r196TimeProgressGate(CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (MiteDimensionTimesData.index(self.dimension()) < 0) return;
        if (tickTime && self.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                && self.getLevelData() instanceof MiteDimensionLevelData wrapped) {
            wrapped.advanceHostPrimaryTime();
        }
        if (MiteTimeForwardingRuntime.shouldTimeProgress(self)) {
            MiteDimensionLevelData.setTime(self, self.getGameTime() + 1L);
        }
        // Preserve the host's once-per-server scheduled-functions pass, with the actual gated time.
        if (tickTime) {
            Profiler.get().push("scheduledFunctions");
            self.getServer().getScheduledEvents().tick(self.getServer(), self.getGameTime());
            Profiler.get().pop();
        }
        ci.cancel();
    }
}
