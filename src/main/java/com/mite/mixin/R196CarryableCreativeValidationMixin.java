package com.mite.mixin;

import com.mite.content.MiteBlockCarryable;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aqz:554-560 reports registration mismatches; it does not erase creative items. */
@Mixin(CreativeModeTabs.class)
public abstract class R196CarryableCreativeValidationMixin {
	@Inject(method = "buildAllTabContents", at = @At("TAIL"))
	private static void mite$validateCarryableCreativeTabs(CreativeModeTab.ItemDisplayParameters parameters, CallbackInfo ci) {
		java.util.List<ItemStack> entries = new java.util.ArrayList<>();
		for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
			if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
			entries.addAll(tab.getDisplayItems());
			entries.addAll(tab.getSearchTabDisplayItems());
		}
		for (String error : MiteBlockCarryable.validateCreativeInventory(entries))
			com.mite.MiteMod.LOGGER.debug("[R196 block validation] {}", error);
		for (String error : MiteBlockCarryable.validateMetadataVariants())
			com.mite.MiteMod.LOGGER.debug("[R196 block validation] {}", error);
	}
}
