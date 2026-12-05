package com.mite.mixin;

import com.mite.content.MiteFarmland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 作物生长规则。
 *
 * <ul>
 *   <li>R130：作物生长要求上方格光照为满（R196 {@code anr.java:107-117} 用 y+1 处亮度，
 *       {@code BlockGrowingPlant.isLightLevelSuitableForGrowth} 要求 15..15）。**在 randomTick 入口直接阻止**，
 *       不依赖 getGrowthSpeed 返回 0——原版 randomTick 会 {@code nextInt((int)(25/0)+1)} 溢出崩溃（C01）。</li>
 *   <li>R148：邻接生长倍率按 R196 {@code BlockGrowingPlant.java:36-82}
 *       {@code getProximityGrowthRateModifier}——邻居数 &gt;1 → 1.0；=0 → 0.5；
 *       =1 且该邻居有「第三株」→ 1.0，否则 0.75。</li>
 *   <li>生长速率另乘温度倍率与全局 0.25（R196 {@code anr.java:205-209}）。</li>
 * </ul>
 */
@Mixin(CropBlock.class)
public class CropBlockMixin {
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "entityInside",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
	private boolean mite$noModernRavagerDestruction(ServerLevel level, BlockPos pos, boolean drops,
			net.minecraft.world.entity.Entity entity,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) BlockState state) {
		return !mite$supported(state) && original.call(level, pos, drops, entity);
	}

	@Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
	private void mite$fixedPlantBounds(BlockState state, BlockGetter level, BlockPos pos,
			CollisionContext context, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<VoxelShape> cir) {
		if (mite$supported(state) || state.getBlock() instanceof com.mite.content.MiteDeadCropBlock) {
			// anr:13-14 overrides BlockPlant's width: full 1x1 footprint, height 0.25.
			cir.setReturnValue(Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0));
		}
	}
	@Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
	private void mite$deadProperty(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
		builder.add(com.mite.content.MiteCropState.DEAD);
		builder.add(com.mite.content.MiteCropState.BLIGHTED);
	}
	@Inject(method = "isRandomlyTicking", at = @At("HEAD"), cancellable = true)
	private void mite$matureCropsStillTick(BlockState state, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (mite$supported(state)) cir.setReturnValue(!com.mite.content.MiteCropState.isDead(state));
	}
	private static boolean mite$supported(BlockState state) {
		return state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
				// State caches are built before the static ONIONS field receives this block.
				|| state.getBlock() instanceof com.mite.content.MiteOnionBlock;
	}
	@Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
	private void mite$cropSurvival(BlockState state, LevelReader level, BlockPos pos,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (mite$supported(state) || state.getBlock() instanceof com.mite.content.MiteDeadCropBlock) {
			// canonical anr.java:47-50 isLegalOn = 只判「正下方是耕地」；
			// 光照只限制**生长速率**（anr.java:107-112 isLightLevelSuitableForGrowth），
			// 不是存亡条件 —— 旧实现额外加的「见天或亮度≥8」会把暗处作物直接销毁（审计 05-P1-2）。
			cir.setReturnValue(level.getBlockState(pos.below()).is(Blocks.FARMLAND));
		}
	}
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$requireSunlight(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!mite$supported(state)) return;
		state = com.mite.content.MiteCropState.migrate(level, pos, state);
		ci.cancel();
		if (com.mite.content.MiteCropState.isDead(state)) { ci.cancel(); return; }
		// anr.k() 开头：正下方耕地的含水量为 0（完全干涸）时 growth_rate=0，不生长。
		// 这里在入口取消，避免把 0 速率交给原版 randomTick 的 nextInt 上界计算而崩溃。
		BlockState below = level.getBlockState(pos.below());
		float rate = com.mite.content.MiteStemGrowth.cropRate(level, pos, state)
				* mite$proximityModifier(state.getBlock(), level, pos);

		// anr:201-203 的施肥 ×1.5 已在 MiteStemGrowth.rate()（:45）内计入一次，此处不得再乘（原双乘缺陷）。

		// anr:64: zero growth (including temperature) AND no nearby water.
		if (rate == 0.0F && !MiteFarmland.hasNearbyWater(level, pos.below())) {
				if (random.nextFloat() >= 0.05F) {
					ci.cancel();
					return;
				}
				if (state.hasProperty(CropBlock.AGE) && state.getValue(CropBlock.AGE) >= 7) {
					com.mite.content.MiteCropDrought.harvest(level, pos, state);
				} else if (state.hasProperty(CropBlock.AGE)) {
					// anr:71 preserves growth on drought death, including stage zero.
					level.setBlock(pos, com.mite.content.MiteCropState.deadState(state), 3);
				}
				ci.cancel();
				return;
		}
		// anr:107-112 / aqq:66：亮度门读 `world.n(x, y+1, z)` 的 BLV（abw:1404-1413 会减去 sky darken `this.j`）
		if (com.mite.content.MiteCropBlightTick.tick(state, level, pos, random)
				|| level.getRawBrightness(pos.above(), level.getSkyDarken()) < 15
				|| rate == 0.0F || state.getValue(CropBlock.AGE) == 7) return;
		if (random.nextInt((int)(25.0F / rate) + 1) != 0) return;
		level.setBlock(pos, state.setValue(CropBlock.AGE, state.getValue(CropBlock.AGE) + 1), 2);
		if (random.nextInt(256) == 0 && MiteFarmland.isFertilized(below)) {
			level.setBlock(pos.below(), MiteFarmland.setFertilized(below, false), 2);
		}
	}

	private static float mite$proximityModifier(Block type, BlockGetter level, BlockPos pos) {
		boolean north = com.mite.content.MiteCropState.isLiveType(level.getBlockState(pos.north()), type);
		boolean east = com.mite.content.MiteCropState.isLiveType(level.getBlockState(pos.east()), type);
		boolean south = com.mite.content.MiteCropState.isLiveType(level.getBlockState(pos.south()), type);
		boolean west = com.mite.content.MiteCropState.isLiveType(level.getBlockState(pos.west()), type);
		int neighbors = (north ? 1 : 0) + (east ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0);

		if (neighbors > 1) {
			return 1.0F;
		}

		if (neighbors == 0) {
			return 0.5F;
		}

		if (north) {
			return mite$hasThird(type, level, pos, Direction.NORTH) ? 1.0F : 0.75F;
		}

		if (east) {
			return mite$hasThird(type, level, pos, Direction.EAST) ? 1.0F : 0.75F;
		}

		if (south) {
			return mite$hasThird(type, level, pos, Direction.SOUTH) ? 1.0F : 0.75F;
		}

		return mite$hasThird(type, level, pos, Direction.WEST) ? 1.0F : 0.75F;
	}

	/** 单邻居方向上的「第三株」：继续延伸或斜向相邻（BlockGrowingPlant.java:67-70）。 */
	private static boolean mite$hasThird(Block type, BlockGetter level, BlockPos pos, Direction neighborDirection) {
		BlockPos neighbor = pos.relative(neighborDirection);
		Direction[] candidates;

		switch (neighborDirection) {
			case NORTH -> candidates = new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST};
			case EAST -> candidates = new Direction[]{Direction.EAST, Direction.NORTH, Direction.SOUTH};
			case SOUTH -> candidates = new Direction[]{Direction.SOUTH, Direction.EAST, Direction.WEST};
			default -> candidates = new Direction[]{Direction.WEST, Direction.NORTH, Direction.SOUTH};
		}

		for (Direction candidate : candidates) {
			BlockPos third = neighbor.relative(candidate);

			if (!third.equals(pos) && com.mite.content.MiteCropState.isLiveType(level.getBlockState(third), type)) {
				return true;
			}
		}

		return false;
	}
}
