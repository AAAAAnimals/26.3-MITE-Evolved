package com.mite.mixin;

import com.mite.content.MiteR196ItemRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A479: R196 xs.onItemRightClick:8-32, restricted to ordinary survival use on
 * loaded air neighbours in the shared 0..255 height domain. Other host paths
 * continue unchanged. This adapts the fire request, not subsequent world callbacks.
 */
@Mixin(FireChargeItem.class)
public abstract class R196FireChargeUseMixin {
	@Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196FireChargeUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		if (player == null || player.getAbilities().instabuild || !player.getAbilities().mayBuild || stack.isEmpty()) {
			return;
		}
		Level level = context.getLevel();
		BlockPos clicked = context.getClickedPos();
		BlockPos neighbor = clicked.relative(context.getClickedFace());
		if (clicked.getY() < 0 || clicked.getY() > 255 || neighbor.getY() < 0 || neighbor.getY() > 255
				|| !level.isLoaded(clicked) || !level.isLoaded(neighbor)) {
			return;
		}
		BlockState selected = level.getBlockState(clicked);
		if (CampfireBlock.canLight(selected) || CandleBlock.canLight(selected) || CandleCakeBlock.canLight(selected)
				|| !level.isEmptyBlock(neighbor)) {
			return;
		}
		if (level.isClientSide()) {
			cir.setReturnValue(InteractionResult.SUCCESS);
			return;
		}
		level.playSound(null, neighbor, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
				MiteR196ItemRandom.RANDOM.nextFloat() * 0.4F + 0.8F);
		level.setBlockAndUpdate(neighbor, Blocks.FIRE.defaultBlockState());
		stack.shrink(1);
		cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
	}
}
