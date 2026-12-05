package com.mite.client;

import com.mite.content.MiteItemSimilarity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * R196 客户端「自动切换/补货」本体（canonical {@code ud.getNextHotbarOrInventorySlotContainingMostSimilarItem:81-115}
 * + {@code ud.trySwitchItemOrRestock:117-167}）。
 *
 * <pre>
 * trySwitchItemOrRestock(previous_item, subtype, immediately):
 *   immediately=false → setLastUsedItem(previous_item, subtype); pending=true; false
 *   immediately=true  → pending=false;
 *       slot = 从当前热键槽起 [c,9) → [0,c) → [9,size) 找最相似（相似度 ≥1 且更大者优先）
 *       slot==-1 || slot==c → false
 *       slot < 9（热键栏）→ 选中该槽（并通知服务端）+ 装备渲染刷新 → true
 *       否则（主背包）→ 需 autoStockEnabled 且当前槽为空 → 交换两槽 + setLastUsedItem(null,0) → true
 * </pre>
 *
 * <p><b>登记（适配）</b>：① R196 以 {@code fq}（creative-set-slot 类包）静默交换；现代非创造客户端不允许
 * {@code ServerboundSetCreativeModeSlotPacket} → 端口以玩家背包容器的 {@code ContainerInput.SWAP} 点击等价交换；
 * ② 热键切换以 {@code Inventory.setSelectedSlot} + {@code ServerboundSetCarriedItemPacket} 表达（R196 由
 * {@code player_controller.k()} 发同义包）；③ 装备渲染刷新标志（{@code change_rendering_for_item_equipping}）未建模。
 */
public final class MiteItemSwitching {
	private MiteItemSwitching() {
	}

	/** R196 {@code ud:90-114}：从当前热键槽起，[c,9) → [0,c) → [9,size) 顺序找「相似度 ≥1 且最大」的槽。 */
	public static int mostSimilarSlot(LocalPlayer player, ItemStack previous, int hotbarSlotIndex) {
		var inventory = player.getInventory();
		int hotbarSize = 9;
		int minimumSimilarity = 1;
		int bestSlot = -1;
		int bestSimilarity = 0;

		int[][] ranges = {{hotbarSlotIndex, hotbarSize}, {0, hotbarSlotIndex}, {hotbarSize, inventory.getNonEquipmentItems().size()}}; // F0-02: ud:106 this.a.length = 36 main slots

		for (int[] range : ranges) {
			for (int i = range[0]; i < range[1]; i++) {
				int similarity = MiteItemSimilarity.similarity(previous, inventory.getItem(i));

				if (similarity >= minimumSimilarity && similarity > bestSimilarity) {
					bestSlot = i;
					bestSimilarity = similarity;
				}
			}
		}

		return bestSlot;
	}

	/**
	 * R196 {@code ud.trySwitchItemOrRestock:117-167}。{@code immediately=false} 分支：仅记录 + 置 pending。
	 */
	public static boolean trySwitchItemOrRestock(LocalPlayer player, ItemStack previous, int subtype, boolean immediately) {
		if (previous == null || previous.isEmpty()) {
			return false;
		}

		if (!immediately) {
			MiteUseButtonDelay.setLastUsedItem(previous, subtype);
			MiteUseButtonDelay.setItemSwitchOrRestockPending(true);
			return false;
		}

		MiteUseButtonDelay.setItemSwitchOrRestockPending(false);
		var inventory = player.getInventory();
		int current = inventory.getSelectedSlot();
		int slot = mostSimilarSlot(player, previous, current);

		if (slot == -1 || slot == current) {
			return false;
		}

		if (slot < 9) {
			// 热键栏切换
			inventory.setSelectedSlot(slot);
			Minecraft.getInstance().getConnection().send(new ServerboundSetCarriedItemPacket(slot));
			return true;
		}

		// 主背包补货：需 autoStockEnabled 且当前槽为空 → 交换两槽。
		if (!MiteUseButtonDelay.autoStockEnabled() || !inventory.getSelectedItem().isEmpty()) {
			return false;
		}

		Minecraft minecraft = Minecraft.getInstance();
		// InventoryMenu keeps main inventory indices 9..35 unchanged (hotbar is 36..44).
		// Never send clicks to a different active menu.
		if (player.containerMenu != player.inventoryMenu) return false;
		minecraft.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, current,
				ContainerInput.SWAP, player);
		MiteUseButtonDelay.setLastUsedItem(null, 0);
		return true;
	}
}
