package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.client.MiteZoom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 bex.t:197-230: reset speed/flying FOV, apply run toggle 1.22,
 * zoom /4, then quickness-aware bow pull. Camera retains host smoothing. */
@Mixin(AbstractClientPlayer.class)
public class R196ZoomFovMixin {
	@ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
	private float mite$zoomFov(float original) {
		if ((Object) this != Minecraft.getInstance().player) return original;
		AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
		// bex:206 deliberately resets the attribute/flying contribution to 1.
		float modifier = 1.0F;
		if (self.isSprinting() || com.mite.client.MiteKeyBinds.isRunToggledOn(self)) modifier *= 1.22F;
		if (MiteZoom.isZoomed()) modifier /= 4.0F;
		if (self.isUsingItem() && self.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem) {
			int maxPull = com.mite.content.MiteBows.ticksForMaxPull(self.getUseItem());
			float pull = (float) self.getTicksUsingItem() / maxPull;
			if (pull > 1.0F) pull = 1.0F;
			else pull *= pull;
			modifier *= 1.0F - pull * 0.15F;
		}
		return modifier;
	}
}
