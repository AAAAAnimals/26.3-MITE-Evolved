package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The host exit-bed command must remain available while lying awake or waking. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196BedProtocolMixin {
    @Shadow public ServerPlayer player;
    @ModifyExpressionValue(method = "handlePlayerCommand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;isSleeping()Z"))
    private boolean mite$physicalBedCommand(boolean sleeping) {
        return this.player.getSleepingPos().isPresent();
    }
}
