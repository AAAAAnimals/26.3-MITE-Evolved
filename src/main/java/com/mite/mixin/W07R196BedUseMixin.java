package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteBedPartnerBreak;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import com.mite.content.MiteSilkGlassEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 jv.tryToSleepInBedAt:1034-1056: non-overworld use is silent and never explodes. */
@Mixin(AbstractBedBlock.class)
public abstract class W07R196BedUseMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void mite$overworldBedOnly(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		// The client already returns SUCCESS_SERVER here; use the same result on both sides.
		// Cancel before modern bed-rule messages, destruction, occupancy changes and sleep entry.
		if (!level.dimension().equals(Level.OVERWORLD)) {
			cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
		}
	}

	// R196 anb:239-254 removes the foot before the main break only for a creative head break.
	@Inject(method = "playerWillDestroy", at = @At("HEAD"))
	private void mite$creativeHeadPreBreak(Level level, BlockPos pos, BlockState state, Player player,
			CallbackInfoReturnable<BlockState> cir) {
		if (!(level instanceof ServerLevel server) || !MiteBedPartnerBreak.isRedBed(state)
				|| state.getValue(AbstractBedBlock.PART) != BedPart.HEAD || !player.preventsBlockDrops()) {
			return;
		}
		BlockPos partnerPos = MiteBedPartnerBreak.partnerPos(pos, state);
		if (MiteBedPartnerBreak.isPartner(state, server.getBlockState(partnerPos))) {
			// Keep the clicked head through the foot's neighbor updates; its normal break follows.
			BlockState partner = server.getBlockState(partnerPos);
			if (new MiteBedPartnerBreak(server, pos, state, player, true)
					.run(() -> server.removeBlock(partnerPos, false))) {
				server.levelEvent(player, MiteSilkGlassEvent.ID_SUPPRESS_SOUND, partnerPos, Block.getId(partner));
			}
		}
	}

	@ModifyExpressionValue(method = "playerWillDestroy", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;preventsBlockDrops()Z"))
	private boolean mite$skipHostCreativeFootPreBreak(boolean creative, Level level, BlockPos pos,
			BlockState state, Player player) {
		return creative && !MiteBedPartnerBreak.isRedBed(state);
	}

	// R196 bfl:2621-2633: prediction plays the main sound and only draws partner particles.
	@Inject(method = "playerWillDestroy", at = @At("TAIL"))
	private void mite$predictBedPartnerParticles(Level level, BlockPos pos, BlockState state, Player player,
			CallbackInfoReturnable<BlockState> cir) {
		if (level.isClientSide() && MiteBedPartnerBreak.isRedBed(state)) {
			BlockPos partnerPos = MiteBedPartnerBreak.partnerPos(pos, state);
			BlockState partner = level.getBlockState(partnerPos);
			if (MiteBedPartnerBreak.isPartner(state, partner)) {
				level.addDestroyBlockEffect(partnerPos, partner);
			}
		}
	}
}
