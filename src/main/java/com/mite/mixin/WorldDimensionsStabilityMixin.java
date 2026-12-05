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
 * R196 worlds use intentional {@code mite:*} dimension types, not experimental ones.
 * Vanilla {@code WorldDimensions.checkStability:114-126} only accepts the vanilla
 * overworld/nether/end, so any {@code mite:} dimension marks the world experimental
 * and triggers the "experimental settings" backup prompt on every load.
 *
 * <p>The LevelStem keys stay {@code minecraft:overworld/the_nether/the_end}; only the
 * dimension type and generator are {@code mite:}. Detect MITE dimensions by the
 * dimension type's namespace so those standard keys are covered too.
 */
@Mixin(WorldDimensions.class)
public class WorldDimensionsStabilityMixin {
	@Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
	private static void mite$stableMiteDimensions(ResourceKey<LevelStem> key, LevelStem dimension,
			CallbackInfoReturnable<Lifecycle> cir) {
		if (dimension == null) {
			return;
		}
		boolean mite = dimension.type().unwrapKey()
				.map(typeKey -> "mite".equals(typeKey.identifier().getNamespace())).orElse(false);
		if (mite) {
			cir.setReturnValue(Lifecycle.stable());
		}
	}
}
