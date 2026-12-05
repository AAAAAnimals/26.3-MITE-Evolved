package com.mite.mixin;

import com.mite.content.MiteGrassFertilization;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** xl.tryFertilize:125-137 only dispatches grass and anr; anr.fertilize cures blight. */
@Mixin(BoneMealItem.class)
public class BoneMealItemMixin {
	@Inject(method = "growCrop", at = @At("HEAD"), cancellable = true)
	private static void mite$fertilize(ItemStack stack, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		BlockState state = level.getBlockState(pos);
		if (level instanceof ServerLevel server) state = com.mite.content.MiteCropState.migrate(server, pos, state);
		if (com.mite.content.MiteCropState.isDead(state)) { cir.setReturnValue(false); return; }
		if (state.is(Blocks.GRASS_BLOCK)) {
			if (level instanceof ServerLevel server) {
				MiteGrassFertilization.fertilize(server, pos);
				stack.shrink(1);
			}
			cir.setReturnValue(true);
			return;
		}
		if (state.getBlock() instanceof CropBlock && level instanceof ServerLevel server) {
			if (com.mite.content.MiteCropState.isBlighted(state)) {
				server.setBlock(pos, state.setValue(com.mite.content.MiteCropState.BLIGHTED, false), 2);
				stack.shrink(1);
				cir.setReturnValue(true);
				return;
			}
		}
		cir.setReturnValue(false);
	}

	// xl:125-137 only dispatches bone meal to grass and crops.
	// aof.fertilize's farmland helper is reached by manure/water vessels, not white dye.

	@Inject(method = "growWaterPlant", at = @At("HEAD"), cancellable = true)
	private static void mite$noModernWaterFertilizing(ItemStack stack, Level level, BlockPos pos,
			net.minecraft.core.Direction face, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}

	@org.spongepowered.asm.mixin.injection.Redirect(method = "useOn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;levelEvent(ILnet/minecraft/core/BlockPos;I)V"))
	private void mite$silentR196Effect(Level level, int event, BlockPos pos, int data) {
		// aon suppresses xl's standard effect for grass only; crop cure emits data 0.
		if (!level.getBlockState(pos).is(Blocks.GRASS_BLOCK)) level.levelEvent(2005, pos, 0);
	}

	/**
	 * R196 {@code xl:108-110}：白染料/骨粉**成功**施肥后，若命中作物 {@code anr} → {@code kp.plantDoctor}(123)。
	 * {@code xl:101}：命中草/农田/菌丝时 y++ 后再判（此处仅草方块成功路径 + 直接点作物）。
	 */
	@Inject(method = "useOn", at = @At("RETURN"))
	private void mite$plantDoctor(net.minecraft.world.item.context.UseOnContext context,
			CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		net.minecraft.world.InteractionResult result = cir.getReturnValue();

		if (!(result instanceof net.minecraft.world.InteractionResult.Success)) {
			return;
		}

		if (!(context.getLevel() instanceof ServerLevel level)
				|| !(context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player)) {
			return;
		}

		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);

		if (state.is(Blocks.GRASS_BLOCK)) {
			pos = pos.above();
			state = level.getBlockState(pos);
		}

		if (state.getBlock() instanceof CropBlock
				|| state.getBlock() instanceof com.mite.content.MiteOnionBlock
				|| state.getBlock() instanceof com.mite.content.MiteDeadCropBlock) {
			com.mite.content.MiteAchievementGrant.grantPlantDoctor(player);
		}
	}
}
