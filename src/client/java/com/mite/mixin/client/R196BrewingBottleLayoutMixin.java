package com.mite.mixin.client;

import net.minecraft.world.inventory.BrewingStandMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * O-263 · RS-031：R196 的三个药水瓶槽比 26.3 **高 5 px**。
 *
 * <p><b>canonical 证据</b>：{@code vf.java:9-11} —— 瓶槽 {@code (56,46)}、{@code (79,53)}、{@code (102,46)}
 * （原料槽 {@code (79,17)} 与现代相同，未动）；26.3 {@code BrewingStandMenu:45-47} 为 {@code (56,51)}、
 * {@code (79,58)}、{@code (102,51)} ⇒ 三处都是 **y - 5**。
 *
 * <p><b>几何举证（像素）</b>：R196 底图与 26.3 底图在瓶区 (x 50..125, y 30..80) 的相似度：
 * 下移 5 px 对齐 = **84.62%**、不对齐 = 75.57%、上移 5 px = 61.66% ⇒ R196 底图的瓶位图**确实比现代高 5 px**，
 * 故「槽位上移 5 px + 出货 R196 底图」是自洽的一对（缺一即错位）。
 */
@Mixin(BrewingStandMenu.class)
public abstract class R196BrewingBottleLayoutMixin {
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/inventory/BrewingStandMenu$PotionSlot;<init>(Lnet/minecraft/world/item/crafting/RecipeAccess;Lnet/minecraft/world/Container;III)V"),
			index = 4)
	private int mite$r196BottleY(int y) {
		// canonical vf.java:9-11 vs BrewingStandMenu:45-47 -- 51/58/51 -> 46/53/46
		return y - 5;
	}
}
