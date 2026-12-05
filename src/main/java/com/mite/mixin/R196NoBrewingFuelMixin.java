package com.mite.mixin;

import com.mite.content.R196DisabledSlot;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-263 · RS-031：R196/1.6.4 酿酒台**没有燃料槽**。
 *
 * <p><b>canonical 证据</b>：{@code vf.java:9-16} 只有四个槽 —— 三个药水瓶 + 一个材料槽（{@code (79,17)}），
 * 没有任何 blaze-powder 燃料槽（燃料槽是 1.7 才加入的）。26.3 {@code BrewingStandMenu:45-51} 有五个（第 5 个在
 * {@code (17,17)}）。
 *
 * <p><b>做法</b>：与既有「无副手槽」同法（{@link R196DisabledSlot}：不可放、不可取、{@code isActive()=false} ⇒ 不渲染、
 * 不参与交互），在 {@code BrewingStandMenu} 构造 TAIL **原位替换**第 4 号槽，**槽数与索引不变**（{@code FUEL_SLOT=4}
 * 的常量、{@code quickMoveStack} 的区间都保持有效，不会破容器同步）。
 *
 * <p><b>登记</b>：这是 UI/交互层屏蔽；酿酒台方块实体在端口仍是 5 槽容器（R196 {@code arx} 为 4 槽），
 * 属"数据层"差异，另登记（不在本单改 main 的方块实体，避免影响既有存档与酿造逻辑）。
 */
@Mixin(BrewingStandMenu.class)
public abstract class R196NoBrewingFuelMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final @org.spongepowered.asm.mixin.Mutable
    private Slot ingredientSlot;
	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V",
			at = @At("TAIL"))
	private void mite$r196DisableFuelSlot(int containerId, Inventory inventory, Container container,
			ContainerData data, CallbackInfo ci) {
		AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        this.ingredientSlot = new com.mite.content.MiteW10BrewingIngredientSlot(this.ingredientSlot, inventory.player);
        self.slots.set(3, this.ingredientSlot);
		Slot fuel = self.slots.get(4);
		// 用容器槽索引（getContainerSlot）而不是菜单 index，避免越界
		self.slots.set(4, new R196DisabledSlot(fuel.container, fuel.getContainerSlot(), fuel.x, fuel.y));
	}
}
