package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FaceAttachedHorizontalDirectionalBlock.class)
public abstract class R196LeverPistonMountMixin {
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$keepLeverOnPiston(BlockState state, LevelReader level, BlockPos pos,
			CallbackInfoReturnable<Boolean> cir) {
		boolean lever = (Object) this instanceof LeverBlock;
		boolean button = (Object) this instanceof net.minecraft.world.level.block.ButtonBlock;
		if (!lever && !button) return;
		AttachFace attachment = state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE);
		if (button && attachment != AttachFace.WALL) {cir.setReturnValue(false);return;}
		Direction face = attachment == AttachFace.FLOOR ? Direction.UP : attachment == AttachFace.CEILING
				? Direction.DOWN : state.getValue(HorizontalDirectionalBlock.FACING);
		if (!com.mite.content.MiteMountedMaterials.suitable(level.getBlockState(pos.relative(face.getOpposite())), lever)) {
			cir.setReturnValue(false);return;
		}
		if (!lever) return;
		Direction piston = mite$pistonFacing(level, pos.relative(face.getOpposite()));
		if (piston != null) cir.setReturnValue(mite$canMount(piston, face));
	}

	@Inject(method = "getStateForPlacement", at = @At("HEAD"), cancellable = true)
	private void mite$placeLeverOnClickedPiston(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
		if (!((Object) this instanceof LeverBlock lever) || context.replacingClickedOnBlock()) return;
		Direction face = context.getClickedFace();
		Direction piston = mite$pistonFacing(context.getLevel(), context.getClickedPos().relative(face.getOpposite()));
		if (piston == null) return;
		if (!mite$canMount(piston, face)) {
			cir.setReturnValue(null);
			return;
		}
		AttachFace attach = face == Direction.UP ? AttachFace.FLOOR
				: face == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL;
		// apb:98-119,255-261: the handle axis is perpendicular to a horizontal piston on top/bottom.
		Direction facing = attach == AttachFace.WALL ? face : piston.getAxis().isHorizontal()
				? (piston.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.NORTH)
				: context.getHorizontalDirection();
		cir.setReturnValue(lever.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, attach)
				.setValue(HorizontalDirectionalBlock.FACING, facing));
	}

	@Unique
	private static Direction mite$pistonFacing(LevelReader level, BlockPos supportPos) {
		BlockState support = level.getBlockState(supportPos);
		if (support.getBlock() instanceof PistonBaseBlock) return support.getValue(PistonBaseBlock.FACING);
		// ast:186-187: during retraction the base is temporarily a moving piston (asv).
		if (support.is(Blocks.MOVING_PISTON)
				&& level.getBlockEntity(supportPos) instanceof PistonMovingBlockEntity moving
				&& moving.isSourcePiston() && !moving.isExtending()
				&& moving.getMovedState().getBlock() instanceof PistonBaseBlock) {
			return moving.getMovedState().getValue(PistonBaseBlock.FACING);
		}
		return null;
	}

	@Unique
	private static boolean mite$canMount(Direction piston, Direction face) {
		// apb:33-41,255-261 and BlockMounted:27-28: never front; vertical pistons have no wall mounts.
		return face != piston && (piston.getAxis().isHorizontal() || !face.getAxis().isHorizontal());
	}
}
