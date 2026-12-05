package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A-378：R196 ast.e(world,x,y,z,facing) (ast.java:329-375) 伸出预检——向前扫描最多13格，记录第一块玻璃板(aqz.bv)；
 * 第13个普通可推块(var8==12)时若已记录玻璃板，destroyBlock(setCrushed) 压碎该板并返回 true，否则 false。
 * 现代解析器失败时补回该预检；成功后照常排伸出事件（triggerEvent 内再次解析，此时板位已空）。
 */
@Mixin(PistonBaseBlock.class)
public abstract class R196PistonPaneCrushMixin {
	@WrapOperation(method = "checkIfExtend",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
	private boolean mite$r196PaneCrush(PistonStructureResolver resolver, Operation<Boolean> original,
			Level level, BlockPos pos, BlockState state) {
		if (original.call(resolver)) {
			return true;
		}
		Direction facing = state.getValue(PistonBaseBlock.FACING);
		BlockPos cursor = pos.relative(facing);
		BlockPos crushable = null;
		for (int i = 0; i < 13; i++) {
			if (cursor.getY() <= level.getMinY() || cursor.getY() >= level.getMaxY()) {
				return false;
			}
			BlockState target = level.getBlockState(cursor);
			if (target.isAir()) {
				return true;
			}
			if (!PistonBaseBlock.isPushable(target, level, cursor, facing, true, facing)) {
				return false;
			}
			if (crushable == null && target.is(Blocks.GLASS_PANE)) {
				crushable = cursor.immutable();
			}
			if (target.getPistonPushReaction() == PushReaction.POPPED) {
				return true;
			}
			if (i == 12) {
				if (crushable == null) {
					return false;
				}
				level.destroyBlock(crushable, true);
				return true;
			}
			cursor = cursor.relative(facing);
		}
		return true;
	}
}
