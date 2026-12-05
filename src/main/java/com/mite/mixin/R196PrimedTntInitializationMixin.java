package com.mite.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/** R196 tc:12-24,67-70. Does not replace fuse ticking or persistence. */
@Mixin(PrimedTnt.class)
public abstract class R196PrimedTntInitializationMixin {
	@Unique private float mite$initialAngle;
	@org.spongepowered.asm.mixin.Shadow private net.minecraft.world.entity.EntityReference<net.minecraft.world.entity.LivingEntity> owner;

	@Redirect(method = "<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/entity/LivingEntity;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextDouble()D"))
	private double mite$legacyAngle(RandomSource unused) {
		this.mite$initialAngle = (float) (Math.random() * Math.PI * 2.0);
		return 0.0D;
	}

	@Redirect(method = "<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/entity/LivingEntity;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/PrimedTnt;setDeltaMovement(DDD)V"))
	private void mite$legacyInitialMotion(PrimedTnt tnt, double unusedX, double unusedY, double unusedZ) {
		double x = -((float) Math.sin(this.mite$initialAngle)) * 0.02F;
		double y = 0.2F;
		double z = -((float) Math.cos(this.mite$initialAngle)) * 0.02F;
		x = z = 0.0D;
		tnt.setDeltaMovement(x, y, z);
	}

	/**
	 * A-396, R196 tc.java:42-64 {@code if (this.a-- <= 0)}: compare the pre-decrement fuse.
	 * Host tick stores {@code fuse = getFuse() - 1}; restore the local to the old value for the
	 * comparison and keep the stored fuse decremented exactly once.
	 */
	@ModifyVariable(method = "tick", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
	private int mite$legacyFuseCompareOld(int decremented) {
		return decremented + 1;
	}

	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/PrimedTnt;setFuse(I)V"))
	private void mite$legacyFuseStoreDecremented(PrimedTnt tnt, int oldFuse) {
		tnt.setFuse(oldFuse - 1);
	}

	/**
	 * A-398, R196 tc.java:42-64 overrides l_ without super.l_/y/I, so no water-current push.
	 * Host PrimedTnt.tick:118 adds updateFluidInteraction on the positive-fuse branch.
	 */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/PrimedTnt;updateFluidInteraction()Z"))
	private boolean mite$legacyNoFluidPush(PrimedTnt tnt) {
		return false;
	}

	/**
	 * A-397, R196 tc.java:75-90: save writes only the Fuse byte and reload never restores the
	 * igniter field {@code b}. The host persists an owner reference and resolves it on load.
	 */
	@Redirect(method = "addAdditionalSaveData", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/EntityReference;store(Lnet/minecraft/world/entity/EntityReference;Lnet/minecraft/world/level/storage/ValueOutput;Ljava/lang/String;)V"))
	private void mite$legacyNoOwnerSave(net.minecraft.world.entity.EntityReference<?> owner,
			net.minecraft.world.level.storage.ValueOutput output, String key) {
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$legacyNoOwnerLoad(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		this.owner = null;
	}

	@Redirect(method = "explode", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/PrimedTnt;getY(D)D"))
	private double mite$legacyExplosionY(PrimedTnt tnt, double unusedHeightFraction) {
		// A-399, R196 tc.java:5-9 N=P/2 (P=0.98F), nn.java:1146-1147 v=bbox.minY+N-X (X=0);
		// tc.java:67-70 explodes at v. Host position.y == bbox.minY, so add the float half-height.
		return tnt.getY() + (double) (0.98F / 2.0F);
	}

	@ModifyArg(method = "explode", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"), index = 7)
	private boolean mite$legacyFire(boolean unused) {
		return true;
	}
}
