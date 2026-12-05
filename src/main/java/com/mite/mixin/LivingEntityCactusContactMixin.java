package com.mite.mixin;

import com.mite.content.MiteCactusContactState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityCactusContactMixin implements MiteCactusContactState {
	@Unique private boolean mite$collidedWithEntities;
	@Unique private long mite$lastCactusDamage;
	/** of.c:2147-2165 updates after travel, using the original expanded push query. */
	@Inject(method = "pushEntities", at = @At("HEAD"))
	private void mite$recordEntityContact(CallbackInfo ci) {
		LivingEntity self = (LivingEntity)(Object)this;
		if (!self.level().isClientSide()) {
			mite$collidedWithEntities = !self.level().getEntities(self,
					self.getBoundingBox().inflate(0.2F, 0.0, 0.2F), MiteCactusContactState::canBePushed).isEmpty();
		}
	}
	@Override public boolean mite$collidedWithEntities() { return mite$collidedWithEntities; }
	@Override public long mite$lastCactusDamageTick() { return mite$lastCactusDamage; }
	@Override public void mite$recordCactusDamage(long tick) { mite$lastCactusDamage = tick; }
}
