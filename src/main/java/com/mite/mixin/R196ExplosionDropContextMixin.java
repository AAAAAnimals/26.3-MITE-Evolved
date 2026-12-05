package com.mite.mixin;

import com.mite.content.MiteExplosionDropContext;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

/**
 * 在 {@code BlockBehaviour.onExplosionHit}（爆炸破坏方块并求值其掉落的唯一入口）期间置位
 * {@link MiteExplosionDropContext}，使战利品条件 {@code mite:was_exploded} 得到 R196
 * {@code BlockBreakInfo.wasExploded()} 的干净布尔。
 *
 * <p>canonical 依据：R196 爆炸掉落统一走 {@code aqz.dropBlockAsEntityItem:1274-1339}，入口处
 * {@code if (info.wasExploded())}（{@code :1285}）按方块材质改概率、各具体方块（{@code anb:271}/
 * {@code anz:416}/{@code aor:20}/{@code aok:44}）再按该布尔二分支掉落。
 *
 * <p>现代 {@code BlockBehaviour.onExplosionHit} 内构建 {@code LootParams} 并调用
 * {@code state.getDrops(params)}——本 mixin 在方法头/尾入栈/出栈，恰好覆盖该掉落求值窗口。
 * 仅影响「掉落求值窗口」的判定，不改动任何数值、概率或随机流。
 */
@Mixin(BlockBehaviour.class)
public abstract class R196ExplosionDropContextMixin {
	@Inject(method = "onExplosionHit", at = @At("HEAD"))
	private void mite$enterExplosionDrop(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion,
			BiConsumer<ItemStack, BlockPos> onHit, CallbackInfo ci) {
		MiteExplosionDropContext.enter();
	}

	@Inject(method = "onExplosionHit", at = @At("RETURN"))
	private void mite$exitExplosionDrop(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion,
			BiConsumer<ItemStack, BlockPos> onHit, CallbackInfo ci) {
		MiteExplosionDropContext.exit();
	}
}
