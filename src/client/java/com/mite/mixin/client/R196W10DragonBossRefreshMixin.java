package com.mite.mixin.client;

import com.mite.client.MiteW10DragonBossHud;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** bgj.a(sk,...):73-75 calls bez.a on the renderer path, even without an EndDragonFight. */
@Mixin(EnderDragonRenderer.class)
public abstract class R196W10DragonBossRefreshMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;F)V",
            at = @At("HEAD"))
    private void mite$r196Refresh(EnderDragon dragon, EnderDragonRenderState state,
            float partialTicks, CallbackInfo ci) {
        MiteW10DragonBossHud.refresh(dragon);
    }
}
