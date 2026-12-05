package com.mite.mixin;

import com.mite.content.MiteToolStats;
import com.mite.content.W07R196ArmorIdentity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 og.tryPickUpItems:460-473 limits zombie pickup to tools, wearable gear, or a held bow replacement. */
@Mixin(Mob.class)
public abstract class R196ZombiePickupEligibilityMixin {
	@Inject(method = "wantsToPickUp", at = @At("HEAD"), cancellable = true)
	private void mite$r196ZombiePickupEligibility(net.minecraft.server.level.ServerLevel level, ItemStack stack,
			CallbackInfoReturnable<Boolean> cir) {
		Mob self = (Mob) (Object) this;
		if (!(self instanceof Zombie)
				|| self instanceof com.mite.content.MiteGhoul
				|| self instanceof com.mite.content.MiteRevenant
				|| self instanceof com.mite.content.MiteWight) return;

		boolean tool = MiteToolStats.of(stack) != null;
		boolean bow = stack.is(Items.BOW)
				|| com.mite.content.MiteBows.isBow(stack, com.mite.content.MiteBows.MITHRIL_BOW)
				|| com.mite.content.MiteBows.isBow(stack, com.mite.content.MiteBows.ANCIENT_METAL_BOW);
		boolean wearable = W07R196ArmorIdentity.isArmor(stack) || stack.is(Items.PUMPKIN)
				|| stack.getItem() instanceof net.minecraft.world.item.BlockItem block
				&& block.getBlock() instanceof com.mite.content.MiteR196DirectionalPumpkinBlock;
		ItemStack heldStack = self.getItemBySlot(EquipmentSlot.MAINHAND);
		boolean heldBow = heldStack.is(Items.BOW)
				|| com.mite.content.MiteBows.isBow(heldStack, com.mite.content.MiteBows.MITHRIL_BOW)
				|| com.mite.content.MiteBows.isBow(heldStack, com.mite.content.MiteBows.ANCIENT_METAL_BOW);
		cir.setReturnValue(tool || wearable || heldBow && bow);
	}
}
