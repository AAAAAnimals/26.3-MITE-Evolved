package com.mite.mixin;

import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteFurnaceContainers;
import com.mite.content.MiteMenuPlayerContext;
import com.mite.content.MiteSmelting;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * we.a / asg.b：输入格手动放入也检查原版配方与黏土炉大型物品限制；
 * 另接入 R196 熔炼技能门（{@code vp:103-105 canPlayerAddItemToSmelt} → {@code asg.getSkillsetsThatCanSmelt:228-250}）。
 */
@Mixin(Slot.class)
public class FurnaceInputSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void mite$inputSlot(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		Slot slot = (Slot) (Object) this;
		var block = MiteFurnaceContainers.block(slot.container);
		if (slot.getContainerSlot() == 0 && MiteFurnaceHeat.furnaceMaxHeat(block) > 0) {
			if (!MiteSmelting.canInsert(block, stack)) {
				cir.setReturnValue(false);
				return;
			}

			Player player = MiteMenuPlayerContext.get();

			// canonical vp:103-105（与快捷搬运入口同源，见 MiteSmelting.canPlayerAddItemToSmelt）
			if (!MiteSmelting.canPlayerAddItemToSmelt(player, stack)) {
				cir.setReturnValue(false); // R196 vp:104：areSkillsEnabled() 时缺技能集 → 不可放入
			}
		}
	}
}
