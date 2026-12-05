package com.mite.mixin;

import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-389：R196 apd.e (apd.java:161-180)——写水前：目标非空先发 Flooded 掉落；水且目标下方为 mantleOrCore 时只发 steam 并 return，不写水。
 */
@Mixin(FlowingFluid.class)
public abstract class R196FlowingWaterMantleSteamMixin {
	@Shadow
	protected abstract void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state);

	@Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
	private void mite$r196MantleSteam(LevelAccessor level, BlockPos pos, BlockState state, Direction direction,
			FluidState target, CallbackInfo ci) {
		if (!((Object) this instanceof WaterFluid)) {
			return;
		}
		BlockState below = level.getBlockState(pos.below());
		if (!below.is(MiteBlocks.MANTLE) && !below.is(MiteBlocks.CORE)) {
			return;
		}
		if (!(state.getBlock() instanceof LiquidBlockContainer) && !state.isAir()) {
			this.beforeDestroyingBlock(level, pos, state);
		}
		if (level instanceof Level real) {
			MiteAncientMetalBucket.steamFX(real, pos);
		}
		ci.cancel();
	}
}
