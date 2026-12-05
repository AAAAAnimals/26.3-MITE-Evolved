package com.mite.mixin;

import com.mite.content.MiteJackOLantern;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R120.3 放置触发：{@code CarvedPumpkinBlock.onPlace} 覆盖了 {@code BlockBehaviour.onPlace}
 * 且未调用 super，故需在子类单独注入。南瓜灯被放入已有水中的情况由此覆盖。
 */
@Mixin(CarvedPumpkinBlock.class)
public class JackOLanternPlaceMixin {
	@Inject(method = "onPlace", at = @At("TAIL"))
	private void mite$checkFloodOnPlace(BlockState state, Level level, BlockPos pos, BlockState oldState,
			boolean movedByPiston, CallbackInfo ci) {
		MiteJackOLantern.scheduleIfFlooded(state, level, pos);
	}
}
