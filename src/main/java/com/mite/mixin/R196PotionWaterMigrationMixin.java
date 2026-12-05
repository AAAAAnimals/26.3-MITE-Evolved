package com.mite.mixin;

import com.mite.content.MitePotions;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Normalize old R196 potion stacks on save and packet decode. */
@Mixin(ItemStack.class)
public class R196PotionWaterMigrationMixin {
    @Inject(method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V",
            at = @At("RETURN"), require = 1)
    private void mite$fixLegacyWater(Holder<Item> item, int count, DataComponentPatch patch, CallbackInfo ci) {
        ItemStack stack = (ItemStack) (Object) this;
        if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)) {
            MitePotions.normalizeLegacyWaterHolder(stack);
        }
    }
}
