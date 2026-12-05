package com.mite.mixin;

import com.mite.content.MiteUnderminable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code BlockUnderminable.updateTick:38-49}：被标记「待掏空」的泥土/灵魂沙在随机刻下落
 * （端口以 {@code Level.scheduleTick} + 此 {@code tick} 注入表达；见 {@link MiteUnderminable}）。
 */
@Mixin(BlockBehaviour.class)
public class R196UndermineTickMixin {
	// BlockUnderminable.a:92-95: entity collision also undermines dirt, not only footsteps.
	@Inject(method = "entityInside", at = @At("HEAD"))
	private void mite$undermineCollision(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
			net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.InsideBlockEffectApplier effects,
			boolean precise, CallbackInfo ci) {
		if (level instanceof ServerLevel server && MiteUnderminable.isUnderminable(state)) {
			MiteUnderminable.undermine(server, pos);
		}
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$undermineTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (MiteUnderminable.isUnderminable(state)) {
			MiteUnderminable.undermine(level, pos);
		}
	}
}
