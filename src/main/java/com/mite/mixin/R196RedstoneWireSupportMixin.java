package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-189 `aqb`：R196 红石线的支撑判据（canonical {@code aqb:39-42}）
 * {@code isLegalOn = block_below != null && block_below.isTopFlatAndSolid(metadata)}，
 * 其中 {@code aqz:1080-1082/1492-1494} 的 `isTopFlatAndSolid` 只对**标准实心立方体**为真
 * （`aot:219-221` 漏斗 `isStandardFormCube=false`）。
 *
 * <p>26.3 的 {@code RedstoneWireBlock.canSurviveOn}（{@code RedstoneWireBlock.java:260-262}）显式
 * **额外允许漏斗**（modern 源码里多一个 hopper 分支），与 R196 相反 ⇒ 本 mixin 去掉该例外。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(RedstoneWireBlock.class)
public class R196RedstoneWireSupportMixin {
	@Inject(method = "canSurviveOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196RedstoneSupport(BlockGetter level, BlockPos pos, BlockState state,
			CallbackInfoReturnable<Boolean> cir) {
		// aqb:41 + aqz:1080-1082：仅“顶面平整实心”的方块（漏斗/底半砖/栅栏等一律不满足）。
		cir.setReturnValue(state.isFaceSturdy(level, pos, Direction.UP));
	}
}
