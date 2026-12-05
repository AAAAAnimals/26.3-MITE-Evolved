package com.mite.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把「产物数量超过 MITE 单格上限」的配方结果夹到上限，而不是变成空产物。
 *
 * <p>26.3 {@code ItemStackTemplate.create()} 先造 {@code ItemStack} 再 {@code validate()}，
 * 数量超上限时返回 {@code ItemStack.EMPTY}（`ItemStackTemplate.java:86-98`）。MITE 把
 * 方块/锭等上限压到 4/8/16 后，原版配方（铁块→9 锭、造轨→16、染色陶瓦→8、苔石墙→6）全部
 * 变成「合成出空物」，玩家材料白丢（{@code latest.log} 每次载档 123 条
 * {@code Can't create item stack ... larger than maximum}）。
 *
 * <p>canonical R196 的合成产物数量由代码给出，产物槽按物品上限收下；本 mixin 只处理
 * 「上限被 MITE 压低导致的溢出」，把数量夹到 {@code getMaxStackSize()}，属适配而非改数值。
 * 余数丢失是 26.3 单产物槽语义所限，已在台账登记。
 */
@Mixin(ItemStackTemplate.class)
public abstract class R196StackClampMixin {

	@Inject(method = "create", at = @At("HEAD"), cancellable = true)
	private void mite$clampToStackLimit(CallbackInfoReturnable<ItemStack> cir) {
		ItemStackTemplate self = (ItemStackTemplate) (Object) this;
		int count = self.count();
		Holder<Item> holder = self.item();
		DataComponentPatch components = self.components();
		ItemStack probe = new ItemStack(holder, 1, components);
		int limit = probe.getMaxStackSize();
		if (limit > 0 && count > limit) {
			cir.setReturnValue(new ItemStack(holder, limit, components));
		}
	}
}
