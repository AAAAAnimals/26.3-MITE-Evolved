package com.mite.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ss:5,9-27: global Math.random; no discarded entity-RNG draws. */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityInitializationMixin {
	@Shadow @Final @Mutable public float bobOffs;
	@Unique private float mite$r196Bob;
	@Unique private Vec3 mite$r196InitialVelocity = Vec3.ZERO;

	@Redirect(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 0))
	private float mite$bobFromGlobalRandom(RandomSource ignored) {
		this.mite$r196Bob = (float) (Math.random() * Math.PI * 2.0);
		return 0.0F;
	}

	@Redirect(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F", ordinal = 1))
	private float mite$noModernYawDraw(RandomSource ignored) { return 0.0F; }

	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("TAIL"))
	private void mite$restoreExactBob(EntityType<?> type, Level level, CallbackInfo ci) {
		this.bobOffs = this.mite$r196Bob;
	}

	@Inject(method = {
			"<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V",
			"<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;DDD)V" },
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setPos(DDD)V"))
	private void mite$positionConstructor(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (!self.level().isClientSide()) {
			self.setYRot((float) (Math.random() * 360.0));
			float x = (float) (Math.random() * 0.2F - 0.1F);
			float y = 0.2F;
			float z = (float) (Math.random() * 0.2F - 0.1F);
			this.mite$r196InitialVelocity = new Vec3(x, y, z);
		}
	}

	@Redirect(method = "<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextDouble()D"))
	private double mite$noModernVelocityDraw(RandomSource ignored) { return 0.0; }

	@Redirect(method = "<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setDeltaMovement(DDD)V"))
	private void mite$exactInitialVelocity(ItemEntity self, double ignoredX, double ignoredY, double ignoredZ) {
		self.setDeltaMovement(this.mite$r196InitialVelocity);
	}

	@Inject(method = {
			"<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V",
			"<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;DDD)V" }, at = @At("TAIL"))
	private void mite$manureFinalZero(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (self.getItem().is(com.mite.content.MiteMisc.ITEMS.get("manure"))) self.setDeltaMovement(Vec3.ZERO);
	}
}
