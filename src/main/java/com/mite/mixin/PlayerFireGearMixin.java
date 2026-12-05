package com.mite.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MITE R178：身处火/岩浆中时，装备与手持物品会逐渐受损。 */
@Mixin(Player.class)
public class PlayerFireGearMixin {
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$fireDamagesGear(CallbackInfo ci) {
		Player self = (Player) (Object) this;

		if (self.level().isClientSide()) {
			return;
		}

		if (!self.isInLava() && !self.isOnFire()) {
			return;
		}

		if (self.getRandom().nextInt(20) != 0) {
			return;
		}

		for (EquipmentSlot slot : ARMOR_SLOTS) {
			damage(self.getItemBySlot(slot));
		}

		damage(self.getMainHandItem());
	}

	private static void damage(ItemStack stack) {
		if (stack.isDamageableItem()) {
			stack.setDamageValue(stack.getDamageValue() + 1);
		}
	}
}
