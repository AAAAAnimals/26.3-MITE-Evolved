package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 放置门必须找到铰链侧两格高的“平面实体框”：
 * <ul>
 *   <li>{@code anz.java:238-303}（{@code isLegalAt}）：沿 {@code getDirectionFacing} 走到铰链侧，
 *       要求 {@code world.isBlockFaceFlatAndSolid(x, y, z, 面)} 且
 *       {@code isSuitableMaterialForAttachingHingesTo(world.g(x, y, z))}；下半部还要求 y+1 同条件。</li>
 *   <li>{@code anz.java:305-316}：不适用材料 = dirt / grass / sand / clay / tree_leaves /
 *       crafted_snow / cloth / pumpkin / sponge / glass。</li>
 * </ul>
 * 现代 {@code DoorBlock.getHinge} 只按 {@code isCollisionShapeFullBlock} 选左右，允许悬空或无墙放置；
 * 这里在 {@code getStateForPlacement} 返回后补一道铰链侧支撑校验，不满足即返回 null（拒绝放置）。
 */
@Mixin(DoorBlock.class)
public class R196DoorHingeSupportMixin {
	/** anz.isLegalAt / isLegalOn: hinges support the door, with no bottom-floor gate. */
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$hingeSurvival(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(mite$hasFrame(state, level, pos));
	}

	@Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
	private void mite$neighborLegality(BlockState state, LevelReader level,
			net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random,
			CallbackInfoReturnable<BlockState> cir) {
		if (!mite$hasFrame(state, level, pos)) cir.setReturnValue(Blocks.AIR.defaultBlockState());
	}

	private static boolean mite$hasFrame(BlockState state, LevelReader level, BlockPos pos) {
		boolean upper = state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
		BlockPos lowerPos = upper ? pos.below() : pos;
		if (upper) {
			BlockState lower = level.getBlockState(lowerPos);
			if (lower.getBlock() != state.getBlock() || lower.getValue(DoorBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) return false;
		}
		Direction facing = state.getValue(DoorBlock.FACING);
		Direction side = state.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
		if (mite$isLowerDoor(level, lowerPos.relative(side))) side = side.getOpposite();
		return mite$isFlatSolidFrame(level, lowerPos.relative(side), side.getOpposite())
				&& mite$isFlatSolidFrame(level, lowerPos.above().relative(side), side.getOpposite());
	}
	@Inject(method = "getStateForPlacement", at = @At("RETURN"), cancellable = true)
	private void mite$requireHingeSupport(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
		BlockState state = cir.getReturnValue();
		if (state == null) {
			return;
		}

		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Direction facing = state.getValue(DoorBlock.FACING);
		DoorHingeSide hinge = state.getValue(DoorBlock.HINGE);
		Direction jambDirection = hinge == DoorHingeSide.LEFT ? facing.getCounterClockWise() : facing.getClockWise();

		// 双开门的另一扇本身就是铰链侧的“框”：R196 `anz.java:252-255` 在 is_double_door 时
		// 把 direction_facing 取反，再去检查对面那堵墙。这里照样翻到对面检查，避免拆散村庄里的成对门。
		if (mite$isLowerDoor(level, pos.relative(jambDirection))) {
			jambDirection = jambDirection.getOpposite();
		}

		Direction faceTowardDoor = jambDirection.getOpposite();
		if (!mite$isFlatSolidFrame(level, pos.relative(jambDirection), faceTowardDoor)
			|| !mite$isFlatSolidFrame(level, pos.above().relative(jambDirection), faceTowardDoor)) {
			cir.setReturnValue(null);
		}
	}

	private static boolean mite$isLowerDoor(LevelReader level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof DoorBlock
			&& state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER;
	}

	private static boolean mite$isFlatSolidFrame(LevelReader level, BlockPos jambPos, Direction faceTowardDoor) {
		BlockState jamb = level.getBlockState(jambPos);
		if (!com.mite.content.MiteR196BlockFaces.isFaceFlatAndSolid(jamb, faceTowardDoor)) {
			return false;
		}

		return mite$isSuitableForHinges(jamb);
	}

	/** R196 {@code anz.java:305-316}：这十种材料不能挂门（dirt/grass/sand/clay/leaves/snow/cloth/pumpkin/sponge/glass）。 */
	private static boolean mite$isSuitableForHinges(BlockState jamb) {
		Block block = jamb.getBlock();
		// NO red_sand / wet_sponge: R196 has a single sand (aqz "sand") and a single sponge material, so those two
		// vanilla-only blocks are neither in anz:305-316 nor registered in the port (remove_blocks.txt) --
		// referencing them was a removed-id reference (R196NoRemovedVanillaRefCheck).
		if (block == Blocks.DIRT || block == Blocks.GRASS_BLOCK || block == Blocks.SAND
			|| block == Blocks.CLAY || block == Blocks.SNOW_BLOCK || block == Blocks.SPONGE
			|| block == Blocks.PUMPKIN || block == Blocks.CARVED_PUMPKIN || block == Blocks.JACK_O_LANTERN
			|| block == Blocks.GLASS) {
			return false;
		}

		if (jamb.is(BlockTags.LEAVES) || jamb.is(BlockTags.WOOL)) {
			return false;
		}

		return !block.getDescriptionId().contains("glass");
	}
}
