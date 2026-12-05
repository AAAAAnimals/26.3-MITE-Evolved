package com.mite.mixin;

import com.mite.content.MiteDimensionTimesData;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** abw.I():5190-5192: all existing MITE moon/weather/light consumers read their own dimension's data. */
@Mixin(Level.class)
public abstract class MiteDimensionClockReadMixin {
    @Inject(method = "getOverworldClockTime", at = @At("HEAD"), cancellable = true)
    private void mite$ownDimensionClock(CallbackInfoReturnable<Long> cir) {
        Level self = (Level) (Object) this;
        if (MiteDimensionTimesData.index(self.dimension()) >= 0) cir.setReturnValue(self.getGameTime());
    }
}
