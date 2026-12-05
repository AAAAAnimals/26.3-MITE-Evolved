package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mite.food.MiteActivityHunger;
import com.mite.food.MiteFoodData;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 uf:2598-2618: charge the successfully placed block at metadata zero, before consuming the item. */
@Mixin(BlockItem.class)
public class R196BlockPlaceHungerMixin {
	/** aqz.tryPlaceFromHeldItem:2062-2087 returns before hunger/consumption for these branches. */
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$snowAndIceAtLava(net.minecraft.world.item.context.UseOnContext context,
			CallbackInfoReturnable<InteractionResult> cir) {
		var block = ((BlockItem)(Object)this).getBlock();
		boolean full = block == net.minecraft.world.level.block.Blocks.SNOW_BLOCK || block == net.minecraft.world.level.block.Blocks.ICE;
		if (!full && block != net.minecraft.world.level.block.Blocks.SNOW) return;
		Level level = context.getLevel();
		BlockPos pos = new BlockPlaceContext(context).getClickedPos();
		if (level.getBlockState(pos).getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
			if (!level.isClientSide()) {
				if (full) com.mite.content.MiteAncientMetalBucket.tryConvertLavaToCobblestoneOrObsidian(level, pos);
				else com.mite.content.MiteAncientMetalBucket.steamFX(level, pos);
			}
			cir.setReturnValue(InteractionResult.SUCCESS.withoutItem());
		} else if (level.dimension() == Level.NETHER
				|| level.getBlockState(pos.below()).is(com.mite.content.MiteBlocks.MANTLE)
				|| level.getBlockState(pos.below()).is(com.mite.content.MiteBlocks.CORE)) {
			if (!level.isClientSide()) {
				if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FIRE))
					com.mite.content.MiteAncientMetalBucket.douseFire(level, pos, null);
				else com.mite.content.MiteAncientMetalBucket.steamFX(level, pos);
			}
			cir.setReturnValue(InteractionResult.SUCCESS.withoutItem());
		}
	}
	/** aqz.tryPlaceFromHeldItem:2091-2097: use the resolved placement variant. */
	@WrapOperation(method = "place", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/BlockItem;placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
	private boolean mite$checkFoodEnergy(BlockItem item, BlockPlaceContext context, BlockState state,
			Operation<Boolean> original) {
		Player player = context.getPlayer();
		if (player != null && !player.isCreative() && player.getFoodData() instanceof MiteFoodData food
				&& !food.mite$stats().hasFoodEnergy()
				&& state.getDestroySpeed(context.getLevel(), context.getClickedPos()) > 0.0F) {
			return false;
		}
		return original.call(item, context, state);
	}

	@Inject(method = "place", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
	private void mite$placementHunger(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir,
			@Local BlockPos pos, @Local Level level, @Local Player placedBy,
			@Local(ordinal = 0) BlockState placementState) {
		if (!(placedBy instanceof ServerPlayer player)) return;

		// The selected placement state includes the alternative block (e.g. wall-mounted variants).
		BlockState baseState = placementState.getBlock().defaultBlockState();
		float hardness = baseState.getDestroySpeed(level, pos);
		MiteActivityHunger.add(player, Math.min(hardness, 20.0F));
	}
}
