package com.mite.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40 派发「主副手（offhand）禁用」·**旧存档装备载入兜底（玩家专用）**。
 *
 * <p><b>证据</b>：`LivingEntity.java:833`（`readAdditionalSaveData`）用
 * `this.equipment.setAll(input.read("equipment", EntityEquipment.CODEC).orElseGet(EntityEquipment::new))` **整体覆盖**装备，
 * **不经** `setItemSlot` ⇒ 仅门 `setItemSlot` 无法阻止旧存档把物品载入玩家副手。本 mixin 在 `readAdditionalSaveData`
 * TAIL 处，**仅对 `Player`** 把 `OFFHAND` 清空（R196 无该槽；怪物不受影响）。
 */
@Mixin(LivingEntity.class)
public abstract class R196NoOffhandEquipmentLoadMixin {
	@Shadow
	@Final
	protected EntityEquipment equipment;

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$r196NoPlayerOffhandOnLoad(ValueInput input, CallbackInfo ci) {
		if ((Object) this instanceof Player) {
			this.equipment.set(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		}
	}
}
