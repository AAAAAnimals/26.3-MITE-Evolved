package com.mite.mixin;

import com.mite.content.R196DisabledSlot;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40 派发「主副手（offhand）禁用」·**UI 层**：R196 无副手槽（{@code ud:2-3}）。
 *
 * <p>现代 {@code InventoryMenu} 第 {@code SHIELD_SLOT = 45} 号槽即副手槽（{@code InventoryMenu:28-29/129-130}）。
 * 本 mixin 在构造 TAIL 用 {@link R196DisabledSlot} **替换**该槽 ⇒ 不可放置/不可取出/不激活（不渲染），而**槽数/索引不变**
 * （避免破坏 {@code InventoryMenu:78/129}、{@code SlotRanges}、{@code LootCommand}/{@code SwingCommand} 的 45 号硬编码）。
 */
@Mixin(InventoryMenu.class)
public abstract class R196NoOffhandMenuMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/entity/player/Inventory;ZLnet/minecraft/world/entity/player/Player;)V",
			at = @At("TAIL"))
	private void mite$r196DisableOffhandSlot(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
		AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
		Slot old = self.slots.get(InventoryMenu.SHIELD_SLOT);
		// 用 getContainerSlot()（=40）而非 index（=45）作容器槽索引：后者会越界于 36+5 容器（渲染/quickMove 读槽时）。
		self.slots.set(InventoryMenu.SHIELD_SLOT,
				new R196DisabledSlot(old.container, old.getContainerSlot(), old.x, old.y));
	}
}
