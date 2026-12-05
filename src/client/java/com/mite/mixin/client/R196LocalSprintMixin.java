package com.mite.mixin.client;

import com.mite.client.MiteKeyBinds;
import com.mite.client.R196LocalSprintState;
import com.mite.food.MiteFoodData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * bex.c:44-54,111-141: one per-player e/f state machine at the host sprint decision.
 * Only the three sprint decisions are replaced; aiStep's input, movement and RNG continue.
 */
@Mixin(LocalPlayer.class)
public abstract class R196LocalSprintMixin implements R196LocalSprintState {
	@Unique private int mite$startWindow;
	@Unique private int mite$sprintTicks;
	@Unique private boolean mite$rawSneak;

	@Inject(method = "aiStep()V", at = @At("HEAD"))
	private void mite$tickSprintCounters(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		// bex:45-54: f expires before e is decremented.
		if (this.mite$sprintTicks > 0) {
			--this.mite$sprintTicks;
			if (this.mite$sprintTicks == 0 && !MiteKeyBinds.isRunToggledOn(self)) self.setSprinting(false);
		}
		if (this.mite$startWindow > 0) --this.mite$startWindow;
	}

	@Redirect(method = "aiStep()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;canStartSprinting()Z"))
	private boolean mite$canonicalSprintDecision(LocalPlayer self) {
		float forward = 0.0F;
		// bew:9-35: +/-1 keyboard axes, without the host's diagonal normalization.
		// uf:2253-2259: ghost input leaves the previous sneak boolean unchanged.
		if (!"Dedicated_Server".equals(self.getGameProfile().name())) {
			if (self.input.keyPresses.forward()) forward++;
			if (self.input.keyPresses.backward()) forward--;
			this.mite$rawSneak = self.input.keyPresses.shift();
			if (this.mite$rawSneak) forward = (float) (forward * 0.3);
		}
		if (self.isUsingItem() && !self.isPassenger()) {
			forward *= 0.2F;
			this.mite$startWindow = 0;
		}
		boolean energy = ((MiteFoodData) self.getFoodData()).mite$stats().hasFoodEnergy()
				|| self.getAbilities().mayfly;
		// User 2026-11-13: Tab toggle is the only start source; double-W is disabled.
		// Keep R196's e7 start window, food/blindness gates and f600 duration.
		// Query the toggle only while grounded, as in bex:126.
		if (self.onGround() && !self.horizontalCollision && MiteKeyBinds.isRunToggledOn(self)
				&& forward >= 0.8F && !self.isSprinting() && energy
				&& !self.isUsingItem() && !self.hasEffect(MobEffects.BLINDNESS)) {
			if (this.mite$startWindow == 0) {
				this.mite$startWindow = 7;
			} else {
				self.setSprinting(true);
				this.mite$startWindow = 0;
			}
		}
		// bex.ah:340-342; this reset is separate from the START predicates.
		if (this.mite$rawSneak && !self.isSleeping() && !self.getAbilities().flying) {
			this.mite$startWindow = 0;
		}
		if (self.isSprinting() && (forward < 0.8F || self.horizontalCollision || !energy)) {
			self.setSprinting(false);
		}
		return false; // the canonical branch above replaces the host START branch.
	}

	@Redirect(method = "aiStep()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;shouldStopRunSprinting()Z"))
	private boolean mite$handledRunSprintStop(LocalPlayer self) {
		return false;
	}

	@Redirect(method = "aiStep()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;shouldStopSwimSprinting()Z"))
	private boolean mite$handledSwimSprintStop(LocalPlayer self) {
		return false;
	}

	@Override
	public void mite$afterSprintSet(boolean resultingFlag) {
		// bex:449: every setter call resets f, including repeated true and attack false.
		this.mite$sprintTicks = resultingFlag ? 600 : 0;
	}
}
