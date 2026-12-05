package com.mite.mixin;

import com.mite.content.MiteSugarCaneGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 甘蔗移除/活塞替换时清除现代适配的16阶段位置状态。 */
@Mixin(BlockBehaviour.class)
public class SugarCaneGrowthClearMixin {
	@Inject(method = "affectNeighborsAfterRemoval", at = @At("HEAD"))
	private void mite$clearSugarCaneGrowth(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston, CallbackInfo ci) {
		if (state.getBlock() instanceof SugarCaneBlock) {
			MiteSugarCaneGrowth growth = level.getDataStorage().get(MiteSugarCaneGrowth.TYPE);
			if (growth != null) growth.clear(pos);
		}
	}
}
