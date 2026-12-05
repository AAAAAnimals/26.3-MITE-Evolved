package com.mite.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 暴露 {@code ChestBlockEntity.getItems()}（protected 原始 27 槽列表），供 R196 箱子蠕虫堆肥直接读写。 */
@Mixin(ChestBlockEntity.class)
public interface ChestBlockEntityItemsInvoker {
	@Invoker("getItems")
	NonNullList<ItemStack> mite$rawItems();
}
