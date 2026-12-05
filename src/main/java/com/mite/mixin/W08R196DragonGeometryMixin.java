package com.mite.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.mite.content.MiteR196Math;
import com.mite.content.W08R196DragonPart;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** sk:25-42,213-279,400-404,512-514: seven actual parts, their exact geometry and head-only full damage. */
@Mixin(EnderDragon.class)
public abstract class W08R196DragonGeometryMixin {
	@Shadow @Final public EnderDragonPart head;
	@Shadow @Final private EnderDragonPart body;
	@Shadow @Final private EnderDragonPart tail1;
	@Shadow @Final private EnderDragonPart tail2;
	@Shadow @Final private EnderDragonPart tail3;
	@Shadow @Final private EnderDragonPart wing1;
	@Shadow @Final private EnderDragonPart wing2;
	@Shadow @Final @Mutable private EnderDragonPart[] subEntities;
	@Shadow @Final public DragonFlightHistory flightHistory;
	@Shadow public float yRotA;
	@Unique private static final EnderDragonPart[] mite$NO_DEATH_PART_MOVEMENT = new EnderDragonPart[0];

	/** No eighth Entity constructor: neck is only a private compatibility alias of the real head. */
	@Redirect(method = "<init>", at = @At(value = "NEW",
			target = "net/minecraft/world/entity/boss/enderdragon/EnderDragonPart"))
	private EnderDragonPart mite$constructCanonicalPart(EnderDragon dragon, String name, float width, float height) {
		if (name.equals("neck")) return dragon.head;
		return switch (name) {
			case "head" -> new W08R196DragonPart(dragon, name, 6.0F, 6.0F);
			case "body" -> new W08R196DragonPart(dragon, name, 8.0F, 8.0F);
			case "tail", "wing" -> new W08R196DragonPart(dragon, name, 4.0F, 4.0F);
			default -> throw new IllegalStateException("Unexpected dragon part: " + name);
		};
	}

	/** All server/client enumeration and packet-relative IDs use this real seven-element array. */
	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$publishSevenParts(CallbackInfo ci) {
		subEntities = new EnderDragonPart[]{head, body, tail1, tail2, tail3, wing1, wing2};
	}

	/** One Redirect per call site; Redirect.at is singular. All five use the same exact position helper. */
	@Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;tickPart(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;DDD)V", ordinal = 0))
	private void mite$bodyGeometry(EnderDragon d, EnderDragonPart p, double x, double y, double z) { mite$placeCanonicalPart(d, p, x, y, z); }
	@Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;tickPart(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;DDD)V", ordinal = 1))
	private void mite$firstWingGeometry(EnderDragon d, EnderDragonPart p, double x, double y, double z) { mite$placeCanonicalPart(d, p, x, y, z); }
	@Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;tickPart(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;DDD)V", ordinal = 2))
	private void mite$secondWingGeometry(EnderDragon d, EnderDragonPart p, double x, double y, double z) { mite$placeCanonicalPart(d, p, x, y, z); }
	@Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;tickPart(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;DDD)V", ordinal = 3))
	private void mite$headGeometry(EnderDragon d, EnderDragonPart p, double x, double y, double z) { mite$placeCanonicalPart(d, p, x, y, z); }
	@Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;tickPart(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;DDD)V", ordinal = 5))
	private void mite$tailGeometry(EnderDragon d, EnderDragonPart p, double x, double y, double z) { mite$placeCanonicalPart(d, p, x, y, z); }

