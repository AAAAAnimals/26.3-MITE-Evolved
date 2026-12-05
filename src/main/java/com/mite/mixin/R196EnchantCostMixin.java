package com.mite.mixin;

import com.mite.content.MiteEnchantData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact R196 cost windows for host selectors; the MITE table already uses its own decoder. */
@Mixin(Enchantment.class)
public abstract class R196EnchantCostMixin {
    @Shadow public abstract Component description();

    @Unique
    private String mite$r196CostId() {
        // Dynamic enchantments have no built-in registry. All 38 retained definitions
        // carry these translation keys; unknown descriptions preserve their own costs.
        if (!(description().getContents() instanceof TranslatableContents contents)) return null;
        String key = contents.getKey();
        if (!key.startsWith("enchantment.")) return null;
        String name = key.substring("enchantment.".length());
        int separator = name.indexOf('.');
        return separator < 0 ? null : name.substring(0, separator) + ":" + name.substring(separator + 1);
    }

    @Inject(method = "getMinCost", at = @At("RETURN"), cancellable = true, require = 1)
    private void mite$r196SelectionMinCost(int level, CallbackInfoReturnable<Integer> cir) {
        String id = mite$r196CostId();
        if (id != null) cir.setReturnValue(MiteEnchantData.selectionMinCost(id, level, cir.getReturnValue()));
    }

    @Inject(method = "getMaxCost", at = @At("RETURN"), cancellable = true, require = 1)
    private void mite$r196SelectionMaxCost(int level, CallbackInfoReturnable<Integer> cir) {
        String id = mite$r196CostId();
        if (id != null) cir.setReturnValue(MiteEnchantData.selectionMaxCost(id, level, cir.getReturnValue()));
    }
}
