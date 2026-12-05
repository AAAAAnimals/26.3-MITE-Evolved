package com.mite.mixin;

import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.core.Holder;
import net.minecraft.world.level.gameevent.GameEvent;

/** sp:8-73 has neither rod powering nor copper-cleaning mutations/RNG. */
@Mixin(LightningBolt.class)
public abstract class R196LightningSideEffectsMixin {
    // 2026-11-11 OPT-27: rod/copper HEAD cancels live only in R196LightningBoltMixin (were duplicated here).
    /** A-56: sp.java:8-73 emits no LIGHTNING_STRIKE game event (host LightningBolt.java:112). */
    @Redirect(method="tick", at=@At(value="INVOKE", target="Lnet/minecraft/world/entity/LightningBolt;gameEvent(Lnet/minecraft/core/Holder;)V"))
    private void mite$noStrikeEvent(LightningBolt self, Holder<GameEvent> event) { }
}
