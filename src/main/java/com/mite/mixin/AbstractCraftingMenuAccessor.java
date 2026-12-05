package com.mite.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 暴露 {@code AbstractCraftingMenu.owner()}（protected）与 {@code craftSlots} 供持续制作/制作门使用。 */
@Mixin(AbstractCraftingMenu.class)
public interface AbstractCraftingMenuAccessor {
	@Invoker("owner")
	Player mite$owner();

	@Accessor("craftSlots")
	CraftingContainer mite$craftSlots();
}
