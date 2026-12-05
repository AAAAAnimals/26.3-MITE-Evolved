package com.mite.mixin;

import net.minecraft.world.entity.animal.equine.Horse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(Horse.class)
public abstract class R196HorseBreedMarkingsMixin {
	// rs:1276-1283: nextInt(5) selects the first parent below 4, otherwise the second.
	// Keep the preceding coat rolls and subsequent attribute rolls in their original order.
	@ModifyConstant(method = "getBreedOffspring",
			slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 1)),
			constant = {@Constant(intValue = 2), @Constant(intValue = 4)}, require = 2, allow = 2)
	private int mite$r196MarkingThreshold(int threshold) {
		return threshold * 2;
	}
}
