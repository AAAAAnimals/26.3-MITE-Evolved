package com.mite.mixin;

import com.mite.content.MiteVineSpread;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** yc:1582-1585 directs an existing-vine click below with BOTTOM, before arm placement metadata. */
@Mixin(BlockItem.class)
public abstract class R196VinePlacementMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$extendBelow(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		BlockItem item = (BlockItem)(Object)this;
		if (item.getBlock() != Blocks.VINE || context.getPlayer() == null
				|| !context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.VINE)) return;
		BlockPos upper = context.getClickedPos(), below = upper.below();
		var hit = new BlockHitResult(Vec3.atBottomCenterOf(upper), Direction.DOWN, upper, false);
		var redirected = new BlockPlaceContext(context.getPlayer(), context.getHand(), context.getItemInHand(), hit) {
			@Override public BlockPos getClickedPos() { return below; }
		};
		cir.setReturnValue(item.place(redirected));
	}
}
