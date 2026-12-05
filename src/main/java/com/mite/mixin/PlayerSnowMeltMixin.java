package com.mite.mixin;

import com.mite.content.MiteSnowMelt;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** jv:635-646: after game-mode update, melt every eligible main-inventory item independently. */
@Mixin(ServerPlayer.class)
public abstract class PlayerSnowMeltMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;tick()V", shift = At.Shift.AFTER))
    private void mite$meltSnowAndIce(CallbackInfo ci) {
        MiteSnowMelt.tickPlayer((ServerPlayer) (Object) this);
    }
}
