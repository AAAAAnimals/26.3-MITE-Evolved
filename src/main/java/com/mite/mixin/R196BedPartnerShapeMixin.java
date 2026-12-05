package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBedPartnerBreak;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Block.class)
public abstract class R196BedPartnerShapeMixin {
	@WrapOperation(method = "updateOrDestroy(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z"))
	private static boolean mite$bedPartnerShapeRemoval(LevelAccessor level, BlockPos pos, boolean drops,
			Entity breaker, int updateLimit, Operation<Boolean> original) {
		MiteBedPartnerBreak scope = MiteBedPartnerBreak.matching(level, pos, level.getBlockState(pos));
		if (scope != null) {
			if (scope.keep()) {
				return false;
			}
			drops = drops && !scope.player().preventsBlockDrops();
		}
		return original.call(level, pos, drops, breaker, updateLimit);
	}
}
