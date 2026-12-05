package com.mite.mixin;

import com.mite.content.MiteRaycast;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** wo:15-29: selected hit OR adjacent material water; no source-only restriction or water removal. */
@Mixin(BottleItem.class)
public abstract class R196GlassBottleFillMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$fill(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		var hit = MiteRaycast.getSelectedObject(level, player, true, false, null);
		if (hit == null || hit.blockHit() == null
				|| !(level.getBlockState(hit.blockHit()).is(Blocks.WATER)
				|| hit.neighbor() != null && level.getBlockState(hit.neighbor()).is(Blocks.WATER))) {
			cir.setReturnValue(InteractionResult.PASS); return;
		}
		if (!level.isClientSide()) {
			ItemStack water = new ItemStack(Items.POTION);
			water.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
			ItemStack held = player.getItemInHand(hand);
			held.shrink(1);
			if (held.isEmpty()) player.setItemInHand(hand, water);
			else if (!player.getInventory().add(water)) net.minecraft.world.level.block.Block.popResource(level, player.blockPosition(), water);
		}
		// ItemStack.use always applies its return stack, even for withoutItem().
		cir.setReturnValue(InteractionResult.SUCCESS.heldItemTransformedTo(player.getItemInHand(hand)));
	}
}
