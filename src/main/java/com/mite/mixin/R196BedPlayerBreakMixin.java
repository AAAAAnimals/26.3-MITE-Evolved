package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBedPartnerBreak;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
public abstract class R196BedPlayerBreakMixin {
	@Shadow @Final protected ServerPlayer player;

	@WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
	private boolean mite$scopeBedPartnerRemoval(ServerLevel level, BlockPos pos, boolean movedByPiston,
			Operation<Boolean> original) {
		BlockState state = level.getBlockState(pos);
		if (MiteBedPartnerBreak.isRedBed(state)) {
			BlockPos partnerPos = MiteBedPartnerBreak.partnerPos(pos, state);
			BlockState partner = level.getBlockState(partnerPos);
			if (MiteBedPartnerBreak.isPartner(state, partner)) {
				return new MiteBedPartnerBreak(level, partnerPos, partner, this.player, false)
						.run(() -> original.call(level, pos, movedByPiston));
			}
		}
		return original.call(level, pos, movedByPiston);
	}
}
