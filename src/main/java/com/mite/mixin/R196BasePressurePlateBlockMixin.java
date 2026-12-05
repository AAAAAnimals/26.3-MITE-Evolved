package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * canonical {@code amx.java:51-58}（{@code BlockBasePressurePlate.a(world,x,y,z,entity)}）：
 * <pre>
 * if (!world.I) {
 *    var6 = this.c(metadata);            // getSignalForState
 *    if (var6 == 0) {
 *       setStateIfMobInteractsWithPlate(world, x, y, z, var6);   // checkPressed
 *    }
 * }
 * </pre>
 *
 * <p>26.3 的 {@code BasePressurePlateBlock.checkPressed:91} 为 {@code private}、
 * {@code getSignalForState:148} 为 {@code protected abstract}，故以 {@link Invoker} 暴露给
 * {@code MiteR196ProjectileBlockCallbacks}（不复制逻辑，直接复用现代实现——其内容与 canonical
 * {@code setStateIfMobInteractsWithPlate} 逐行同构：signal 比较、{@code setBlock(..., 2)}、
 * {@code updateNeighbours}、click on/off 音效、{@code isPressed} 时 {@code scheduleTick(getPressedTime())}）。
 */
@Mixin(BasePressurePlateBlock.class)
public interface R196BasePressurePlateBlockMixin {
	@Invoker("getSignalForState")
	int mite$getSignalForState(BlockState state);

	@Invoker("checkPressed")
	void mite$checkPressed(Entity sourceEntity, Level level, BlockPos pos, BlockState state, int oldSignal);
}
