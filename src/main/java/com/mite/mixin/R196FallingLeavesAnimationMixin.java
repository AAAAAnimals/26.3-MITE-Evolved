package com.mite.mixin;

import com.mite.content.MiteLeafDecay;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingParticlesLeavesBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aoz:200-208 has rain drips only; no modern falling-leaf random draw. */
@Mixin(FallingParticlesLeavesBlock.class)
public abstract class R196FallingLeavesAnimationMixin extends LeavesBlock {
	protected R196FallingLeavesAnimationMixin(AmbientLeavesBlockSoundPlayer sound, BlockBehaviour.Properties properties) {
		super(sound, properties);
	}

	@Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
	private void mite$rainOnly(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!MiteLeafDecay.leaves(state)) return;
		// invokespecial LeavesBlock.animateTick: does not redispatch to this target.
		super.animateTick(state, level, pos, random);
		ci.cancel();
	}
}
