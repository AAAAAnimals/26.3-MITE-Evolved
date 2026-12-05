package com.mite.mixin.client;

import net.minecraft.world.inventory.MerchantMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * O-265 · RS-032：把 26.3 {@code MerchantMenu} 的槽位搬到 R196（1.6.4）坐标。
 *
 * <p><b>canonical 证据</b>：{@code vz.java:9-20}（R196 交易容器）——
 * 输入槽 {@code (36,53)}、{@code (62,53)}、产出槽 {@code (120,53)}；玩家格 {@code (8,84+18r)} / 快捷栏 {@code (8,142)}。
 * 26.3 {@code MerchantMenu:43-45} 为 {@code (136,37)}、{@code (162,37)}、{@code (220,37)}，玩家格在 {@code (108,84)}（屏宽 276）。
 *
 * <p>槽位坐标只用于客户端渲染/命中框（服务端不下发坐标，槽索引不变）⇒ 搬动不影响交易逻辑与同步。
 * 与 {@code MiteMerchantScreen}（176x166 屏）成对使用；两者必须同进同退。
 */
@Mixin(MerchantMenu.class)
public abstract class MiteMerchantMenuMixin {
	/** 输入槽 0：x 136 → 36（canonical vz:9）。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/world/inventory/Slot;<init>(Lnet/minecraft/world/Container;III)V"), index = 2)
	private int mite$r196TradeSlot0X(int x) {
		return 36;
	}

	/** 输入槽 0：y 37 → 53。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/world/inventory/Slot;<init>(Lnet/minecraft/world/Container;III)V"), index = 3)
	private int mite$r196TradeSlot0Y(int y) {
		return 53;
	}

	/** 输入槽 1：x 162 → 62。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/world/inventory/Slot;<init>(Lnet/minecraft/world/Container;III)V"), index = 2)
	private int mite$r196TradeSlot1X(int x) {
		return 62;
	}

	/** 输入槽 1：y 37 → 53。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/world/inventory/Slot;<init>(Lnet/minecraft/world/Container;III)V"), index = 3)
	private int mite$r196TradeSlot1Y(int y) {
		return 53;
	}

	/** 产出槽：x 220 → 120（canonical vz:11）。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/MerchantResultSlot;<init>(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/trading/Merchant;Lnet/minecraft/world/inventory/MerchantContainer;III)V"),
			index = 4)
	private int mite$r196ResultSlotX(int x) {
		return 120;
	}

	/** 产出槽：y 37 → 53。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/MerchantResultSlot;<init>(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/trading/Merchant;Lnet/minecraft/world/inventory/MerchantContainer;III)V"),
			index = 5)
	private int mite$r196ResultSlotY(int y) {
		return 53;
	}

	/** 玩家格：x 108 → 8（canonical vz:15/20：8,84+18r / 8,142）。 */
	@ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/MerchantMenu;addStandardInventorySlots(Lnet/minecraft/world/Container;II)V"),
			index = 1)
	private int mite$r196PlayerGridX(int x) {
		return 8;
	}
}
