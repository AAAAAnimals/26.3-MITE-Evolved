package com.mite.mixin;

import com.mite.content.MiteAutoSwitchPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirrors ud.convertOneItem:812-814 for the server-side completed use of the last held item. */
@Mixin(LivingEntity.class)
public abstract class R196AutoSwitchConsumptionMixin {
    @Unique
    private Identifier mite$restockItemId;

    @Unique
    private int mite$restockSubtype;

    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void mite$captureLastHeldItem(CallbackInfo ci) {
        mite$restockItemId = null;
        mite$restockSubtype = 0;
        if (!((Object) this instanceof ServerPlayer player) || player.isCreative()
                || player.getUsedItemHand() != InteractionHand.MAIN_HAND) return;

        ItemStack used = player.getUseItem();
        ItemStack held = player.getItemInHand(player.getUsedItemHand());
        if (used.isEmpty() || used.getCount() != 1 || !used.equals(held)) return;

        mite$restockItemId = BuiltInRegistries.ITEM.getKey(used.getItem());
    }

    @Inject(method = "completeUsingItem", at = @At("TAIL"))
    private void mite$sendLastHeldItemSignal(CallbackInfo ci) {
        Identifier itemId = mite$restockItemId;
        mite$restockItemId = null;
        if (itemId == null || !((Object) this instanceof ServerPlayer player)) return;

        ServerPlayNetworking.send(player, new MiteAutoSwitchPayload(itemId, mite$restockSubtype));
    }
}
