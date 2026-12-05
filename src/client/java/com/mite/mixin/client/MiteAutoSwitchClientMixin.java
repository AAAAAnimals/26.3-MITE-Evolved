package com.mite.mixin.client;

import com.mite.client.MiteItemSwitching;
import com.mite.client.MiteUseButtonDelay;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code atv:1740-1748} 的客户端 tick 消费点（工单 #4 机制3）：
 *
 * <pre>
 * if (current_item_stack != null &amp;&amp; count &gt; 0 &amp;&amp; current_item_stack.b() == last_used_item) pending = false;
 * if (pending &amp;&amp; !bn.trySwitchItemOrRestock(last_used_item, last_used_item_subtype, true) &amp;&amp; autoStockEnabled())
 *    clearAutoUseMode();
 * </pre>
 *
 * <p>端口挂在 {@code LocalPlayer.tick} TAIL（R196 在 {@code atv} 客户端主 tick 内；时序等价）。
 * <b>登记</b>：R196 的 {@code clearAutoUseMode()}（自动使用模式）端口未建模 → 仅清 pending。
 */
@Mixin(LocalPlayer.class)
public class MiteAutoSwitchClientMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$autoSwitchOrRestock(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		ItemStack current = self.getInventory().getSelectedItem();
		ItemStack lastUsed = MiteUseButtonDelay.lastUsedItem();

		// atv:1740-1742
		if (!current.isEmpty() && !lastUsed.isEmpty() && current.getItem() == lastUsed.getItem()) {
			MiteUseButtonDelay.setItemSwitchOrRestockPending(false);
		}

		// atv:1744-1748
		if (MiteUseButtonDelay.itemSwitchOrRestockPending()
				&& !MiteItemSwitching.trySwitchItemOrRestock(self, lastUsed,
						MiteUseButtonDelay.lastUsedItemSubtype(), true)
				&& MiteUseButtonDelay.autoStockEnabled()) {
			MiteUseButtonDelay.setItemSwitchOrRestockPending(false); // R196 clearAutoUseMode()
		}
	}
}
