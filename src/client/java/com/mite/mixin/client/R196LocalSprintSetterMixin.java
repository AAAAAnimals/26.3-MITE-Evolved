package com.mite.mixin.client;

import com.mite.client.R196LocalSprintState;
import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** bex:443-450: normalize before the superclass flag/attribute write, then reset f. */
@Mixin(LivingEntity.class)
public abstract class R196LocalSprintSetterMixin {
	@ModifyVariable(method = "setSprinting(Z)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean mite$normalizeLocalSprint(boolean requested) {
		if ((Object) this instanceof LocalPlayer player && requested
				&& ((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_RUN, true)) {
			return false;
		}
		return requested;
	}

	@Inject(method = "setSprinting(Z)V", at = @At("TAIL"))
	private void mite$recordLocalSprint(boolean requested, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer player) {
			((R196LocalSprintState) player).mite$afterSprintSet(player.isSprinting());
		}
	}
}
