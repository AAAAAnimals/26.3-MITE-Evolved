package com.mite.mixin;

import com.mite.content.MiteLastHarming;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 of:399-401,441-448,1839-1862,2470-2473. */
@Mixin(LivingEntity.class)
public abstract class R196LastHarmingMixin implements MiteLastHarming {
	@Unique private Entity mite$lastHarmingEntity;
	@Unique private int mite$lastHarmingMemory;
	@Unique private String mite$unresolvedHarmingUuid;

	@Override public Entity mite$getLastHarmingEntity() { return mite$lastHarmingEntity; }
	@Override public void mite$setLastHarmingEntity(Entity entity) {
		mite$lastHarmingEntity = entity;
		mite$lastHarmingMemory = entity == null ? 0 : 900 + ((LivingEntity) (Object) this).getRandom().nextInt(200);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$tickMemory(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (mite$lastHarmingMemory > 0) --mite$lastHarmingMemory;
		if (mite$lastHarmingEntity != null && (mite$lastHarmingEntity.isRemoved() || mite$lastHarmingMemory == 0))
			mite$setLastHarmingEntity(null);
		if (mite$lastHarmingMemory == 0) mite$unresolvedHarmingUuid = null;
		else if (!self.level().isClientSide() && mite$unresolvedHarmingUuid != null
				&& mite$lastHarmingEntity == null && self.tickCount % 10 == 0) {
			for (Entity entity : self.level().getEntities(self, self.getBoundingBox().inflate(32.0, 8.0, 32.0))) {
				if (mite$uuidMatches(entity.getUUID(), mite$unresolvedHarmingUuid)) { // OPT2-05
					mite$lastHarmingEntity = entity;
					mite$unresolvedHarmingUuid = null;
					break;
				}
			}
		}
	}

	@org.spongepowered.asm.mixin.Unique private java.util.UUID mite$parsedUuid;
	@org.spongepowered.asm.mixin.Unique private String mite$parsedFrom;

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$uuidMatches(java.util.UUID id, String text) {
		if (!text.equals(mite$parsedFrom)) {
			mite$parsedFrom = text;
			try { mite$parsedUuid = java.util.UUID.fromString(text); } catch (IllegalArgumentException e) { mite$parsedUuid = null; }
		}
		// fromString accepts non-canonical forms; keep exact string semantics by also checking the round-trip.
		return mite$parsedUuid != null ? id.equals(mite$parsedUuid) && mite$parsedUuid.toString().equals(text) : false;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveMemory(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
		output.putString("last_harming_entity_unique_id", mite$lastHarmingEntity == null ? "" : mite$lastHarmingEntity.getUUID().toString());
		output.putInt("last_harming_entity_memory_countdown", mite$lastHarmingMemory);
	}
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadMemory(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		String uuid = input.getStringOr("last_harming_entity_unique_id", "");
		mite$unresolvedHarmingUuid = uuid.isEmpty() ? null : uuid;
		mite$lastHarmingMemory = input.getIntOr("last_harming_entity_memory_countdown", 0);
	}
}
