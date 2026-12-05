package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** vw.a:17-27 queries the curse before null/item identity or matching armor type. */
@Mixin(ArmorSlot.class)
public abstract class W07CurseArmorSlotMixin {
	@Shadow @Final private LivingEntity owner;
	@Shadow @Final private EquipmentSlot slot;

	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalArmorCurse(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (owner instanceof Player player && slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR
				&& ((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_WEAR_ARMOR, true)) {
			cir.setReturnValue(false);
		}
	}
}
