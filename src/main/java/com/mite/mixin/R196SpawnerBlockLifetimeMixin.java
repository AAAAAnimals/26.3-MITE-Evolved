package com.mite.mixin;

import com.mite.content.MiteSpawnBlockLifetime;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NF-001：刷怪块寿命计数的**清理点**——canonical 把计数存在方块 metadata 上
 * （{@code api.java:26-29 world.h(...) / world.b(..., ++metadata, 2)}），方块一旦被破坏或
 * 替换，计数随之消失，新放下的刷怪块从 0 开始。
 *
 * <p>26.3 的旁路表（{@link MiteSpawnBlockLifetime}）必须复刻这一语义，否则「拆掉刷怪笼后
 * 在同一坐标重新放置」会继承旧计数（错误地永久停工）。26.3 的移除回调是
 * {@code BlockBehaviour.affectNeighborsAfterRemoval(BlockState, ServerLevel, BlockPos, boolean)}
 * （{@code reference/mc-26.3-src/net/minecraft/world/level/block/state/BlockBehaviour.java:163}），
 * 由 {@code ServerLevel.java:865 oldState.affectNeighborsAfterRemoval(this, pos, false)} 在旧状态
 * 被替换时调用，此时传入的 {@code state} 正是被移除的旧状态（
 * {@code BlockStateBase.java:756-757} 传 {@code this.asState()}）。</p>
 *
 * <p>作用域收紧：只处理 {@link SpawnerBlock}（26.3 承载 R196 {@code api} 的方块，见
 * {@code MiteNetherWorldAdapter.java:55 → 52}、{@code MiteStructureBlockAdapter.java:137}）。</p>
 */
@Mixin(BlockBehaviour.class)
public abstract class R196SpawnerBlockLifetimeMixin {
	@Inject(method = "affectNeighborsAfterRemoval", at = @At("HEAD"))
	private void mite$r196ForgetSpawnerLifetime(BlockState state, ServerLevel level, BlockPos pos,
			boolean movedByPiston, CallbackInfo ci) {
		if (!((Object) this instanceof SpawnerBlock) || !state.is(net.minecraft.world.level.block.Blocks.SPAWNER)) {
			return;
		}
		MiteSpawnBlockLifetime.forget(level, pos);
	}
}
