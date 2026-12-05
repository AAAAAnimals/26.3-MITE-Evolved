package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteCurse;
import com.mite.content.W07R196ArmorIdentity;
import com.mite.player.MitePlayerData;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** vv:62-73: wh identity, destination empty, then learning; cursed armor still follows bag/hotbar routing. */
@Mixin(InventoryMenu.class)
public abstract class W07CurseArmorQuickMoveMixin {
	@Shadow @Final private Player owner;

	@WrapOperation(method = "quickMoveStack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/EquipmentSlot;getType()Lnet/minecraft/world/entity/EquipmentSlot$Type;",
			ordinal = 0), require = 1, allow = 1)
	private EquipmentSlot.Type mite$canonicalArmorShiftGate(EquipmentSlot destination,
			Operation<EquipmentSlot.Type> original, Player caller, int sourceIndex) {
		EquipmentSlot.Type type = original.call(destination);
		if (type != EquipmentSlot.Type.HUMANOID_ARMOR) return type;
		InventoryMenu menu = (InventoryMenu) (Object) this;
		ItemStack stack = menu.getSlot(sourceIndex).getItem();
		if (!W07R196ArmorIdentity.isArmor(stack)) return EquipmentSlot.Type.HAND;
		if (menu.getSlot(8 - destination.getIndex()).hasItem()) return type;
		if (!((MitePlayerData) owner).mite$hasCurse(MiteCurse.CANNOT_WEAR_ARMOR, true)) return type;
		// Only this branch expression changes; the actual EquipmentSlot and all later
		// source/target stacks retain their original values for ordinary inventory routing.
		return EquipmentSlot.Type.HAND;
	}
}
