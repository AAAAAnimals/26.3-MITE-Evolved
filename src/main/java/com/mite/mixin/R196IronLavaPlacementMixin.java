package com.mite.mixin;

import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteBucketMetal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
public abstract class R196IronLavaPlacementMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$useLegacyBucket(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Object bucket = this;
		if (bucket == Items.BUCKET || bucket == Items.WATER_BUCKET || bucket == Items.LAVA_BUCKET) {
			cir.setReturnValue(MiteAncientMetalBucket.useLiquidBucket(level, player, hand, MiteBucketMetal.IRON,
					MiteAncientMetalBucket.contentOf(player.getItemInHand(hand).getItem())));
		}
	}

	@Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
	private void mite$placeLegacyLiquid(LivingEntity user, Level level, BlockPos pos, BlockHitResult hit,
			CallbackInfoReturnable<Boolean> cir) {
		Object bucket = this;
		if (bucket != Items.LAVA_BUCKET && bucket != Items.WATER_BUCKET) return;
		var content = bucket == Items.WATER_BUCKET ? MiteAncientMetalBucket.Content.WATER : MiteAncientMetalBucket.Content.LAVA;
		Player player = user instanceof Player p ? p : null;
		boolean placed = MiteAncientMetalBucket.placeIronBucketLiquid(level, player, pos, content);
		if (!placed && hit != null) {
			BlockPos adjacent = hit.getBlockPos().relative(hit.getDirection());
			if (!adjacent.equals(pos)) placed = MiteAncientMetalBucket.placeIronBucketLiquid(level, player, adjacent, content);
		}
		cir.setReturnValue(placed);
	}
}
