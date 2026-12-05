package com.mite.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 26.3 适配：{@code ItemCombinerMenu}（{@code AnvilMenu} 的父类）的受保护字段
 * （{@code player}/{@code access}/{@code inputSlots}/{@code resultSlots}）对子类 mixin 的
 * {@code @Shadow} 不可解析 → 统一以本 accessor 访问。
 */
@Mixin(ItemCombinerMenu.class)
public interface MiteItemCombinerMenuAccessor {
	@Accessor("player")
	Player mite$player();

	@Accessor("access")
	ContainerLevelAccess mite$access();

	@Accessor("inputSlots")
	Container mite$inputSlots();

	@Accessor("resultSlots")
	ResultContainer mite$resultSlots();
}