	@Unique
	private void mite$placeCanonicalPart(EnderDragon dragon, EnderDragonPart part, double ignoredX, double ignoredY, double ignoredZ) {
		if (part == body) {
			mite$part(head).mite$setPartSize(3.0F, 3.0F);
			mite$part(tail1).mite$setPartSize(2.0F, 2.0F);
			mite$part(tail2).mite$setPartSize(2.0F, 2.0F);
			mite$part(tail3).mite$setPartSize(2.0F, 2.0F);
			mite$part(body).mite$setPartSize(5.0F, 3.0F);
			mite$part(wing1).mite$setPartSize(4.0F, 2.0F);
			mite$part(wing2).mite$setPartSize(4.0F, 3.0F);
		}
		// Keep the original float divisions/multiplication order; modern Mth uses a different double table.
		float tilt = (float) (flightHistory.get(5).y() - flightHistory.get(10).y())
				* 10.0F / 180.0F * (float) Math.PI;
		float tiltCos = MiteR196Math.cos(tilt);
		float negativeTiltSin = -MiteR196Math.sin(tilt);
		float yaw = dragon.getYRot() * (float) Math.PI / 180.0F;
		float yawSin = MiteR196Math.sin(yaw);
		float yawCos = MiteR196Math.cos(yaw);
		double x;
		double y;
		double z;
		if (part == body) {
			x = dragon.getX() + yawSin * 0.5F;
			y = dragon.getY();
			z = dragon.getZ() - yawCos * 0.5F;
		} else if (part == wing1) {
			x = dragon.getX() + yawCos * 4.5F;
			y = dragon.getY() + 2.0;
			z = dragon.getZ() + yawSin * 4.5F;
		} else if (part == wing2) {
			x = dragon.getX() - yawCos * 4.5F;
			y = dragon.getY() + 2.0;
			z = dragon.getZ() - yawSin * 4.5F;
		} else if (part == head) {
			float headYaw = dragon.getYRot() * (float) Math.PI / 180.0F - yRotA * 0.01F;
			x = dragon.getX() + MiteR196Math.sin(headYaw) * 5.5F * tiltCos;
			y = dragon.getY() + (flightHistory.get(0).y() - flightHistory.get(5).y()) * 1.0
					+ negativeTiltSin * 5.5F;
			z = dragon.getZ() - MiteR196Math.cos(headYaw) * 5.5F * tiltCos;
		} else {
			int index = part == tail1 ? 0 : part == tail2 ? 1 : part == tail3 ? 2 : -1;
			if (index < 0) throw new IllegalStateException("Unexpected dragon tail identity");
			DragonFlightHistory.Sample tail = flightHistory.get(12 + index * 2);
			DragonFlightHistory.Sample base = flightHistory.get(5);
			float tailYaw = yaw + (float) Mth.wrapDegrees((double) tail.yRot() - (double) base.yRot())
					* (float) Math.PI / 180.0F * 1.0F;
			float distance = (index + 1) * 2.0F;
			x = dragon.getX() - (yawSin * 1.5F + MiteR196Math.sin(tailYaw) * distance) * tiltCos;
			y = dragon.getY() + (tail.y() - base.y()) * 1.0 - (distance + 1.5F) * negativeTiltSin + 1.5;
			z = dragon.getZ() + (yawCos * 1.5F + MiteR196Math.cos(tailYaw) * distance) * tiltCos;
		}
		mite$part(part).mite$place(x, y, z);
	}

	/** The neck alias must never overwrite head position a second time. */
	@Redirect(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;tickPart(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;DDD)V", ordinal = 4))
	private void mite$noNeckPosition(EnderDragon dragon, EnderDragonPart part, double x, double y, double z) { }

	/** sk:279 checks head | body, so no duplicate head-side wall/destruction/RNG pass. */
	@Redirect(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;checkWalls(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/AABB;)Z", ordinal = 1))
	private boolean mite$noNeckWalls(EnderDragon dragon, ServerLevel level, AABB box) { return false; }

	/** The modern oldPos loop must not undo nn.b(x,y,z,0,0)'s old=current coordinates. */
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$restoreCanonicalPartOldPosition(CallbackInfo ci) {
		EnderDragon dragon = (EnderDragon) (Object) this;
		if (dragon.getHealth() > 0.0F && !dragon.isNoAi())
			for (EnderDragonPart part : subEntities) mite$part(part).mite$finishPartPosition();
	}

	/** sk:426-464 moves only the dying parent; it does not translate the last living part positions. */
	@Redirect(method = "tickDeath", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;subEntities:[Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;"))
	private EnderDragonPart[] mite$noDyingPartTranslation(EnderDragon dragon) { return mite$NO_DEATH_PART_MOVEMENT; }

	/** Save the actual phase output at its first argument STORE, in a per-method-invocation local. */
	@ModifyVariable(method = "hurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At(value = "STORE", ordinal = 0), ordinal = 0, argsOnly = true)
	private float mite$capturePostPhaseDamage(float actual,
			@Share("w08$dragonPostPhaseDamage") LocalFloatRef postPhaseDamage) {
		postPhaseDamage.set(actual);
		return actual;
	}

	/**
	 * The second STORE is only the modern non-head scale. Its argument slot may already hold the
	 * rounded host sum, so use the explicitly captured post-phase local; do not reverse the sum or
	 * reuse the entry parameter. @Share is local to this exact invocation, including nested hits.
	 */
	@ModifyVariable(method = "hurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At(value = "STORE", ordinal = 1), ordinal = 0, argsOnly = true)
	private float mite$canonicalNonHeadScale(float modernScaled,
			@Share("w08$dragonPostPhaseDamage") LocalFloatRef postPhaseDamage) {
		float beforeScale = postPhaseDamage.get();
		if (beforeScale > 1.0F) {
			float scaled = beforeScale * 0.25F;
			return scaled < 1.0F ? 1.0F : scaled;
		}
		return beforeScale;
	}

	@Unique
	private static W08R196DragonPart mite$part(EnderDragonPart part) {
		return (W08R196DragonPart) part;
	}
}
