package com.mite.mixin;

import com.mojang.serialization.Lifecycle;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Second safeguard for the "experimental settings" prompt. Vanilla
 * {@code WorldDimensions.checkStability} marks any non-vanilla dimension experimental;
 * this override makes the whole baked dimension registry stable when it contains a
 * {@code mite:} dimension type, covering {@code minecraft:overworld/the_nether/the_end}
 * whose LevelStem keys are vanilla but whose type/generator are MITE.
 */
@Mixin(WorldDimensions.Complete.class)
public class WorldDimensionsCompleteStabilityMixin {
	@Inject(method = "lifecycle", at = @At("HEAD"), cancellable = true)
	private void mite$stableMiteWorld(CallbackInfoReturnable<Lifecycle> cir) {
		WorldDimensions.Complete self = (WorldDimensions.Complete) (Object) this;
		for (LevelStem stem : self.dimensions()) {
			boolean mite = stem.type().unwrapKey()
					.map((ResourceKey<?> k) -> "mite".equals(k.identifier().getNamespace())).orElse(false);
			if (mite) {
				cir.setReturnValue(Lifecycle.stable());
				return;
			}
		}
	}
}
