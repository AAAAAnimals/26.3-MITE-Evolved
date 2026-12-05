package com.mite.mixin;

import com.mite.content.MitePumpkinGolem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** apy.a:48-118: the uncarved R196 pumpkin also owns the golem placement callback. */
@Mixin(BlockBehaviour.class)
public class W01PlainPumpkinGolemMixin {
	@Inject(method = "onPlace", at = @At("TAIL"))
	private void mite$ordinaryPumpkinGolem(BlockState state, Level level, BlockPos pos, BlockState oldState,
			boolean movedByPiston, CallbackInfo ci) {
		if (state.is(Blocks.PUMPKIN) && !oldState.is(Blocks.PUMPKIN)) {
			MitePumpkinGolem.trySpawn(level, pos);
		}
	}
}
