package com.mite.content;

import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** R196 abl.a/b(abl):43-50 and abm.a(abl):37-49. */
public final class MiteMerchantRecipes {
	private MiteMerchantRecipes() {}

	public static boolean sameItems(MerchantOffer a, MerchantOffer b) {
		return a.getBaseCostA().getItem() == b.getBaseCostA().getItem()
				&& a.getResult().getItem() == b.getResult().getItem()
				&& (a.getCostB().isEmpty() && b.getCostB().isEmpty()
						|| !a.getCostB().isEmpty() && !b.getCostB().isEmpty()
						&& a.getCostB().getItem() == b.getCostB().getItem());
	}

	public static void addOrReplace(MerchantOffers offers, MerchantOffer candidate) {
		for (int i = 0; i < offers.size(); i++) {
			MerchantOffer current = offers.get(i);
			if (sameItems(candidate, current)) {
				if (candidate.getBaseCostA().getCount() < current.getBaseCostA().getCount()
						|| !candidate.getCostB().isEmpty()
						&& candidate.getCostB().getCount() < current.getCostB().getCount()) {
					offers.set(i, candidate);
				}
				return;
			}
		}
		offers.add(candidate);
	}
}
