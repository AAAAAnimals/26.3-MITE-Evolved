package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * canonical {@code anf.java:219-252}（{@code func_82535_o}）的现代对应：
 * {@code ButtonBlock.checkPressed(state, level, pos)}（26.3 {@code ButtonBlock.java:146-162}）。
 * 逻辑逐项同构：扫箭矢 → 比较 pressed → 置位/邻块/点击音 → 按下时排 tick。
 */
@Mixin(ButtonBlock.class)
public interface R196ButtonBlockInvoker {
	@Invoker("checkPressed")
	void mite$checkPressed(BlockState state, Level level, BlockPos pos);
}
