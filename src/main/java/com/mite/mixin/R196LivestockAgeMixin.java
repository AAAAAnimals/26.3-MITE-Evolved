package com.mite.mixin;

import com.mite.content.MiteLivestock;
import net.minecraft.world.entity.AgeableMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 EntityLivestock.c(int):381-384, including forced age increases. */
@Mixin(AgeableMob.class)
public class R196LivestockAgeMixin {
	@Inject(method = "setAge", at = @At("HEAD"), cancellable = true)
	private void mite$gateGrowth(int newAge, CallbackInfo ci) {
		AgeableMob self = (AgeableMob) (Object) this;
		if (MiteLivestock.isR196Livestock(self) && self.isBaby() && newAge > self.getAge()
				&& ((MiteLivestock) self).mite$isDesperateForFood()) {
			ci.cancel();
		} else if (MiteLivestock.isR196Livestock(self) && self.isBaby() && newAge > self.getAge()
				&& ((MiteLivestock) self).mite$isDesperateForWater()) {
			ci.cancel();
		}
	}

	/** nk.c(int):31-44, after EntityLivestock's existing starvation gate. */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setAge", at = @At("HEAD"), argsOnly = true)
	private int mite$keepChildInsideBlockedCauldron(int newAge) {
		AgeableMob self = (AgeableMob) (Object) this;
		if (self.isBaby() && newAge >= 0) {
			var pos = self.blockPosition();
			var state = self.level().getBlockState(pos);
			if (state.is(net.minecraft.world.level.block.Blocks.CAULDRON)
					|| state.is(net.minecraft.world.level.block.Blocks.WATER_CAULDRON)) {
				var above = pos.above();
				boolean passable = self.level().isOutsideBuildHeight(above.getY())
						|| self.level().hasChunkAt(above)
						&& com.mite.content.MiteBlockSolidity.isAirOrPassableBlock(self.level(), above, true);
				if (!passable) return -1;
			}
		}
		return newAge;
	}
}
