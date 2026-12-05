package com.mite.mixin;


import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R149：合成产物需要足够硬度的工具台才能取出（MITE 显示产物但阻止取出）。
 *
 * <p>出处：{@code awy.java:189}（{@code required.durability > tool_material.durability} 则阻止）。
 * 背包 2x2 合成与普通合成台没有工具台硬度（-1），因此金属物品必须在工具台上合成。
 */
@Mixin(Slot.class)
public class SlotToolTableGateMixin {
	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void mite$gateCraftResult(Player player, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ResultSlot) {
			// wd.a(player):142-145 always false; periodic delivery uses onTake directly.
			cir.setReturnValue(false);
		}
	}
}
