package com.mite.mixin;

import com.mite.content.MiteMerchantOfferState;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MerchantOffer.class)
public abstract class R196MerchantOfferStateMixin implements MiteMerchantOfferState {
	@Shadow @Final @Mutable private int maxUses;

	@Override
	public void mite$increaseMaxUses(int amount) {
		this.maxUses += amount;
	}
}
