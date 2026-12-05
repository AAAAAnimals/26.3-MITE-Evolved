package com.mite.mixin;

import com.mite.content.MiteFurnaceFuel;
import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteFurnaceContainers;
import net.minecraft.world.inventory.FurnaceFuelSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SlotFuel.a：消除现代FurnaceFuelSlot对空桶的额外准入，鼠标与快捷入口一致。 */
@Mixin(FurnaceFuelSlot.class)
public class FurnaceFuelSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void mite$fuelSlot(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		Slot slot = (Slot) (Object) this;
		var block = MiteFurnaceContainers.block(slot.container);
		if (MiteFurnaceHeat.furnaceMaxHeat(block) > 0) {
			cir.setReturnValue(MiteFurnaceFuel.canInsert(block, stack));
		}
	}
}
