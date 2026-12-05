package com.mite.mixin;

import com.mite.content.MiteMyceliumTick;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.MyceliumBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-190：菌丝的随机显示刻（canonical {@code apk:122-128}）。
 *
 * <p>原版 {@code MyceliumBlock.animateTick} 用 {@code nextDouble()} 两次；R196 用
 * {@code nextInt(10)} + 两次 {@code nextFloat()}（世界随机序列）。这里整段替换。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(MyceliumBlock.class)
public class R196MyceliumFxMixin {
	@Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196MyceliumFx(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		ci.cancel();
		MiteMyceliumTick.animateTick(level, pos, random);
	}
}
