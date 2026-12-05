package com.mite.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.AgeableMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** nk.a/b/c:12-44: the full signed age, including breeding cooldown, is synchronized. */
@Mixin(AgeableMob.class)
public abstract class W01AgeSyncMixin {
	@Unique private static final EntityDataAccessor<Integer> MITE_W01_AGE =
			SynchedEntityData.defineId(AgeableMob.class, EntityDataSerializers.INT);
	@Shadow protected int age;

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineCanonicalAge(SynchedEntityData.Builder builder, CallbackInfo ci) {
		builder.define(MITE_W01_AGE, 0);
	}

	@Inject(method = "setAge", at = @At("TAIL"))
	private void mite$syncActualAge(int proposedAge, CallbackInfo ci) {
		// Use the stored field after existing cauldron/growth argument transforms, not proposedAge.
		((AgeableMob) (Object) this).getEntityData().set(MITE_W01_AGE, this.age);
		if ((Object)this instanceof net.minecraft.world.entity.animal.equine.AbstractHorse horse) horse.refreshDimensions();
	}

	/** rs.cJ/cc recomputes scale for the synchronized full age, not only when baby/adult flips. */
	@Inject(method = "onSyncedDataUpdated", at = @At("TAIL"))
	private void mite$refreshHorseAgeSize(EntityDataAccessor<?> accessor, CallbackInfo ci) {
		if (accessor.equals(MITE_W01_AGE) && (Object)this instanceof net.minecraft.world.entity.animal.equine.AbstractHorse horse)
			horse.refreshDimensions();
	}

	@Inject(method = "getAge", at = @At("HEAD"), cancellable = true)
	private void mite$clientFullAge(CallbackInfoReturnable<Integer> cir) {
		AgeableMob self = (AgeableMob) (Object) this;
		if (self.level().isClientSide()) cir.setReturnValue(self.getEntityData().get(MITE_W01_AGE));
	}
}
