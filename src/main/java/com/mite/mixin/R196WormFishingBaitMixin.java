package com.mite.mixin;

import com.mite.content.MiteFishingBite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 ul:296-352 per-tick bite/water stage and :447-450 worm consumption. */
@Mixin(FishingHook.class)
public class R196WormFishingBaitMixin {
	@org.spongepowered.asm.mixin.Shadow private int nibble;
	@org.spongepowered.asm.mixin.Shadow private net.minecraft.world.entity.Entity hookedIn;

	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "tick",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/phys/Vec3;ZERO:Lnet/minecraft/world/phys/Vec3;", ordinal = 1))
	private net.minecraft.world.phys.Vec3 mite$keepPostCollisionMotion(net.minecraft.world.phys.Vec3 original) {
		// ul:296-299 damps surviving axes by 0.5F; modern tick zeroes all axes before the water stage.
		return ((FishingHook) (Object) this).getDeltaMovement();
	}

	/** Bypass modern BOBBING early returns and its force/weather/staged-timer RNG. */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/material/FluidState;getHeight(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
	private float mite$deferWaterMotion(net.minecraft.world.level.material.FluidState state,
			net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
		return 0.0F;
	}

	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/FishingHook;getDefaultGravity()D"))
	private double mite$deferGravity(FishingHook self) { return 0.0; }

	/** Sole scale(0.92) is after move/updateRotation: the native ul:296-352 water-motion stage. */
	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"))
	private net.minecraft.world.phys.Vec3 mite$r196WaterMotion(net.minecraft.world.phys.Vec3 motion, double inertia) {
		FishingHook hook = (FishingHook) (Object) this;
		if (mite$stuckInBlock(hook)) {
			// canonical `h` (ul:6) is set on a BLOCK collision (ul:256, not only a floor hit) and cleared
			// while the hook sits inside its material (ul:227); ul:266 gates the whole motion/material
			// stage (var25 damping, material scan, bite roll, bubble/splash/au RNG at ul:316-340) on !h.
			return motion;
		}
		var result = MiteFishingBite.advanceWater(hook, this.nibble, motion);
		this.nibble = result.nibble();
		return result.movement();
	}

	/** PORT-ADAPT of canonical {@code ul.h}: host block-contact pair, minus the in-material reset of {@code ul:227}. */
	private static boolean mite$stuckInBlock(FishingHook hook) {
		if (!(hook.onGround() || hook.horizontalCollision)) {
			return false;
		}
		return !MiteFishingBite.isInHookMaterial(hook);
	}

	/** ul:447-455: consume for the nibble branch even when grounding later overrides cost to 2. */
	@Inject(method = "retrieve", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/FishingHook;discard()V"))
	private void mite$consumeWormBait(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
		// This point is reached only after the host server/owner/held-rod gate; return value loses branch identity.
		if (this.hookedIn != null || this.nibble <= 0) return;
		Player owner = ((FishingHook) (Object) this).getPlayerOwner();
		if (owner == null) {
			return;
		}
		Inventory inventory = owner.getInventory();
		Item worm = mite$wormRaw();
		for (int i = 0; i < 9; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && stack.is(worm)) {
				stack.shrink(1);
				return;
			}
		}
	}

	/** 惰性解析（避免 mixin 类加载早于物品注册导致取到 AIR）。 */
	private static Item mite$wormRaw() {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse("mite:worm_raw"))
				.orElse(net.minecraft.world.item.Items.AIR);
	}
}
