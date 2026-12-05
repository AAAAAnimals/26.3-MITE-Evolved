package com.mite.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40 派发「主副手（offhand）禁用」·**真实装备写入入口（玩家专用）**。
 *
 * <p><b>26.3 实读（统筹复核纠正）</b>：`LivingEntity.java:2253-2262` `setItemInHand(OFF_HAND)` **直接**调用
 * `setItemSlot(EquipmentSlot.OFFHAND, …)`；`:2277-2279` `setItemSlot` 直接 `this.equipment.set(slot, itemStack)`
 * ——**不经 `Inventory.setItem`**；且 `Player` 未覆写 `setItemSlot`。故此前仅靠 `Inventory.setItem(40)` 的门
 * **封不住**副手装备通路（快捷装备/盾牌/容器交换/NBT 载入等）。
 *
 * <p>本 mixin 在 `LivingEntity.setItemSlot` HEAD 处，**仅对 `Player`** 且 `slot == OFFHAND` 时取消写入
 * （怪物装备不受影响——canonical {@code ud:2-3} 无副手槽、{@code uf} 单手约束）。覆盖
 * `setItemInHand(OFF_HAND, …)`、直接 `setItemSlot(OFFHAND, …)`、`equippableUnswappable(OFFHAND)` 快捷装备（盾牌）
 * 等；NBT 载入另由 {@link R196NoOffhandEquipmentLoadMixin} 兜底（`setAll` 不经本方法）。
 */
@Mixin(LivingEntity.class)
public abstract class R196NoOffhandEquipmentMixin {
	@Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoPlayerOffhandSlot(EquipmentSlot slot, ItemStack itemStack, CallbackInfo ci) {
		if ((Object) this instanceof Player && slot == EquipmentSlot.OFFHAND) {
			ci.cancel();
		}
	}

	/**
	 * `LivingEntity.java:2173-2177` {@code swapHandItems()}`（由实体事件 55 触发）：
	 * `tmp = getItemBySlot(OFFHAND); setItemSlot(OFFHAND, main); setItemSlot(MAINHAND, tmp);`
	 * —— 若只门 {@code setItemSlot(OFFHAND)}，第二行被取消后第三行仍会把**空**副手写回主手 ⇒ **主手物品丢失**。
	 * 故对 `Player` **整体取消**该交换（R196 无副手交换）。
	 */
	@Inject(method = "swapHandItems", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoHandSwap(CallbackInfo ci) {
		if ((Object) this instanceof Player) {
			ci.cancel();
		}
	}
}
