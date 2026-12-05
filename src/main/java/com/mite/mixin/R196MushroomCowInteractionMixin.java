package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Local A-354/A-355 mushroom-cow interaction corrections; no global sheep/fire/conversion changes. */
@Mixin(MushroomCow.class)
public abstract class R196MushroomCowInteractionMixin extends AbstractCow {
	protected R196MushroomCowInteractionMixin(EntityType<? extends AbstractCow> type, Level level) {
		super(type, level);
	}

	/** rw:1-20 has no shears override; yx:44-68 shears only sheep. Retain the inherited cow interaction. */
	@Inject(method = "mobInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196NoMushroomCowShearing(Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (player.getItemInHand(hand).is(Items.SHEARS)) {
			cir.setReturnValue(super.mobInteract(player, hand));
		}
	}

	/** nn:2220-2225: e(5) first (living e uses inFire), then ++fire, and only the new zero ignites 8 seconds.
	 * Read the counter after damage; do not condition increment on damage success/alive state or bolt UUID.
	 * Use the existing seconds entry so its R196 +10-tick/fire-protection adaptation remains centralized.
	 */
	@Inject(method = "thunderHit(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LightningBolt;)V",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196MushroomCowLightning(ServerLevel level, LightningBolt lightningBolt, CallbackInfo ci) {
		MushroomCow self = (MushroomCow) (Object) this;
		self.hurtServer(level, self.damageSources().inFire(), 5.0F);
		int fire = self.getRemainingFireTicks() + 1;
		self.setRemainingFireTicks(fire);
		if (fire == 0) {
			self.igniteForSeconds(8.0F);
		}
		ci.cancel();
	}
}
