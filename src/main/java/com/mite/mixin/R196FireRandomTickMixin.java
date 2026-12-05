package com.mite.mixin;

import com.mite.content.MiteFireSpread;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-393：R196 aoi 构造 b(true) 开随机刻（aoi.java:10-13），js.java:1000-1019 选中火时调用 aoi.updateTick，
 * 与 30+nextInt(10) 计划 tick 并存。宿主 FIRE 未开 randomTicks → 这里打开并转到同一 MiteFireSpread.tick。
 *
 * <p>性能：宿主 {@code isRandomlyTicking()} 只读 {@code initCache} 缓存的字段；原先在该热方法 HEAD 注入
 * （每次随机刻/区段计数都做 getBlock instanceof）。现改为在 {@code initCache} 末尾把火的缓存字段置 true，
 * 结果完全相同（区段 tickingBlockCount 与随机刻选择均读同一字段）。
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class R196FireRandomTickMixin {
	@Shadow
	private boolean isRandomlyTicking;

	@Inject(method = "initCache", at = @At("TAIL"))
	private void mite$r196FireRandomlyTicks(CallbackInfo ci) {
		if (((BlockBehaviour.BlockStateBase) (Object) this).getBlock() instanceof FireBlock) this.isRandomlyTicking = true;
	}

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196FireRandomTick(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (((BlockBehaviour.BlockStateBase) (Object) this).getBlock() instanceof FireBlock) {
			ci.cancel();
			MiteFireSpread.tick(level, pos, random);
		}
	}
}
