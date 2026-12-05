package com.mite.mixin;

import com.mite.content.MiteDamageSources;
import com.mite.content.MiteItemDissolve;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class R196BlazeRodFireResistanceMixin {
	@Inject(method = "canBeHurtBy", at = @At("HEAD"), cancellable = true)
	private void mite$r196ItemMaterialFireResistance(net.minecraft.world.damagesource.DamageSource source,
			CallbackInfoReturnable<Boolean> cir) {
		ItemStack self = (ItemStack) (Object) this;
		if (source.is(DamageTypeTags.IS_FIRE) && !MiteDamageSources.isLavaDamage(source)
				&& MiteItemDissolve.isR196FireImmune(self)) {
			cir.setReturnValue(false);
		}
	}
}
