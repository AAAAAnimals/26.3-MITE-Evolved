package com.mite.content;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * R196 **无副手槽**（canonical {@code ud.java:2-3}：{@code ye[] a = new ye[36]}`（主体）+ `ye[] b = new ye[4]`（护甲），
 * 无 offhand；{@code bcw:1006-1010} 同步仅 36+4；单一手持 {@code uf:2061-2064}）——工单 #40 派发「主副手禁用」。
 *
 * <p>本类为 {@code InventoryMenu} 第 45 号槽（{@code SHIELD_SLOT}）的**禁用替身**：不可放置、不可取出、且不激活
 * （不参与渲染/交互）。**保持槽数与索引不变**，以免破坏 {@code InventoryMenu:78/129}、{@code SlotRanges.java:33-37}、
 * {@code LootCommand.java:115-121}、{@code SwingCommand.java:44} 等处对 45/offhand 的硬编码。
 */
public final class R196DisabledSlot extends Slot {
	public R196DisabledSlot(Container container, int slot, int x, int y) {
		super(container, slot, x, y);
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return false;
	}

	@Override
	public boolean mayPickup(Player player) {
		return false;
	}

	@Override
	public boolean isActive() {
		return false;
	}
}
