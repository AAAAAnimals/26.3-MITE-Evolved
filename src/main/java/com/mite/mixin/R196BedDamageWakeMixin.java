package com.mite.mixin;

import com.mite.content.MiteSleepWakePayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** uf:1063-1074: damage wakes any physically bedded player after the immunity gate. */
@Mixin(Player.class)
public abstract class R196BedDamageWakeMixin {
    @Inject(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;removeEntitiesOnShoulder()V"))
    private void mite$wakeBeforeDamage(ServerLevel level, DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer player && player.getSleepingPos().isPresent())
            MiteSleepWakePayload.wake(player, source.getEntity());
    }
}
