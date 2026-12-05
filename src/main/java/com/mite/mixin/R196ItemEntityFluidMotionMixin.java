package com.mite.mixin;

import com.mite.content.MiteItemEntityMotion;

import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A-196：深介质分支改走 canonical {@code ss.l_():61-75}（见 {@link MiteItemEntityMotion}）。未游戏验证。 */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityFluidMotionMixin {
	@Inject(method = "setUnderwaterMovement", at = @At("HEAD"), cancellable = true)
	private void mite$r196UnderwaterMovement(CallbackInfo ci) {
		MiteItemEntityMotion.r196FluidStep((ItemEntity) (Object) this);
		ci.cancel();
	}

	@Inject(method = "setUnderLavaMovement", at = @At("HEAD"), cancellable = true)
	private void mite$r196UnderLavaMovement(CallbackInfo ci) {
		MiteItemEntityMotion.r196FluidStep((ItemEntity) (Object) this);
		ci.cancel();
	}
}