package com.mite.mixin;

import com.mite.content.MiteOverworldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aet's final snow pass runs after decoration, with the original +8 footprint. */
@Mixin(SnowAndFreezeFeature.class)
public abstract class MiteSurfaceSnowMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void mite$deferSnow(WorldGenLevel level, ChunkGenerator generator, RandomSource random,
			BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
		if (generator instanceof MiteOverworldChunkGenerator) cir.setReturnValue(true);
	}
}
