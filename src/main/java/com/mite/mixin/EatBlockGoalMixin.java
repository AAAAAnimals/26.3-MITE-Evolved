package com.mite.mixin;

import com.mite.content.MiteBlocks;
import com.mite.content.MiteCropState;
import com.mite.content.MiteGrass;
import com.mite.content.MiteLivestock;
import com.mite.content.MitePredation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * pn.a/c/b/e:15-81: sheep hurt/flee gate, one 50/1000 roll, predator fallback,
 * and the 40-to-4 consumption timer. aqz.ac is tallgrass (id 31), NOT air:
 * valid metadata 1/2 maps to SHORT_GRASS/FERN. anr includes wheat, carrots,
 * potatoes, onions and their dead variants. Live crops bypass the ground/predator
 * gate; dead crops do not, but are still consumed by pn.e once eating starts.
 * Existing R196 Mob/GoalSelector cadence mixins already tick running goals each tick.
 */
@Mixin(EatBlockGoal.class)
public class EatBlockGoalMixin {
	@Shadow private Mob mob;
	@Shadow private Level level;
	@Shadow private int eatAnimationTick;

	@Inject(method = "canUse()Z", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
	private void mite$r196CanUse(CallbackInfoReturnable<Boolean> cir) {
		if (!(this.mob instanceof Sheep)) return;
		// pn:16 precedes aD/nextInt; reading the flee flag must not reconsider fleeing.
		if (!mite$r196MayEat()) {
			cir.setReturnValue(false);
			return;
		}
		if (this.mob.getRandom().nextInt(this.mob.isBaby() ? 50 : 1000) != 0) {
			cir.setReturnValue(false);
			return;
		}
		BlockPos pos = this.mob.blockPosition();
		BlockState atFeet = this.level.getBlockState(pos);
		if (mite$r196TallGrass(atFeet)
				|| mite$r196Crop(atFeet) && !MiteCropState.isDead(atFeet)) {
			cir.setReturnValue(true);
			return;
		}
		BlockState below = this.level.getBlockState(pos.below());
		if (below.is(Blocks.GRASS_BLOCK)
				&& MiteGrass.getTramplingEffect(MiteGrass.getTramplings(below)) == 0.0F) {
			cir.setReturnValue(true);
			return;
		}
		// pn:31-32 also reaches here for non-grass ground and allows an empty animation.
		cir.setReturnValue(MitePredation.getPredatorsWithin(this.mob,
				this.mob.getBoundingBox().inflate(16.0, 2.0, 16.0)).isEmpty());
	}

	@Inject(method = "start()V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
	private void mite$r196Start(CallbackInfo ci) {
		if (!(this.mob instanceof Sheep)) return;
		this.eatAnimationTick = 40;
		// pn:44's named enum is adapted to the modern eating animation byte (10).
		this.level.broadcastEntityEvent(this.mob, (byte) 10);
		this.mob.getNavigation().stop();
		ci.cancel();
	}

	@Inject(method = "canContinueToUse()Z", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
	private void mite$r196CanContinue(CallbackInfoReturnable<Boolean> cir) {
		if (!(this.mob instanceof Sheep)) return;
		cir.setReturnValue(mite$r196MayEat() && this.eatAnimationTick > 0);
	}

	@Inject(method = "tick()V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
	private void mite$r196Tick(CallbackInfo ci) {
		if (!(this.mob instanceof Sheep)) return;
		ci.cancel();
		this.eatAnimationTick = Math.max(0, this.eatAnimationTick - 1);
		if (this.eatAnimationTick != 4) return;
		BlockPos pos = this.mob.blockPosition();
		BlockState atFeet = this.level.getBlockState(pos);
		// pn.e:70 differs from a:25: the crop consumption branch does not exclude dead crops.
		if (mite$r196TallGrass(atFeet) || mite$r196Crop(atFeet)) {
			this.level.destroyBlock(pos, false);
			this.mob.ate();
		} else {
			BlockPos below = pos.below();
			if (this.level.getBlockState(below).is(Blocks.GRASS_BLOCK)) {
				this.level.levelEvent(2001, below, Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
				this.level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2);
				this.mob.ate();
			}
		}
	}

	@Unique
	private static boolean mite$r196TallGrass(BlockState state) {
		// aqz.java:65 / aqv.java:44-45: id 31, valid metadata 1 (grass), 2 (fern).
		return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
	}

	@Unique
	private static boolean mite$r196Crop(BlockState state) {
		// anr and its root-crop / BlockCropsDead subclasses, not every modern CropBlock.
		return state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
				|| state.is(MiteBlocks.ONIONS) || state.is(MiteBlocks.WHEAT_DEAD)
				|| state.is(MiteBlocks.CARROTS_DEAD) || state.is(MiteBlocks.POTATOES_DEAD)
				|| state.is(MiteBlocks.ONIONS_DEAD);
	}

	@Unique
	private boolean mite$r196MayEat() {
		return this.mob.hurtTime <= 0 && !((MiteLivestock) this.mob).mite$hasDecidedToFlee();
	}
}
