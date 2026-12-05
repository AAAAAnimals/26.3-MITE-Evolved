package com.mite.mixin;

import com.mite.content.MiteBlockSolidity;
import com.mite.content.MiteFurnaceHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aok:115-127 and abw:5537-5555. Opening permits liquids, unlike the furnace tick gate. */
@Mixin(AbstractFurnaceBlock.class)
public abstract class R196FurnaceOpenGateMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void mite$frontMustBePassable(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		if (MiteFurnaceHeat.furnaceMaxHeat(state.getBlock()) <= 0) return;
		BlockPos front = pos.relative(state.getValue(AbstractFurnaceBlock.FACING));
		if (level.isOutsideBuildHeight(front.getY())) return;
		if (!level.hasChunkAt(front)) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		BlockState neighbor = level.getBlockState(front);
		if (!neighbor.isAir() && MiteBlockSolidity.isSolid(neighbor)) cir.setReturnValue(InteractionResult.PASS);
	}
}
