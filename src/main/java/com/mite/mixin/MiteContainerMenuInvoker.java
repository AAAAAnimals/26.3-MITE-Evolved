package com.mite.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 26.3 适配：{@code AbstractContainerMenu} 的成员（{@code slots} 字段、{@code broadcastChanges}/{@code moveItemStackTo} 方法）
 * 对**子菜单** mixin 不可用（Mixin 的 {@code @Shadow} 不解析父类）→ 统一以本 accessor/invoker 访问。
 */
@Mixin(AbstractContainerMenu.class)
public interface MiteContainerMenuInvoker {
	@Accessor("slots")
	NonNullList<Slot> mite$slots();

	@Accessor("lastSlots")
	NonNullList<ItemStack> mite$lastSlots();

	@Accessor("remoteSlots")
	NonNullList<net.minecraft.world.inventory.RemoteSlot> mite$remoteSlots();

	@Invoker("broadcastChanges")
	void mite$broadcastChanges();

	@Invoker("moveItemStackTo")
	boolean mite$moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean reverse);
}
